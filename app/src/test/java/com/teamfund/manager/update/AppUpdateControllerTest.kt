package com.teamfund.manager.update

import androidx.activity.ComponentActivity
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Google's own fake stands in for the Play Store. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppUpdateControllerTest {
    private val screen = Robolectric.buildActivity(ComponentActivity::class.java).create()
    private val play = FakeAppUpdateManager(screen.get())
    private val updates = AppUpdateController(screen.get(), play)

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun openApp() { screen.start().resume(); idle() }
    private fun comeBack() { screen.pause().resume(); idle() }

    @Test fun noUpdate_staysSilent() {
        openApp()
        assertEquals(UpdateState.NONE, updates.state.value)
    }

    @Test fun update_isOffered_downloaded_andInstalledOnRestart() {
        play.setUpdateAvailable(2)
        openApp()
        assertEquals(UpdateState.AVAILABLE, updates.state.value)
        updates.download(); idle()
        assertTrue(play.isConfirmationDialogVisible)
        play.userAcceptsUpdate(); play.downloadStarts(); idle()
        assertEquals(UpdateState.DOWNLOADING, updates.state.value)
        play.downloadCompletes(); idle()
        assertEquals(UpdateState.READY, updates.state.value)
        updates.restart(); idle()
        assertTrue(play.isInstallSplashScreenVisible)
    }

    @Test fun later_isNotAskedAgainWhileTheAppIsOpen() {
        play.setUpdateAvailable(2)
        openApp()
        updates.later()
        comeBack()
        assertEquals(UpdateState.NONE, updates.state.value)
        assertFalse(play.isConfirmationDialogVisible)
    }

    @Test fun laterAfterTheDownload_isNotAskedAgainEither() {
        play.setUpdateAvailable(2)
        openApp()
        updates.download(); idle()
        play.userAcceptsUpdate(); play.downloadStarts(); play.downloadCompletes(); idle()
        updates.later()
        comeBack()
        assertEquals(UpdateState.NONE, updates.state.value)
    }

    @Test fun failedDownload_canBeOfferedAgain() {
        play.setUpdateAvailable(2)
        openApp()
        updates.download(); idle()
        play.userAcceptsUpdate(); play.downloadStarts(); play.downloadFails(); idle()
        assertEquals(UpdateState.NONE, updates.state.value)
        comeBack()
        assertEquals(UpdateState.AVAILABLE, updates.state.value)
    }
}
