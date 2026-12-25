package com.teamfund.manager.update

import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.teamfund.manager.core.util.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UpdateState { NONE, AVAILABLE, DOWNLOADING, READY }

/**
 * Google Play in-app updates: ask, download in the background, then ask for a restart.
 * There is no forced update, because its minimum version would have to come from the internet and
 * this app has no internet permission. Debug and sideloaded builds never see an update.
 *
 * Create it in `onCreate`, before the activity starts, so the result launcher is registered in time.
 */
class AppUpdateController(
    activity: ComponentActivity,
    private val manager: AppUpdateManager = AppUpdateManagerFactory.create(activity)
) : DefaultLifecycleObserver {

    private val _state = MutableStateFlow(UpdateState.NONE)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Set by "Later": no more questions until the app is opened again. */
    private var snoozed = false

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            AppLog.i("Update: declined in Google Play")
            later()
        }
    }

    private val listener = InstallStateUpdatedListener { install ->
        when (install.installStatus()) {
            InstallStatus.DOWNLOADED -> ready()
            InstallStatus.FAILED, InstallStatus.CANCELED -> {
                AppLog.w("Update: download stopped, code ${install.installErrorCode()}")
                _state.value = UpdateState.NONE
            }
            else -> Unit
        }
    }

    init {
        manager.registerListener(listener)
        activity.lifecycle.addObserver(this)
    }

    /** Runs on app start and every return to the app. */
    override fun onResume(owner: LifecycleOwner) {
        manager.appUpdateInfo.addOnSuccessListener(::onInfo).addOnFailureListener { AppLog.w("Update: check failed", it) }
    }

    override fun onDestroy(owner: LifecycleOwner) = manager.unregisterListener(listener)

    private fun onInfo(info: AppUpdateInfo) {
        when {
            info.installStatus() == InstallStatus.DOWNLOADED -> ready()
            snoozed || _state.value != UpdateState.NONE -> Unit
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                AppLog.i("Update: version ${info.availableVersionCode()} offered")
                _state.value = UpdateState.AVAILABLE
            }
        }
    }

    private fun ready() {
        if (snoozed && _state.value != UpdateState.DOWNLOADING) return
        if (_state.value != UpdateState.READY) AppLog.i("Update: downloaded")
        _state.value = UpdateState.READY
    }

    /** The user wants the update; Google Play asks once more and downloads it. */
    fun download() {
        _state.value = UpdateState.DOWNLOADING
        manager.appUpdateInfo.addOnSuccessListener { info ->
            val started = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) && runCatching {
                manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build())
            }.getOrDefault(false)
            AppLog.i("Update: download ${if (started) "started" else "not started"}")
            if (!started) _state.value = UpdateState.NONE
        }.addOnFailureListener {
            AppLog.w("Update: download not started", it)
            _state.value = UpdateState.NONE
        }
    }

    fun later() {
        snoozed = true
        _state.value = UpdateState.NONE
    }

    /** Installs the downloaded version and opens the app again. */
    fun restart() {
        AppLog.i("Update: restart")
        manager.completeUpdate()
    }
}
