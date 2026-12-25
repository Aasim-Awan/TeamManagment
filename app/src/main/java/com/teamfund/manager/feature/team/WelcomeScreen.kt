package com.teamfund.manager.feature.team

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teamfund.manager.R
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.OnBoard
import com.teamfund.manager.core.designsystem.Pegs
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.board
import com.teamfund.manager.feature.settings.RestoreSheet
import com.teamfund.manager.feature.settings.rememberBackupPicker

/** Shown in place of the Team tab until there is a team. */
@Composable
fun WelcomeScreen(viewModel: TeamViewModel, onStart: () -> Unit) {
    val pickBackup = rememberBackupPicker(viewModel)
    RestoreSheet(viewModel, hasRecords = false, onRestored = {})
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.board).statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.offset(x = (-12).dp)) {
                    Image(painterResource(R.drawable.ic_app_logo_foreground), contentDescription = null, modifier = Modifier.size(60.dp))
                    Text("SquadTally", style = MaterialTheme.typography.titleMedium, color = OnBoard)
                }
                Text(
                    "Know who has paid and who still owes.",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.displaySmall,
                    color = OnBoard
                )
                // Decoration here: there is no team to count yet.
                Column(Modifier.clearAndSetSemantics { }) { Pegs(paid = 6, total = 8) }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                RuledRow("Split a cost", "Ground, balls, umpire or transport", minHeight = 72.dp)
                RuledRow("Tap Mark paid when money comes in", "The fund total updates at once", minHeight = 72.dp)
                RuledRow("Share the result", "Score and who still owes, in one message", minHeight = 72.dp)
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Muted("No account needed. Your records stay on this phone and in its own backup.")
            AppButton("Set up my team", onStart, Modifier.fillMaxWidth().testTag("welcome_start"))
            AppButton("Restore a backup", pickBackup, kind = ButtonKind.LINE)
        }
    }
}
