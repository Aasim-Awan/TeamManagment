package com.teamfund.manager.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Muted

@Composable
fun UpdateSheet(state: UpdateState, onDownload: () -> Unit, onRestart: () -> Unit, onLater: () -> Unit) = when (state) {
    UpdateState.AVAILABLE -> Ask("A new version is ready", "It downloads while you keep using the app. Your records stay as they are.", "Update", onDownload, onLater)
    UpdateState.READY -> Ask("Restart to finish the update", "The new version is downloaded. Restarting takes a few seconds.", "Restart now", onRestart, onLater)
    UpdateState.NONE, UpdateState.DOWNLOADING -> Unit
}

@Composable
private fun Ask(title: String, message: String, action: String, onAction: () -> Unit, onLater: () -> Unit) {
    AppSheet(title, onLater) {
        Muted(message)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton(action, onAction, Modifier.fillMaxWidth())
            AppButton("Later", onLater, Modifier.fillMaxWidth(), kind = ButtonKind.LINE)
        }
    }
}
