package com.teamfund.manager.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.BuildConfig
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.Chevron
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.PickSheet
import com.teamfund.manager.core.designsystem.RemoveSheet
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.designsystem.StatusText
import com.teamfund.manager.core.util.AppPrivacy
import com.teamfund.manager.core.util.Currencies
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.MoneyFormatter
import com.teamfund.manager.domain.model.DueSchedule
import com.teamfund.manager.feature.history.ExportSheet
import com.teamfund.manager.feature.team.LanguageChoice
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count

@Composable
fun SettingsScreen(
    viewModel: TeamViewModel,
    onBack: () -> Unit,
    onPayTo: () -> Unit,
    onDues: () -> Unit,
    onSeasons: () -> Unit,
    onKit: () -> Unit,
    onRules: () -> Unit,
    onDeleted: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val theme by viewModel.themeMode.collectAsStateWithLifecycle("SYSTEM")
    val sharing by viewModel.shareSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val team = state.team ?: return LoadingScreen()
    var sheet by rememberSaveable { mutableStateOf("") }
    val close = { sheet = "" }

    fun read(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }.getOrNull()
    val importPayments = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importCsv(read(uri), expenses = false)
    }
    val importExpenses = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importCsv(read(uri), expenses = true)
    }

    val lastBackup by viewModel.lastBackup.collectAsStateWithLifecycle(null)
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.backUp { context.contentResolver.openOutputStream(uri, "wt") }
    }
    val pickBackup = rememberBackupPicker(viewModel)

    AppScreen("Settings", onBack = onBack) {
        Section(team.name) {
            RuledRow("Where players pay you", sharing?.account?.line ?: "Not set up", onPayTo) { Chevron() }
            val due = state.dueSchedules.filter { it.isActive }.minByOrNull { it.nextDueDate }
            RuledRow(
                "Monthly dues",
                due?.let { "${state.money(it.amountMinorUnits)} each, ${nextDue(it)}" } ?: "Not set up",
                onDues
            ) { Chevron() }
            RuledRow("Season", state.activeSeason?.name ?: "Not set up", onSeasons) { Chevron() }
            RuledRow("Kit", "Balls, pads and stock", onKit) { Chevron() }
            RuledRow("Currency", Currencies.label(team.currencyCode), { sheet = "currency" }) { Chevron() }
        }
        LanguageChoice(sharing?.language ?: MessageLanguage.ENGLISH, viewModel::setMessageLanguage, "Message language")
        Choices(
            listOf("SYSTEM" to "Phone", "LIGHT" to "Light", "DARK" to "Dark"),
            { it == theme }, viewModel::setThemeMode, label = "Theme"
        )
        Section("Your data") {
            RuledRow("Back up", lastBackup?.let { "Last backup ${DateTimeUtils.formatDate(it).replaceFirstChar(Char::lowercase)}" } ?: "Save everything to one file", {
                if (!isSaving) saveBackup.launch("SquadTally-backup-${java.time.LocalDate.now()}.zip")
            }) { Chevron() }
            RuledRow("Restore a backup", "Replaces everything on this phone", pickBackup) { Chevron() }
            if (viewModel.hasBeforeRestore()) {
                RuledRow("Go back to before the restore", "The records you had here", viewModel::openBeforeRestore) { Chevron() }
            }
            RuledRow("Export", "CSV files", { sheet = "export" }) { Chevron() }
            RuledRow("Import", "From a SquadTally CSV", { sheet = "import" }) { Chevron() }
            RuledRow("Delete everything", onClick = { sheet = "delete" }, titleColor = MaterialTheme.colorScheme.error) { Chevron() }
        }
        Section("About") {
            RuledRow("Help", "How payments work", onRules) { Chevron() }
            if (BuildConfig.SUPPORT_EMAIL.isNotBlank()) {
                RuledRow("Support", BuildConfig.SUPPORT_EMAIL, {
                    open(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${BuildConfig.SUPPORT_EMAIL}")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "SquadTally ${BuildConfig.VERSION_NAME} support")
                    })
                }) { Chevron() }
            }
            RuledRow("Privacy", onClick = { sheet = "privacy" }) { Chevron() }
            RuledRow("Share SquadTally", onClick = {
                val link = if (BuildConfig.PUBLIC_APP_URL.startsWith("https://")) "\n${BuildConfig.PUBLIC_APP_URL}" else ""
                open(context, Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "SquadTally keeps track of who has paid the team and who still owes. It works offline.$link")
                }, "Share SquadTally"))
            }) { Chevron() }
        }
        MutedSmall("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    }

    RestoreSheet(viewModel, hasRecords = true, onRestored = onDeleted)
    when (sheet) {
        "currency" -> PickSheet(
            "Currency", Currencies.choices(team.currencyCode), team.currencyCode, viewModel::setCurrency, close,
            message = "This changes the symbol only. The amounts you entered stay the same."
        )
        "export" -> ExportSheet(state, close)
        "import" -> AppSheet("Import a CSV file", close) {
            Column {
                RuledRow("Money paid up front", onClick = { close(); importPayments.launch("text/*") }) { Chevron() }
                RuledRow("Expenses", onClick = { close(); importExpenses.launch("text/*") }) { Chevron() }
            }
            Muted("Use a file exported from SquadTally. Imported expenses are not shared between players.")
        }
        "privacy" -> AppSheet("Privacy", close) {
            Text(AppPrivacy.disclosure, style = MaterialTheme.typography.bodyMedium)
            if (BuildConfig.PRIVACY_POLICY_URL.startsWith("https://")) {
                LinkButton("Open the public policy", { open(context, Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))) })
            }
        }
        "delete" -> RemoveSheet(
            "Delete everything?",
            "This deletes ${if (state.teams.size == 1) "your team" else "all ${state.teams.size} teams"}, with every player, match and money record on this phone. Files you exported or backed up stay. This cannot be undone.",
            "Delete everything",
            onRemove = { close(); viewModel.deleteEverything(onDeleted) },
            onDismiss = close
        )
    }
}

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app on this phone can open that.", Toast.LENGTH_LONG).show()
    }
}

private fun nextDue(schedule: DueSchedule): String =
    if (schedule.nextDueDate <= System.currentTimeMillis()) "due now" else "next on ${DateTimeUtils.formatDate(schedule.nextDueDate)}"

@Composable
fun DuesScreen(viewModel: TeamViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val schedules = state.dueSchedules.filter { it.isActive }
    var name by rememberSaveable { mutableStateOf("") }
    var eachText by rememberSaveable { mutableStateOf("") }
    val each = MoneyFormatter.toMinorUnits(eachText)
    // The first one needs no name of its own.
    val savedName = name.trim().ifEmpty { if (schedules.isEmpty()) "Monthly dues" else "" }

    AppScreen(
        "Monthly dues",
        onBack = onBack,
        footer = {
            AppButton(
                "Save", { viewModel.addMonthlyDues(savedName, each) { name = ""; eachText = ""; onBack() } },
                Modifier.fillMaxWidth().testTag("save_dues"), enabled = savedName.isNotEmpty() && each > 0L && !isSaving
            )
        }
    ) {
        if (schedules.isNotEmpty()) {
            Column {
                schedules.forEach {
                    RuledRow(it.name, nextDue(it).replaceFirstChar(Char::uppercase), minHeight = 72.dp) {
                        Amount(state.money(it.amountMinorUnits))
                        LinkButton("Stop", { viewModel.stopDues(it) }, Modifier.padding(start = 16.dp).testTag("stop_dues"))
                    }
                }
            }
        }
        Text(
            "From the 1st of next month, the Team tab asks each month if you want to charge ${count(state.activePlayers.size, "player")}. Nothing is charged until you say yes.",
            style = MaterialTheme.typography.bodyLarge
        )
        if (schedules.isNotEmpty()) Text("Another regular charge", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppField("Name", name, { name = it }, Modifier.weight(1f), if (schedules.isEmpty()) "Monthly dues" else "Net fees", testTag = "dues_name")
            AppField("Each", eachText, { eachText = it }, Modifier.weight(1f), "0", KeyboardType.Decimal, testTag = "dues_amount")
        }
    }
}

@Composable
fun SeasonsScreen(viewModel: TeamViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    AppScreen(
        "Seasons",
        onBack = onBack,
        footer = {
            AppButton(
                "Start new season", { viewModel.startSeason(name, onBack) },
                Modifier.fillMaxWidth().testTag("save_season"), enabled = name.isNotBlank() && !isSaving
            )
        }
    ) {
        if (state.seasons.isNotEmpty()) Column {
            state.seasons.forEach { season ->
                val matches = state.matches.count { it.seasonId == season.id }
                RuledRow(season.name, count(matches, "match", "matches"), minHeight = 68.dp) {
                    if (season.isActive) StatusText("Now", MaterialTheme.colorScheme.secondary)
                    else LinkButton("Switch to this", { viewModel.switchSeason(season) })
                }
            }
        }
        Muted("New matches go into the current season. Older ones stay where they are.")
        AppField("New season", name, { name = it }, placeholder = "Spring 2027", testTag = "season_name")
    }
}
