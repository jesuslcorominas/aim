package com.jesuslcorominas.aim.ui

import androidx.compose.ui.window.ComposeUIViewController
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.repository.PrizeNotifier
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import com.jesuslcorominas.aim.ui.di.initKoin
import com.jesuslcorominas.aim.ui.tickets.NoTicketPhotoStore
import com.jesuslcorominas.aim.ui.tickets.TicketPhotoStore
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.time.Clock

/** Local notifications; the identifier is the number so a new amount replaces the old one. */
class IosNotifier : PrizeNotifier {
    override fun notify(prizes: List<PrizeNotification>) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        prizes.forEach { prize ->
            val content =
                UNMutableNotificationContent().apply {
                    setTitle(NotificationText.title(prize))
                    setBody(NotificationText.body(prize))
                    setSound(UNNotificationSound.defaultSound)
                }
            val request = UNNotificationRequest.requestWithIdentifier("prize-${prize.number}", content, null)
            center.addNotificationRequest(request, null)
        }
    }
}

private val iosModule =
    module {
        single<Settings> { NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults) }
        single<PrizeNotifier> { IosNotifier() }
        single<TicketPhotoStore> { NoTicketPhotoStore }
    }

/** Entry points called from Swift (iosApp). */
object AimIos : KoinComponent {
    private const val DRAW_START_ID = "draw-start"
    private const val MILLIS_PER_SECOND = 1_000.0
    private const val MIN_BACKGROUND_DELAY_SECONDS = 300.0

    private val checkTickets: CheckTicketsUseCase by inject()
    private val repository: TicketRepository by inject()

    /** Call once, at launch, before anything else. */
    fun start() {
        initKoin(iosModule)
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { _, _ -> }
        MainScope().launch {
            repository.state
                .map { it.tickets.isNotEmpty() }
                .distinctUntilChanged()
                .collect { hasTickets -> scheduleDrawStartReminder(hasTickets) }
        }
    }

    /**
     * iOS cannot run a service in the background, so at 9:00 on the 22nd a local notification asks the
     * user to open the app, which then checks every 5 minutes while it is in front.
     */
    private fun scheduleDrawStartReminder(hasTickets: Boolean) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removePendingNotificationRequestsWithIdentifiers(listOf(DRAW_START_ID))
        val now = Clock.System.now().toEpochMilliseconds()
        val start = DrawCalendar.upcomingDrawStart(now) ?: return
        if (!hasTickets) return
        val content =
            UNMutableNotificationContent().apply {
                setTitle("¡Empieza el sorteo!")
                setBody("Abre la app para seguir tus números en directo.")
                setSound(UNNotificationSound.defaultSound)
            }
        val trigger =
            UNTimeIntervalNotificationTrigger.triggerWithTimeInterval((start - now) / MILLIS_PER_SECOND, false)
        center.addNotificationRequest(
            UNNotificationRequest.requestWithIdentifier(DRAW_START_ID, content, trigger),
            null,
        )
    }

    /** Seconds until the next background refresh is worth asking for: 5 minutes, or the start of the draw. */
    fun nextBackgroundCheckDelaySeconds(): Double {
        val now = Clock.System.now().toEpochMilliseconds()
        val untilStart = DrawCalendar.upcomingDrawStart(now)?.let { (it - now) / MILLIS_PER_SECOND } ?: 0.0
        return maxOf(MIN_BACKGROUND_DELAY_SECONDS, untilStart)
    }

    /** One check for the background refresh task; [completion] gets whether it succeeded. */
    fun checkInBackground(completion: (Boolean) -> Unit) {
        MainScope().launch {
            val outcome = checkTickets()
            completion(outcome !is CheckTicketsUseCase.Outcome.Failed)
        }
    }
}

@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController { App() }
