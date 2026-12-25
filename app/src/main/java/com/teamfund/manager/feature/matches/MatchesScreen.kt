package com.teamfund.manager.feature.matches

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.designsystem.StatusText
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.feature.team.Prompt
import com.teamfund.manager.feature.team.TeamViewModel

@Composable
fun MatchesScreen(
    viewModel: TeamViewModel,
    onSeasons: () -> Unit,
    onNewMatch: () -> Unit,
    onUpcoming: (Long) -> Unit,
    onFinish: (Long) -> Unit,
    onResult: (Long) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return LoadingScreen()
    val season = state.activeSeason
    // Matches from before the first season stay visible instead of dropping out of the list.
    val matches = state.matches.filter { season == null || it.seasonId == null || it.seasonId == season.id }
    val (open, played) = matches.partition { it.result == MatchResult.UPCOMING }
    val (waiting, comingUp) = open.partition { it.date < System.currentTimeMillis() }

    AppScreen("Matches", actions = { LinkButton(season?.name ?: "Seasons", onSeasons) }) {
        waiting.maxByOrNull { it.date }?.let { match ->
            Prompt("How did ${match.opponentName} go?", "Played ${DateTimeUtils.formatWeekday(match.date)}", "Finish it") { onFinish(match.id) }
        }
        if (waiting.size > 1) {
            Section("Also waiting for a result") {
                waiting.sortedByDescending { it.date }.drop(1).forEach { match ->
                    RuledRow(match.opponentName, DateTimeUtils.formatWeekday(match.date), { onFinish(match.id) }) { StatusText("Finish it", MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
        if (comingUp.isNotEmpty()) {
            Section("Coming up") {
                comingUp.sortedBy { it.date }.forEach { match ->
                    val place = match.venue?.takeIf { it.isNotBlank() }?.let { ". $it" }.orEmpty()
                    RuledRow(
                        match.opponentName, "${DateTimeUtils.formatWeekday(match.date)}, ${DateTimeUtils.formatTime(match.date)}$place",
                        { onUpcoming(match.id) }, 72.dp
                    ) { StatusText(DateTimeUtils.formatDaysAway(match.date), MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
        if (played.isNotEmpty()) {
            Section("Played", { MutedSmall("${played.count { it.result == MatchResult.WON }} won of ${played.size}") }) {
                played.sortedByDescending { it.date }.forEach { match ->
                    RuledRow(
                        match.opponentName, listOfNotNull(DateTimeUtils.formatDate(match.date), scoreLine(match)).joinToString(". "),
                        { onResult(match.id) }
                    ) {
                        StatusText(
                            match.result.displayName,
                            if (match.result == MatchResult.WON) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (matches.isEmpty()) {
            Muted(if (season == null) "No matches yet." else "No matches in ${season.name} yet.")
            AppButton("New match", onNewMatch)
        }
    }
}

/** "142/6 to 138/9", or null when a score is missing. */
internal fun scoreLine(match: Match): String? {
    val ours = match.teamScore?.takeIf { it.isNotBlank() } ?: return null
    val theirs = match.opponentScore?.takeIf { it.isNotBlank() } ?: return null
    return "$ours to $theirs"
}
