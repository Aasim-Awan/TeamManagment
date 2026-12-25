package com.teamfund.manager

import android.app.Application
import com.teamfund.manager.core.common.AppContainer
import com.teamfund.manager.core.util.AppLog

class TeamFundApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppLog.i("App start ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appContainer = AppContainer(this)
    }
}
