package com.teamfund.manager.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.teamfund.manager.core.designsystem.TeamFundTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpdateSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun asksToUpdate_thenToRestart() {
        var state by mutableStateOf(UpdateState.AVAILABLE)
        val taps = mutableListOf<String>()
        compose.setContent {
            TeamFundTheme(darkTheme = false) { UpdateSheet(state, { taps += "download" }, { taps += "restart" }, { taps += "later" }) }
        }
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/ui-check/40-update.png")
        compose.onNodeWithText("Update").performClick()
        compose.onNodeWithText("Later").performClick()
        state = UpdateState.READY
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/ui-check/41-restart.png")
        compose.onNodeWithText("Restart now").performClick()
        assertEquals(listOf("download", "later", "restart"), taps)
    }
}
