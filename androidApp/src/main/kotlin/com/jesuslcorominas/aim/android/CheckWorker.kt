package com.jesuslcorominas.aim.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.toJavaDuration

/** Checks the numbers in the background and notifies the prizes. */
class CheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params),
    KoinComponent {
    private val checkTickets: CheckTicketsUseCase by inject()

    override suspend fun doWork(): Result {
        val outcome = checkTickets()
        // The chain re-arms itself even after a failure: the next round tries again. Before the draw it
        // sleeps until 9:00 on the 22nd instead of waking up every 5 minutes for nothing. After 14:30 it
        // stops; the periodic job still wakes up but requests nothing.
        if (tags.contains(CheckScheduler.CHAIN) && outcome !is CheckTicketsUseCase.Outcome.OutsideWindow) {
            val delay =
                (outcome as? CheckTicketsUseCase.Outcome.BeforeDraw)
                    ?.let { (it.startsAtEpochMillis - System.currentTimeMillis()).milliseconds }
                    ?: DrawCalendar.CHECK_INTERVAL
            CheckScheduler.scheduleNext(applicationContext, delay)
        }
        return Result.success(workDataOf(outcome))
    }

    private fun workDataOf(outcome: CheckTicketsUseCase.Outcome) =
        androidx.work.workDataOf("outcome" to outcome::class.simpleName)
}

/**
 * Background checks. WorkManager's periodic work cannot run more often than every 15 minutes, so a
 * one-off job that schedules the next one 5 minutes later gives the 5-minute rhythm, and the periodic
 * job keeps it going if the chain is lost (reboot, force stop). Doze can still delay both.
 */
object CheckScheduler {
    const val CHAIN = "check-chain"
    private const val PERIODIC = "check-periodic"
    private const val PERIODIC_MINUTES = 15L

    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(context: Context) {
        val periodic =
            PeriodicWorkRequestBuilder<CheckWorker>(PERIODIC_MINUTES, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
        enqueueChain(context, ExistingWorkPolicy.KEEP)
    }

    fun scheduleNext(
        context: Context,
        delay: Duration = DrawCalendar.CHECK_INTERVAL,
    ) = enqueueChain(context, ExistingWorkPolicy.APPEND_OR_REPLACE, delay)

    private fun enqueueChain(
        context: Context,
        policy: ExistingWorkPolicy,
        delay: Duration = DrawCalendar.CHECK_INTERVAL,
    ) {
        val next =
            OneTimeWorkRequestBuilder<CheckWorker>()
                .setInitialDelay(delay.coerceAtLeast(Duration.ZERO).toJavaDuration())
                .setConstraints(constraints)
                .addTag(CHAIN)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(CHAIN, policy, next)
    }
}
