package com.teamfund.manager.feature.matches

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.PickSheet
import com.teamfund.manager.core.designsystem.PickerField
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MoneyFormatter
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.domain.model.MatchTossWinner
import com.teamfund.manager.feature.team.TeamState
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count

/** After the game: score, who played and the fees, in one form. Also changes a finished match. */
@Composable
fun FinishMatchScreen(
    matchId: Long,
    teamViewModel: TeamViewModel,
    viewModel: MatchesViewModel,
    onBack: () -> Unit,
    onEditFixture: () -> Unit,
    onDone: () -> Unit
) {
    val state by teamViewModel.state.collectAsStateWithLifecycle()
    val matchesState by viewModel.uiState.collectAsStateWithLifecycle()
    var data by remember { mutableStateOf<Pair<MatchEditData, Set<Long>>?>(null) }
    LaunchedEffect(matchId, matchesState.isLoading) {
        if (!matchesState.isLoading && data == null) {
            data = viewModel.fetchMatchForEdit(matchId)?.let { it to viewModel.suggestedLineUp(matchId) }
        }
    }
    val (edit, lineUp) = data ?: return LoadingScreen()
    if (state.isLoading) return LoadingScreen()
    FinishForm(state, edit, lineUp, viewModel, onBack, onEditFixture, onDone)
}

@Composable
private fun FinishForm(
    state: TeamState,
    edit: MatchEditData,
    suggestedLineUp: Set<Long>,
    viewModel: MatchesViewModel,
    onBack: () -> Unit,
    onEditFixture: () -> Unit,
    onDone: () -> Unit
) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val match = edit.match
    val isFirstFinish = match.result == MatchResult.UPCOMING
    // A ground cost entered by hand is already shared out, so the form must not charge it again.
    val groundEnteredByHand = edit.hasGroundExpense && match.groundFeeMinorUnits == 0L
    val last = state.matches.filter { it.id != match.id && it.result != MatchResult.UPCOMING }.maxByOrNull { it.date }
    val useLast = isFirstFinish && match.matchFeeMinorUnits == 0L && match.groundFeeMinorUnits == 0L &&
        last != null && last.matchFeeMinorUnits + last.groundFeeMinorUnits > 0L

    var result by rememberSaveable { mutableStateOf(match.result) }
    var ours by rememberSaveable { mutableStateOf(match.teamScore.orEmpty()) }
    var theirs by rememberSaveable { mutableStateOf(match.opponentScore.orEmpty()) }
    var played by rememberSaveable { mutableStateOf(edit.selectedXi.ifEmpty { if (isFirstFinish) suggestedLineUp else emptySet() }.toList()) }
    var feeText by rememberSaveable { mutableStateOf(MoneyFormatter.toInput(if (useLast) last!!.matchFeeMinorUnits else match.matchFeeMinorUnits)) }
    var groundText by rememberSaveable {
        mutableStateOf(if (groundEnteredByHand) "" else MoneyFormatter.toInput(if (useLast) last!!.groundFeeMinorUnits else match.groundFeeMinorUnits))
    }
    var toss by rememberSaveable { mutableStateOf(match.tossWinner.orEmpty()) }
    var bestPlayerId by rememberSaveable { mutableStateOf(match.playerOfTheMatchId) }
    var note by rememberSaveable { mutableStateOf(match.notes.orEmpty()) }
    var showMore by rememberSaveable { mutableStateOf(toss.isNotEmpty() || bestPlayerId != null || note.isNotEmpty()) }
    var pickBest by rememberSaveable { mutableStateOf(false) }

    val fee = MoneyFormatter.toMinorUnits(feeText)
    val ground = MoneyFormatter.toMinorUnits(groundText)
    // Saved fees that were never charged stay that way unless the amount changes.
    val chargesFee = isFirstFinish || edit.hasFeeCharges || fee != match.matchFeeMinorUnits
    val chargesGround = isFirstFinish || edit.hasGroundExpense || ground != match.groundFeeMinorUnits
    val each = (if (chargesFee) fee else 0L) + if (chargesGround && played.isNotEmpty()) ground / played.size else 0L
    val pickable = state.players.filter { it.isActive || it.id in edit.selectedXi }
    val missing = when {
        result == MatchResult.UPCOMING -> "Choose the result."
        played.isEmpty() && fee + ground > 0L -> "Choose who played."
        else -> null
    }

    AppScreen(
        "${match.opponentName}, ${DateTimeUtils.formatDate(match.date)}",
        onBack = onBack,
        footer = {
            Text(
                missing ?: when {
                    each == 0L -> "No fees for this match."
                    isFirstFinish -> "${count(played.size, "player")} will owe ${state.money(each)}${if (played.size == 1) "" else " each"}."
                    else -> "${count(played.size, "player")}, ${state.money(each)}${if (played.size == 1) "" else " each"}."
                },
                style = MaterialTheme.typography.bodyLarge
            )
            AppButton(
                if (isFirstFinish) "Finish match" else "Save changes",
                {
                    viewModel.saveMatch(
                        match.copy(
                            result = result, teamScore = ours.trim().ifEmpty { null }, opponentScore = theirs.trim().ifEmpty { null },
                            tossWinner = toss.ifEmpty { null }, playerOfTheMatchId = bestPlayerId, notes = note.trim().ifEmpty { null },
                            matchFeeMinorUnits = fee, groundFeeMinorUnits = ground
                        ),
                        played.toSet(), chargesFee, chargesGround
                    ) { onDone() }
                },
                Modifier.fillMaxWidth().testTag("finish_match"),
                enabled = missing == null && !isSaving
            )
        }
    ) {
        Choices(
            listOf(MatchResult.WON, MatchResult.LOST, MatchResult.DRAW, MatchResult.NO_RESULT).map { it to if (it == MatchResult.NO_RESULT) "No result" else it.displayName },
            { it == result }, { result = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppField("Our score", ours, { ours = it }, Modifier.weight(1f), testTag = "our_score")
            AppField(match.opponentName, theirs, { theirs = it }, Modifier.weight(1f), testTag = "their_score")
        }
        Section("Who played?", { MutedSmall("${played.size} of ${pickable.size}") }) {
            Choices(
                pickable.map { it.id to it.name }, { it in played }, { played = if (it in played) played - it else played + it },
                Modifier.padding(top = 10.dp), columns = 2
            )
        }
        Section("Fees", { if (useLast) MutedSmall("Same as last time") }) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppField("Match fee, each", feeText, { feeText = it }, Modifier.weight(1f), "0", KeyboardType.Decimal, testTag = "match_fee")
                if (!groundEnteredByHand) {
                    AppField("Ground, shared", groundText, { groundText = it }, Modifier.weight(1f), "0", KeyboardType.Decimal, testTag = "ground_fee")
                }
            }
            if (groundEnteredByHand) Muted("The ground is already entered as a cost.", Modifier.padding(top = 8.dp))
        }
        if (showMore) {
            Choices(
                listOf(MatchTossWinner.OUR_TEAM to "We won it", MatchTossWinner.OPPONENT to "They won it"),
                { it == toss }, { toss = if (toss == it) "" else it }, label = "Toss"
            )
            PickerField("Best player", bestPlayerId?.let(state::playerName) ?: "Not chosen", { pickBest = true })
            AppField("Note", note, { note = it }, placeholder = "Optional")
        }
        Column {
            if (!showMore) LinkButton("Add toss, best player or a note", { showMore = true })
            LinkButton("Change opponent, date or ground", onEditFixture)
        }
    }
    if (pickBest) {
        val options = pickable.filter { it.id in played }.ifEmpty { pickable }
        PickSheet(
            "Best player", listOf<Pair<Long?, String>>(null to "Not chosen") + options.map { it.id to it.name },
            bestPlayerId, { bestPlayerId = it }, { pickBest = false }
        )
    }
}
