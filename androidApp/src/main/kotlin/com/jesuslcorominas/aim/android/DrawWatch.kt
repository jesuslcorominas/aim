package com.jesuslcorominas.aim.android

import android.Manifest
import android.app.AlarmManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.core.usecase.isWatchDue
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.ui.tickets.TicketsUiMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

/**
 * Follows the draw from the background: a foreground service (with its ongoing notification) that
 * checks every 5 minutes from the start of the draw until 14:30 (or the official list), so the app does not need
 * to stay open. It is started when the app is opened during the draw, or at 9:00 on the 22nd by an
 * exact alarm (when the user allows exact alarms). Without exact alarms, an inexact alarm allowed in
 * Doze arrives at 9:00 but Android does not let it start the service, so it posts the "draw starts"
 * notice instead. WorkManager backs both up, but Doze and Battery Saver hold it back.
 */
object DrawWatch : KoinComponent {
    private const val CHANNEL_ID = "draw-watch"
    private const val START_CHANNEL_ID = "draw-start"
    const val NOTIFICATION_ID = 1_000_000
    const val START_NOTIFICATION_ID = 1_000_001
    private const val START_WORK = "draw-start"
    private const val ALARM_REQUEST = 1
    private const val PREFS = "draw-start"
    private const val KEY_NOTIFIED_YEAR = "notified-year"
    private const val KEY_WARNING_DISMISSED_YEAR = "dialog-dismissed-year"
    private const val NO_YEAR = -1

    private val repository: TicketRepository by inject()

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Seguimiento del sorteo", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Aviso fijo mientras la app comprueba tus números durante el sorteo"
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(START_CHANNEL_ID, "Inicio del sorteo", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aviso a las 9:00 del 22 de diciembre si la app no pudo empezar sola"
            },
        )
    }

    /** Whether the draw is on, within the automatic window (until 14:30), and there are numbers to follow. */
    fun isDue(
        state: AppState,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): Boolean = state.isWatchDue(nowEpochMillis)

    /** From a visible activity: starts the service if the draw is on, or arms its start if it is still to come. */
    suspend fun onAppVisible(context: Context) {
        val state = repository.current()
        if (isDue(state)) start(context) else scheduleStart(context)
    }

    /** What the app cannot do at 9:00 without a permission, to tell the user before the draw. */
    enum class Warning { NOTIFICATIONS, EXACT_ALARMS }

    /**
     * Before the draw, with numbers saved: the missing permission that keeps the app from starting on
     * its own (exact alarms) or from telling the user (notifications). Null once dismissed this year.
     */
    suspend fun preDrawWarning(context: Context): Warning? {
        val now = System.currentTimeMillis()
        if (DrawCalendar.upcomingDrawStart(now) == null) return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_WARNING_DISMISSED_YEAR, NO_YEAR) == DrawCalendar.drawYear(now)) return null
        if (repository.current().tickets.isEmpty()) return null
        val alarms = context.getSystemService(AlarmManager::class.java)
        return when {
            !NotificationManagerCompat.from(context).areNotificationsEnabled() -> Warning.NOTIFICATIONS
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms() -> Warning.EXACT_ALARMS
            else -> null
        }
    }

    /** "Not now": the warning does not come back until the next draw. */
    fun dismissPreDrawWarning(context: Context) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_WARNING_DISMISSED_YEAR, DrawCalendar.drawYear(System.currentTimeMillis()))
            .apply()
    }

    /** Starts the service. Returns false where Android does not allow it (app in the background). */
    fun start(context: Context): Boolean =
        try {
            ContextCompat.startForegroundService(context, Intent(context, DrawWatchService::class.java))
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) is an IllegalStateException.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e !is ForegroundServiceStartNotAllowedException
            ) {
                throw e
            }
            false
        }

    /**
     * Arms the start of the service at 9:00 on the 22nd. Returns false, arming nothing, once the draw
     * has begun.
     */
    fun scheduleStart(context: Context): Boolean {
        val now = System.currentTimeMillis()
        val start = DrawCalendar.upcomingDrawStart(now) ?: return false
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, alarmIntent(context))
        } else {
            // Inexact but allowed in Doze and Battery Saver; timed so that its window ends at 9:00.
            alarms.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                DrawStartAlarm.inexactTrigger(now, start),
                alarmIntent(context),
            )
        }
        // Backup for when the alarm is lost (reboot). Doze and Battery Saver can hold it back for long.
        val work =
            OneTimeWorkRequestBuilder<DrawStartWorker>()
                .setInitialDelay(start - now, TimeUnit.MILLISECONDS)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(START_WORK, ExistingWorkPolicy.REPLACE, work)
        return true
    }

    /** At 9:00, from the background: starts the service or, if Android refuses, asks the user to open the app. */
    suspend fun onDrawStart(context: Context) {
        val state = repository.current()
        if (!isDue(state)) return
        if (!start(context)) notifyDrawStarted(context)
    }

    // Synchronized: the alarm and DrawStartWorker can run at the same moment.
    @Synchronized
    private fun notifyDrawStarted(context: Context) {
        if (!canNotify(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val year = DrawCalendar.drawYear(System.currentTimeMillis())
        val notified = prefs.getInt(KEY_NOTIFIED_YEAR, NO_YEAR).takeIf { it != NO_YEAR }
        if (!DrawStartAlarm.shouldNotify(notified, year)) return
        val notification =
            NotificationCompat
                .Builder(context, START_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.star_on)
                .setContentTitle("¡Empieza el sorteo!")
                .setContentText("Toca para seguir tus números en directo.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openApp(context))
                .build()
        @Suppress("MissingPermission") // Checked by canNotify.
        NotificationManagerCompat.from(context).notify(START_NOTIFICATION_ID, notification)
        prefs.edit().putInt(KEY_NOTIFIED_YEAR, year).commit()
    }

    fun ongoing(
        context: Context,
        state: AppState,
    ): Notification {
        val now = System.currentTimeMillis()
        val current = state.forDrawAt(now)
        val won = Money.format(current.tickets.sumOf { it.prizeCents ?: 0 })
        return NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("Siguiendo el sorteo · ganado $won")
            .setContentText(TicketsUiMapper.status(current, now))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(context))
            .addAction(0, "Detener", stopIntent(context))
            .build()
    }

    fun canNotify(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun stopIntent(context: Context): PendingIntent =
        PendingIntent.getService(
            context,
            0,
            Intent(context, DrawWatchService::class.java).setAction(DrawWatchService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST,
            Intent(context, DrawStartReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** Checks every 5 minutes while the draw is on; stops itself at 14:30 or with the official list. */
class DrawWatchService :
    Service(),
    KoinComponent {
    private val checkTickets: CheckTicketsUseCase by inject()
    private val repository: TicketRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stop()
            return START_NOT_STICKY
        }
        // startForeground must come within seconds of startForegroundService, before any I/O.
        val state = runBlocking { repository.current() }
        ServiceCompat.startForeground(
            this,
            DrawWatch.NOTIFICATION_ID,
            DrawWatch.ongoing(this, state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        // The service follows the draw now: the notice asking to open the app is no longer needed.
        NotificationManagerCompat.from(this).cancel(DrawWatch.START_NOTIFICATION_ID)
        if (loop?.isActive != true) loop = scope.launch { watch() }
        return START_NOT_STICKY
    }

    private suspend fun watch() {
        while (scope.isActive) {
            val outcome = checkTickets()
            val state = repository.current()
            if (outcome is CheckTicketsUseCase.Outcome.Final ||
                outcome is CheckTicketsUseCase.Outcome.OutsideWindow ||
                !DrawWatch.isDue(state)
            ) {
                break
            }
            if (DrawWatch.canNotify(this)) {
                @Suppress("MissingPermission") // Checked by canNotify.
                NotificationManagerCompat.from(this).notify(DrawWatch.NOTIFICATION_ID, DrawWatch.ongoing(this, state))
            }
            // Wakes up at 14:30 at the latest, to stop on time without one more request.
            val now = System.currentTimeMillis()
            val untilEnd = (DrawCalendar.autoCheckEndEpochMillis(DrawCalendar.drawYear(now)) - now).milliseconds
            delay(minOf(DrawCalendar.CHECK_INTERVAL, untilEnd))
        }
        stop()
    }

    // Android 15 limits dataSync services to 6 hours a day; WorkManager keeps checking after that.
    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) = stop()

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.jesuslcorominas.aim.STOP_WATCH"
    }
}

/**
 * The alarm of 9:00 on the 22nd. An exact alarm lets the app start a foreground service; the inexact
 * one (without exact alarms) does not, and may arrive before 9:00, so then it is armed again.
 */
class DrawStartReceiver :
    BroadcastReceiver(),
    KoinComponent {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        // Before 9:00 it is armed again, closer; one reading of the clock decides both cases.
        if (DrawWatch.scheduleStart(context)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                DrawWatch.onDrawStart(context)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Backup of the alarm, scheduled with WorkManager. */
class DrawStartWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DrawWatch.onDrawStart(applicationContext)
        return Result.success()
    }
}
