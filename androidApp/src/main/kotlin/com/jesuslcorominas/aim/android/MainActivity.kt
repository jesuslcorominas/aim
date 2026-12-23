package com.jesuslcorominas.aim.android

import android.Manifest
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import com.jesuslcorominas.aim.ui.App
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            askingNotifications = false
            lifecycleScope.launch { warnBeforeDraw() }
        }

    // While Android asks for notifications its own dialog is on top: the warning waits for the answer.
    private var askingNotifications = false
    private var warning: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askingNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        // Visible now, so Android lets the app start the draw service.
        lifecycleScope.launch {
            DrawWatch.onAppVisible(applicationContext)
            warnBeforeDraw()
        }
    }

    private suspend fun warnBeforeDraw() {
        if (askingNotifications) return
        val missing = DrawWatch.preDrawWarning(applicationContext) ?: return
        // Called from onStart, where the lifecycle is not STARTED yet: waits for it rather than skip.
        lifecycle.withStarted { if (!askingNotifications) showWarning(missing) }
    }

    override fun onStop() {
        warning?.dismiss()
        warning = null
        super.onStop()
    }

    /** Before the draw: tells what the app cannot do at 9:00 without the permission, and leads to it. */
    private fun showWarning(missing: DrawWatch.Warning) {
        if (warning?.isShowing == true || isFinishing) return
        val message =
            when (missing) {
                DrawWatch.Warning.NOTIFICATIONS -> R.string.pre_draw_notifications
                DrawWatch.Warning.EXACT_ALARMS -> R.string.pre_draw_exact_alarms
            }
        warning =
            AlertDialog
                .Builder(this)
                .setTitle(R.string.pre_draw_title)
                .setMessage(message)
                .setPositiveButton(R.string.pre_draw_allow) { _, _ ->
                    // What is missing may have changed while the dialog was open: checked again.
                    lifecycleScope.launch {
                        val now = DrawWatch.preDrawWarning(applicationContext) ?: return@launch
                        openSettings(settingsFor(now))
                    }
                }.setNegativeButton(R.string.pre_draw_not_now) { _, _ ->
                    // This dialog is closing: a different warning may take its place.
                    warning = null
                    lifecycleScope.launch {
                        when (val now = DrawWatch.preDrawWarning(applicationContext)) {
                            missing -> DrawWatch.dismissPreDrawWarning(applicationContext)
                            null -> Unit
                            else -> lifecycle.withStarted { showWarning(now) }
                        }
                    }
                }.show()
    }

    private fun settingsFor(missing: DrawWatch.Warning): Intent =
        when (missing) {
            DrawWatch.Warning.NOTIFICATIONS ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            DrawWatch.Warning.EXACT_ALARMS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                } else {
                    Intent(Settings.ACTION_SETTINGS)
                }
        }

    /** Some devices lack the specific screen: then the app's own page, and at worst the settings. */
    private fun openSettings(intent: Intent) {
        val fallbacks =
            listOf(
                intent,
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
                Intent(Settings.ACTION_SETTINGS),
            )
        for (candidate in fallbacks) {
            try {
                startActivity(candidate)
                return
            } catch (_: ActivityNotFoundException) {
                // Try the next one.
            }
        }
    }
}
