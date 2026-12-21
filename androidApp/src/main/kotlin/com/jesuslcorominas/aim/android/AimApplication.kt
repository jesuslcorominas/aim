package com.jesuslcorominas.aim.android

import android.app.Application
import com.jesuslcorominas.aim.ui.AndroidNotifier
import com.jesuslcorominas.aim.ui.androidPlatformModule
import com.jesuslcorominas.aim.ui.di.initKoin
import org.koin.android.ext.koin.androidContext

class AimApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(androidPlatformModule(this)) { androidContext(this@AimApplication) }
        AndroidNotifier.createChannel(this)
        DrawWatch.createChannels(this)
        CheckScheduler.schedule(this)
        DrawWatch.scheduleStart(this)
    }
}
