package com.teamfund.manager.feature.matches

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.DateField
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RemoveSheet
import com.teamfund.manager.core.designsystem.TimeField
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.domain.model.MatchSportDefaults
import com.teamfund.manager.domain.model.SportType
import com.teamfund.manager.feature.team.TeamViewModel
import java.time.LocalDate
import java.time.ZoneId

/** Before the game: who, when and where. Result and fees come later, in [FinishMatchScreen]. */
@Composable
fun MatchFormScreen(
    matchId: Long?,
    teamViewModel: TeamViewModel,
    viewModel: MatchesViewModel,
    onBack: () -> Unit,
    onFinish: (Long) -> Unit,
    onRemoved: () -> Unit
) {
    val state by teamViewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val context = LocalContext.current
    if (state.isLoading) return LoadingScreen()
    val existing = matchId?.let { id -> state.matches.find { it.id == id } ?: return LoadingScreen() }
    val sport = state.team?.sport ?: SportType.OTHER
    val lastFormat = state.matches.maxByOrNull { it.createdAt }?.overs?.takeIf { it.isNotBlank() }

    var opponent by rememberSaveable { mutableStateOf(existing?.opponentName.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: tomorrowAtTen()) }
    var ground by rememberSaveable { mutableStateOf(existing?.venue.orEmpty()) }
    var format by rememberSaveable { mutableStateOf(if (existing != null) existing.overs.orEmpty() else lastFormat ?: MatchSportDefaults.defaultFormat(sport)) }
    var note by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var showMore by rememberSaveable { mutableStateOf(!existing?.notes.isNullOrBlank()) }
    var removing by rememberSaveable { mutableStateOf(false) }

    fun save(then: (Match) -> Unit) {
        val draft = (existing ?: Match(teamId = 0L, opponentName = "")).copy(
            opponentName = opponent.trim(), date = date, venue = ground.trim().ifEmpty { null },
            overs = format.trim().ifEmpty { null }, notes = note.trim().ifEmpty { null }
        )
        viewModel.updateFixture(draft) { then(draft) }
    }

    AppScreen(
        if (existing == null) "New match" else existing.opponentName,
        onBack = onBack,
        footer = {
            val ready = opponent.isNotBlank() && !isSaving
            if (existing?.result == MatchResult.UPCOMING) {
                val isOver = date < System.currentTimeMillis()
                AppButton("Finish match", { save { onFinish(existing.id) } }, kind = if (isOver) ButtonKind.ACTION else ButtonKind.LINE, enabled = ready)
                AppButton("Save", { save { onBack() } }, Modifier.fillMaxWidth().testTag("save_match"), if (isOver) ButtonKind.LINE else ButtonKind.ACTION, ready)
            } else {
                AppButton("Save match", { save { onBack() } }, Modifier.fillMaxWidth().testTag("save_match"), enabled = ready)
                if (existing == null) {
                    AppButton("Save and share", { save { onBack(); shareText(context, fixtureText(state.team?.name.orEmpty(), it)) } }, kind = ButtonKind.LINE, enabled = ready)
                }
            }
        }
    ) {
        AppField("Against", opponent, { opponent = it }, placeholder = "Lakeside XI", testTag = "match_opponent")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateField("Date", date, { date = it }, Modifier.weight(1f), "match_date")
            TimeField("Start", date, { date = it }, Modifier.weight(1f))
        }
        AppField("Ground", ground, { ground = it }, placeholder = "Central Park Ground", testTag = "match_ground")
        if (showMore) {
            AppField("Format", format, { format = it }, placeholder = MatchSportDefaults.formatPlaceholder(sport))
            AppField("Note", note, { note = it }, placeholder = "Optional")
        } else {
            Column {
                if (format.isNotBlank()) Muted("Format is $format" + if (existing == null && format == lastFormat) ", same as last time." else ".")
                LinkButton("Change format or add a note", { showMore = true })
            }
        }
        if (existing != null) {
            Column {
                if (existing.result == MatchResult.UPCOMING) {
                    LinkButton("Share this fixture", { save { shareText(context, fixtureText(state.team?.name.orEmpty(), it)) } })
                }
                LinkButton("Delete this match", { removing = true })
            }
        }
    }
    if (removing && existing != null) {
        RemoveMatchSheet(existing, onDismiss = { removing = false }) { removing = false; viewModel.deleteMatch(existing.id, onRemoved) }
    }
}

@Composable
internal fun RemoveMatchSheet(match: Match, onDismiss: () -> Unit, onRemove: () -> Unit) {
    RemoveSheet(
        "Delete the ${match.opponentName} match?",
        "Its score, line-up, player stats, match fees and ground fee go with it. Costs and payments you entered yourself stay. This cannot be undone.",
        "Delete match", onRemove, onDismiss
    )
}

private fun tomorrowAtTen(): Long =
    LocalDate.now().plusDays(1).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun fixtureText(teamName: String, match: Match): String = listOfNotNull(
    "$teamName v ${match.opponentName}",
    "${DateTimeUtils.formatWeekday(match.date)}, ${DateTimeUtils.formatTime(match.date)}",
    match.venue, match.overs, match.notes
).joinToString("\n")

internal fun shareText(context: Context, text: String) {
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }, "Share"))
}
