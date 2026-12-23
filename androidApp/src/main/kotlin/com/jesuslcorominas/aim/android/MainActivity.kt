package com.jesuslcorominas.aim.android

import android.Manifest
import android.app.AlertDialog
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
import com.jesuslcorominas.aim.ui.App
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private var warning: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        // Visible now, so Android lets the app start the draw service.
        lifecycleScope.launch {
            DrawWatch.onAppVisible(applicationContext)
            DrawWatch.preDrawWarning(applicationContext)?.let(::showWarning)
        }
    }

    override fun onStop() {
        warning?.dismiss()
        warning = null
        super.onStop()
    }

    /** Before the draw: tells what the app cannot do at 9:00 without the permission, and leads to it. */
    private fun showWarning(missing: DrawWatch.Warning) {
        if (warning?.isShowing == true || isFinishing) return
        val (message, settings) =
            when (missing) {
                DrawWatch.Warning.NOTIFICATIONS ->
                    R.string.pre_draw_notifications to
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                DrawWatch.Warning.EXACT_ALARMS ->
                    R.string.pre_draw_exact_alarms to
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                        } else {
                            Intent(Settings.ACTION_SETTINGS)
                        }
            }
        warning =
            AlertDialog
                .Builder(this)
                .setTitle(R.string.pre_draw_title)
                .setMessage(message)
                .setPositiveButton(R.string.pre_draw_allow) { _, _ -> startActivity(settings) }
                .setNegativeButton(R.string.pre_draw_not_now) { _, _ ->
                    DrawWatch.dismissPreDrawWarning(applicationContext)
                }.show()
    }
}
