package com.tenura.app

import android.app.Application
import com.tenura.app.work.AutoBackupWorker
import com.tenura.app.work.DailyRentWorker
import com.tenura.app.work.Notifier

class TenuraApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReports.install(this)
        com.tenura.app.domain.PayLink.base = BuildConfig.PAY_LINK_BASE
        container = AppContainer(this)
        Notifier.createChannels(this)
        DailyRentWorker.schedule(this)
        // Also sets the 9 AM rent and 2 AM backup alarms, which fire even if the app isn't opened (OnTimeScheduler).
        AutoBackupWorker.sync(this, container.autoBackup.state.value.enabled, keepExisting = true)
    }
}
