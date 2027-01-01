package com.teamfund.manager.feature.team

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Chevron
import com.teamfund.manager.core.designsystem.IconAction
import com.teamfund.manager.core.designsystem.Lime
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.OnLime
import com.teamfund.manager.core.designsystem.PaidCheck
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Scoreboard
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.designsystem.StatusText
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.domain.model.PlayerFinancialSummary

@Composable
fun TeamScreen(
    viewModel: TeamViewModel,
    onSettings: () -> Unit,
    onNewTeam: () -> Unit,
    onShareList: () -> Unit,
    onPlayer: (Long) -> Unit,
    onSpent: () -> Unit,
    onNewMatch: () -> Unit,
    onNewPlayer: () -> Unit,
    onDues: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return LoadingScreen()
    val team = state.team ?: return WelcomeScreen(viewModel, onNewTeam)
    var showTeams by rememberSaveable { mutableStateOf(false) }

    val active = state.summaries.filter { it.player.isActive }
    val owing = state.owing
    val paidUp = active.filter { it.amountTeamShouldCollectMinorUnits == 0L }
        .sortedWith(compareByDescending<PlayerFinancialSummary> { it.teamOwesMinorUnits }.thenByDescending { it.aheadMinorUnits }.thenBy { it.player.name.lowercase() })
    val former = state.summaries.filter { !it.player.isActive && it.amountTeamShouldCollectMinorUnits == 0L }
    val paidCount = active.count { it.amountTeamShouldCollectMinorUnits == 0L }

    AppScreen(
        title = team.name,
        onTitleClick = { showTeams = true },
        actions = { IconAction(Icons.Outlined.Tune, "Settings", onSettings, Modifier.testTag("settings_button")) },
        banner = {
            Scoreboard(
                fund = state.money(state.finance.teamFundBalanceMinorUnits),
                toCollect = if (state.hasNoRecords) null else state.money(state.finance.totalOutstandingDebtMinorUnits),
                // Until the first charge nobody has paid anything, so no block is lit.
                paid = if (state.hasNoRecords) 0 else paidCount,
                total = active.size,
                line = when {
                    active.isEmpty() -> "No players yet"
                    state.hasNoRecords -> "${count(active.size, "player")}, no charges yet"
                    paidCount == active.size -> "All ${count(active.size, "player")} are paid up"
                    else -> "$paidCount of ${count(active.size, "player")} are paid up"
                }
            )
        }
    ) {
        state.dueSchedules.filter { it.isActive && it.nextDueDate <= System.currentTimeMillis() && active.isNotEmpty() }.forEach { due ->
            Prompt(
                // The month tells a catch-up charge apart from a second charge of the same month.
                title = "${due.name} for ${DateTimeUtils.formatMonth(DateTimeUtils.toYearMonth(due.nextDueDate))}",
                line = "${state.money(due.amountMinorUnits)} from each of ${count(active.size, "player")}",
                action = "Charge",
                onAction = { viewModel.chargeDues(due) }
            )
        }

        if (state.hasNoRecords) {
            Section("Start with") {
                if (active.isEmpty()) RuledRow("Add players", "Names are enough", onNewPlayer, 72.dp) { Chevron() }
                RuledRow("We spent money", "Split a cost between players", onSpent, 72.dp) { Chevron() }
                RuledRow("New match", "Opponent, date and ground", onNewMatch, 72.dp) { Chevron() }
                RuledRow("Monthly dues", "The same amount from everyone", onDues, 72.dp) { Chevron() }
            }
        } else if (owing.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nobody owes anything.", style = MaterialTheme.typography.headlineMedium)
                state.matches.filter { it.result == MatchResult.UPCOMING && !DateTimeUtils.isBeforeToday(it.date) }.minByOrNull { it.date }?.let {
                    Muted("Next up is ${it.opponentName}, ${DateTimeUtils.formatWeekday(it.date)}.")
                }
            }
        } else {
            Section("Still to pay", { LinkButton("Share list", onShareList) }) {
                owing.forEach { summary -> OwingRow(state, summary, viewModel, onPlayer) }
            }
        }

        if (paidUp.isNotEmpty()) {
            Section(if (state.hasNoRecords) "Players" else "Paid up") {
                paidUp.forEach { summary -> PaidUpRow(state, summary) { onPlayer(summary.player.id) } }
            }
        }
        if (former.isNotEmpty()) {
            var showFormer by rememberSaveable { mutableStateOf(false) }
            LinkButton(if (showFormer) "Hide former players" else "Former players (${former.size})", { showFormer = !showFormer })
            if (showFormer) {
                Section("Former players") {
                    former.forEach { summary -> PaidUpRow(state, summary) { onPlayer(summary.player.id) } }
                }
            }
        }
    }

    if (showTeams) {
        AppSheet("Your teams", { showTeams = false }) {
            Column {
                state.teams.forEach { other ->
                    val isOpen = other.id == team.id
                    val toCollect = state.finance.totalOutstandingDebtMinorUnits
                    RuledRow(
                        title = other.name,
                        subtitle = if (isOpen) {
                            "${count(active.size, "player")}, " + if (toCollect > 0L) "${state.money(toCollect)} to collect" else "all paid up"
                        } else other.sport.displayName,
                        onClick = {
                            if (!isOpen) viewModel.switchTeam(other.id)
                            showTeams = false
                        },
                        minHeight = 72.dp
                    ) {
                        if (isOpen) StatusText("Open now", MaterialTheme.colorScheme.secondary) else Chevron()
                    }
                }
            }
            Muted("Each team has its own players, money and matches.")
            AppButton("Add a team", { showTeams = false; onNewTeam() })
        }
    }
}

@Composable
private fun OwingRow(state: TeamState, summary: PlayerFinancialSummary, viewModel: TeamViewModel, onPlayer: (Long) -> Unit) {
    val player = summary.player
    val owed = summary.amountTeamShouldCollectMinorUnits
    // What they owe for is listed on the player screen only.
    val subtitle = if (player.isActive) null else "Left the team"
    RuledRow(player.name, subtitle, { onPlayer(player.id) }, 66.dp) {
        Amount(state.money(owed))
        MarkPaidButton(player.name) { viewModel.playerPaid(player.id, owed) }
    }
}

@Composable
fun MarkPaidButton(playerName: String, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    AppButton(
        "Mark paid",
        { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        Modifier.widthIn(min = 98.dp).testTag("mark_paid_$playerName").semantics { contentDescription = "Mark $playerName paid" },
        kind = ButtonKind.PAID,
        minHeight = 48.dp
    )
}

@Composable
private fun PaidUpRow(state: TeamState, summary: PlayerFinancialSummary, onClick: () -> Unit) {
    val owes = summary.teamOwesMinorUnits
    val ahead = summary.aheadMinorUnits
    val subtitle = if (owes > 0L) {
        state.expenses.filter { it.paidByPlayerId == summary.player.id }.maxByOrNull { it.date }?.let { "Paid for ${it.title}" }
    } else null
    RuledRow(summary.player.name, subtitle, onClick, 52.dp) {
        when {
            owes > 0L -> {
                MutedSmall("We owe")
                Amount(state.money(owes))
            }
            ahead > 0L -> StatusText("${state.money(ahead)} paid extra", MaterialTheme.colorScheme.secondary)
            state.hasNoRecords -> Chevron()
            else -> PaidCheck()
        }
    }
}

/** Something waiting for a yes: dues to charge, a match to finish. */
@Composable
fun Prompt(title: String, line: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(Lime).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = OnLime)
            Text(line, style = MaterialTheme.typography.bodySmall, color = OnLime)
        }
        androidx.compose.material3.Button(
            onClick = onAction,
            modifier = Modifier.testTag("prompt_$action"),
            shape = MaterialTheme.shapes.small,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = OnLime, contentColor = androidx.compose.ui.graphics.Color.White)
        ) { Text(action, style = MaterialTheme.typography.titleSmall) }
    }
}
