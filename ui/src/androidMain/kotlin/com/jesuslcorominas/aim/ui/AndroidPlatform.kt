package com.jesuslcorominas.aim.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.repository.PrizeNotifier
import com.jesuslcorominas.aim.ui.tickets.AndroidTicketPhotoStore
import com.jesuslcorominas.aim.ui.tickets.TicketPhotoStore
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import org.koin.dsl.module

private const val CHANNEL_ID = "prizes"

/** Local notifications, one per number; the id is the number so a new amount replaces the old one. */
class AndroidNotifier(
    private val context: Context,
) : PrizeNotifier {
    override fun notify(prizes: List<PrizeNotification>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        createChannel(context)
        val launch =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                PendingIntent.getActivity(
                    context,
                    0,
                    it,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            }
        val manager = NotificationManagerCompat.from(context)
        prizes.forEach { prize ->
            val notification =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.star_on)
                    .setContentTitle(NotificationText.title(prize))
                    .setContentText(NotificationText.body(prize))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(launch)
                    .build()
            manager.notify(prize.number.toInt(), notification)
        }
    }

    companion object {
        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Premios", NotificationManager.IMPORTANCE_HIGH)
            channel.description = "Aviso cuando uno de tus números tiene premio"
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

fun androidPlatformModule(context: Context) =
    module {
        single<Settings> { SharedPreferencesSettings(context.getSharedPreferences("aim", Context.MODE_PRIVATE)) }
        single<PrizeNotifier> { AndroidNotifier(context) }
        single<TicketPhotoStore> { AndroidTicketPhotoStore(context) }
    }
