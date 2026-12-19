package com.jesuslcorominas.aim.ui

import androidx.compose.ui.window.ComposeUIViewController
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.repository.PrizeNotifier
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.ui.di.initKoin
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import kotlinx.coroutines.MainScope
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
import platform.UserNotifications.UNUserNotificationCenter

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
    }

/** Entry points called from Swift (iosApp). */
object AimIos : KoinComponent {
    private val checkTickets: CheckTicketsUseCase by inject()

    /** Call once, at launch, before anything else. */
    fun start() {
        initKoin(iosModule)
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { _, _ -> }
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
