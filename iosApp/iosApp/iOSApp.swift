import BackgroundTasks
import SwiftUI
import UIKit
import UserNotifications
import AimUi

/// Starts the shared code and the background checks.
///
/// iOS has no way to run code every 5 minutes in the background: Background App Refresh runs when the
/// system decides (usage, battery, network). The app asks for the earliest time allowed, 5 minutes
/// ahead, and checks every 5 minutes while it is open. At 9:00 on the 22nd a local notification asks
/// the user to open it (see AimIos).
class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    static let checkTaskId = "com.jesuslcorominas.aim.check"

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        AimIos.shared.start()
        UNUserNotificationCenter.current().delegate = self
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Self.checkTaskId, using: nil) { task in
            // swiftlint:disable:next force_cast
            self.handleCheck(task: task as! BGAppRefreshTask)
        }
        Self.scheduleCheck()
        return true
    }

    static func scheduleCheck() {
        let request = BGAppRefreshTaskRequest(identifier: checkTaskId)
        // Before the draw there is nothing to check: the first refresh is asked for 9:00 on the 22nd.
        request.earliestBeginDate = Date(timeIntervalSinceNow: AimIos.shared.nextBackgroundCheckDelaySeconds())
        try? BGTaskScheduler.shared.submit(request)
    }

    private func handleCheck(task: BGAppRefreshTask) {
        Self.scheduleCheck()
        task.expirationHandler = {
            task.setTaskCompleted(success: false)
        }
        AimIos.shared.checkInBackground { success in
            task.setTaskCompleted(success: success.boolValue)
        }
    }

    /// Shows the prize banner also while the app is open.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound, .list])
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
