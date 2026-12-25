package com.teamfund.manager.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RemoveSheet
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count

/** Picks a backup file; [RestoreSheet] then shows what is in it. */
@Composable
fun rememberBackupPicker(viewModel: TeamViewModel): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) viewModel.openBackup { resolver.openInputStream(uri) }
    }
    // Some file apps do not know zip files by type; the content is checked anyway.
    return { picker.launch(arrayOf("*/*")) }
}

@Composable
fun RestoreSheet(viewModel: TeamViewModel, hasRecords: Boolean, onRestored: () -> Unit) {
    val info = viewModel.openedBackup.collectAsStateWithLifecycle().value ?: return
    val content = "Backed up ${DateTimeUtils.formatDate(info.createdAt).replaceFirstChar(Char::lowercase)}, ${DateTimeUtils.formatTime(info.createdAt)}: " +
        "${info.teams.joinToString(", ").ifEmpty { "no teams" }}. ${count(info.players, "player")} and ${count(info.entries, "money entry", "money entries")}."
    if (hasRecords) {
        RemoveSheet(
            "Replace everything?",
            "$content It replaces all teams and records on this phone now. You can go back to them in Settings.",
            "Replace everything", onRemove = { viewModel.restoreBackup(onRestored) }, onDismiss = viewModel::closeBackup
        )
    } else {
        AppSheet("Restore this backup?", viewModel::closeBackup) {
            Muted(content)
            AppButton("Restore", { viewModel.restoreBackup(onRestored) })
        }
    }
}
