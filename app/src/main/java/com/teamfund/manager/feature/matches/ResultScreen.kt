package com.teamfund.manager.feature.matches

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.BoardLabel
import com.teamfund.manager.core.designsystem.Chevron
import com.teamfund.manager.core.designsystem.FittingNumber
import com.teamfund.manager.core.designsystem.Lime
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.OnBoard
import com.teamfund.manager.core.designsystem.PaidCheck
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.designsystem.board
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.MatchPlayerStats
import com.teamfund.manager.domain.model.MatchPlayerStatus
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.domain.model.MatchTossWinner
import com.teamfund.manager.domain.model.SportType
import com.teamfund.manager.feature.team.TeamState
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count

private fun headline(result: MatchResult) = when (result) {
    MatchResult.WON -> "We won"
    MatchResult.LOST -> "We lost"
    MatchResult.DRAW -> "A draw"
    MatchResult.NO_RESULT -> "No result"
    MatchResult.UPCOMING -> "Not played yet"
}

@Composable
fun ResultScreen(
    matchId: Long,
    teamViewModel: TeamViewModel,
    viewModel: MatchesViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddCost: () -> Unit,
    onExpense: (Long) -> Unit,
    onStats: () -> Unit
) {
    LaunchedEffect(matchId) { viewModel.loadMatchDetail(matchId) }
    val state by teamViewModel.state.collectAsStateWithLifecycle()
    val detail by viewModel.detailState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var removing by rememberSaveable { mutableStateOf(false) }
    val match = state.matches.find { it.id == matchId } ?: return LoadingScreen()
    val owedByPlayer = openForMatch(state, matchId)
    val expenses = state.expenses.filter { it.matchId == matchId }
    val isCricket = state.team?.sport == SportType.CRICKET

    AppScreen(
        match.opponentName,
        onBack = onBack,
        actions = { LinkButton("Edit", onEdit) },
        banner = {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.board).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(headline(match.result), style = MaterialTheme.typography.titleLarge, color = Lime)
                if (scoreLine(match) != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f)) {
                            BoardLabel(state.team?.name.orEmpty())
                            FittingNumber(match.teamScore.orEmpty(), 56.sp, OnBoard)
                        }
                        Column(Modifier.weight(1f)) {
                            BoardLabel(match.opponentName)
                            FittingNumber(match.opponentScore.orEmpty(), 56.sp, OnBoard)
                        }
                    }
                }
                BoardLabel(listOfNotNull(DateTimeUtils.formatWeekday(match.date), match.venue).joinToString(", "))
            }
        },
        footer = { AppButton("Share result", { shareText(context, resultText(state, match, owedByPlayer)) }) }
    ) {
        val lines = listOfNotNull(
            MatchTossWinner.label(match.tossWinner, match.opponentName),
            match.playerOfTheMatchId?.let { "Best player: ${state.playerName(it)}" },
            match.notes?.takeIf { it.isNotBlank() }
        )
        if (lines.isNotEmpty()) Text(lines.joinToString("\n"), style = MaterialTheme.typography.bodyLarge)

        Section("Money") {
            if (owedByPlayer.isEmpty()) {
                RuledRow("Nothing left to collect") { PaidCheck() }
            } else {
                RuledRow("To collect", "From ${count(owedByPlayer.size, "player")}") { Amount(state.money(owedByPlayer.values.sum())) }
            }
        }
        Section("Costs", { LinkButton("Add", onAddCost) }) {
            if (expenses.isEmpty()) Muted("No costs for this match.", Modifier.padding(vertical = 12.dp))
            expenses.forEach { expense ->
                val sharers = expense.shares.count { it.playerId != 0L }
                RuledRow(expense.title, if (sharers == 0) "Team fund" else "Shared by $sharers", { onExpense(expense.id) }, 56.dp) {
                    Amount(state.money(expense.amountMinorUnits))
                }
            }
        }
        val played = detail.takeIf { it.match?.id == matchId }?.matchPlayers.orEmpty().filter { it.status == MatchPlayerStatus.SELECTED }
        if (played.isNotEmpty()) {
            Section("Who played") {
                val stats = detail.playerStats.associateBy { it.playerId }
                played.map { it.playerId }.sortedBy { state.playerName(it).lowercase() }.forEach { id ->
                    RuledRow(state.playerName(id), stats[id]?.let { statLine(it, isCricket) }, minHeight = 52.dp)
                }
                RuledRow(if (stats.isEmpty()) "Add player stats" else "Change player stats", onClick = onStats, minHeight = 56.dp) { Chevron() }
            }
        }
        Column {
            LinkButton("Export this match", { viewModel.exportMatchCsv()?.let { shareText(context, it) } })
            LinkButton("Delete this match", { removing = true })
        }
    }
    if (removing) {
        RemoveMatchSheet(match, onDismiss = { removing = false }) { removing = false; viewModel.deleteMatch(matchId, onBack) }
    }
}

/** What each player still owes for this match alone. */
internal fun openForMatch(state: TeamState, matchId: Long): Map<Long, Long> {
    val expenseIds = state.expenses.filter { it.matchId == matchId }.map { it.id }.toSet()
    val fineIds = state.fines.filter { it.matchId == matchId }.map { it.id }.toSet()
    return state.players.associate { player ->
        player.id to state.openCharges(player.id).filter { it.expenseId in expenseIds || it.fineId in fineIds }.sumOf { it.amountMinorUnits }
    }.filterValues { it > 0L }
}

private fun resultText(state: TeamState, match: Match, owed: Map<Long, Long>): String = buildString {
    appendLine("${state.team?.name} v ${match.opponentName}")
    appendLine(listOfNotNull(headline(match.result), scoreLine(match)).joinToString(", "))
    appendLine(listOfNotNull(DateTimeUtils.formatWeekday(match.date), match.venue).joinToString(", "))
    match.playerOfTheMatchId?.let { appendLine("Best player: ${state.playerName(it)}") }
    if (owed.isNotEmpty()) {
        appendLine()
        appendLine("Still to pay for this match:")
        owed.entries.sortedBy { state.playerName(it.key).lowercase() }.forEach { (id, amount) -> appendLine("${state.playerName(id)} ${state.money(amount)}") }
    }
}.trim()

private fun statLine(stats: MatchPlayerStats, isCricket: Boolean): String? = if (isCricket) {
    listOfNotNull(
        "${stats.runs}${if (stats.balls > 0) " off ${stats.balls}" else " runs"}".takeIf { stats.runs > 0 || stats.balls > 0 },
        count(stats.wickets, "wicket").takeIf { stats.wickets > 0 },
        count(stats.catches, "catch", "catches").takeIf { stats.catches > 0 }
    ).joinToString(", ").ifEmpty { null }
} else {
    count(stats.runs, "point").takeIf { stats.runs > 0 }
}

@Composable
fun StatsScreen(matchId: Long, teamViewModel: TeamViewModel, viewModel: MatchesViewModel, onBack: () -> Unit) {
    LaunchedEffect(matchId) { viewModel.loadMatchDetail(matchId) }
    val state by teamViewModel.state.collectAsStateWithLifecycle()
    val detail by viewModel.detailState.collectAsStateWithLifecycle()
    val match = detail.match?.takeIf { it.id == matchId } ?: return LoadingScreen()
    val playerIds = detail.matchPlayers.filter { it.status == MatchPlayerStatus.SELECTED }.map { it.playerId }
        .sortedBy { state.playerName(it).lowercase() }
    val saved = detail.playerStats.associateBy { it.playerId }
    val fields = if (state.team?.sport == SportType.CRICKET) listOf("Runs", "Balls", "Wickets", "Catches") else listOf("Points")
    // Typed values only; everything else keeps showing what is saved.
    var typed by rememberSaveable { mutableStateOf(mapOf<String, String>()) }

    fun savedValue(id: Long, field: String): Int = saved[id]?.let {
        when (field) {
            "Balls" -> it.balls
            "Wickets" -> it.wickets
            "Catches" -> it.catches
            else -> it.runs
        }
    } ?: 0

    fun value(id: Long, field: String): Int = typed["$id $field"]?.let { it.toIntOrNull() ?: 0 } ?: savedValue(id, field)

    AppScreen(
        "Player stats",
        onBack = onBack,
        footer = {
            AppButton("Save stats", {
                val stats = playerIds.map { id ->
                    (saved[id] ?: MatchPlayerStats(matchId = matchId, playerId = id)).copy(
                        runs = value(id, fields.first()),
                        balls = value(id, "Balls"),
                        wickets = value(id, "Wickets"),
                        catches = value(id, "Catches"),
                        isPlayerOfMatch = match.playerOfTheMatchId == id
                    )
                }
                viewModel.savePlayerStats(matchId, stats, onBack)
            }, Modifier.fillMaxWidth().testTag("save_stats"))
        }
    ) {
        playerIds.forEach { id ->
            Section(state.playerName(id)) {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fields.forEach { field ->
                        AppField(
                            field,
                            typed["$id $field"] ?: savedValue(id, field).takeIf { it > 0 }?.toString().orEmpty(),
                            { text -> typed = typed + ("$id $field" to text.filter(Char::isDigit).take(4)) },
                            Modifier.weight(1f), "0", KeyboardType.Number
                        )
                    }
                }
            }
        }
    }
}
