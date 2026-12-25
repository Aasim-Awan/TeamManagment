package com.teamfund.manager.feature.matches

import com.teamfund.manager.core.util.AppLog
import com.teamfund.manager.core.common.SaveGuard
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.teamfund.manager.core.datastore.UserPreferencesRepository
import com.teamfund.manager.core.util.CsvExporter
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.data.repository.GROUND_FEE_TITLE_PREFIX
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseCategory
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.MatchPlayer
import com.teamfund.manager.domain.model.MatchPlayerStats
import com.teamfund.manager.domain.model.MatchPlayerStatus
import com.teamfund.manager.domain.model.MatchResult
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.domain.model.Season
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.SportType
import com.teamfund.manager.domain.model.Team
import com.teamfund.manager.domain.repository.TeamFundRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class MatchesUiState(
    val isLoading: Boolean = true,
    val matches: List<Match> = emptyList(),
    val currencyCode: String = "USD",
    val activeTeamId: Long = 0L,
    val sport: SportType = SportType.CRICKET,
    val players: List<Player> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val activeSeason: Season? = null
)

data class MatchDetailUiState(
    val isLoading: Boolean = true,
    val match: Match? = null,
    val expenses: List<Expense> = emptyList(),
    val playerMap: Map<Long, Player> = emptyMap(),
    val playerOfTheMatch: Player? = null,
    val matchPlayers: List<MatchPlayer> = emptyList(),
    val playerStats: List<MatchPlayerStats> = emptyList(),
    val fines: List<Fine> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val currencyCode: String = "USD"
)

data class MatchEditData(
    val match: Match,
    val selectedXi: Set<Long>,
    val hasFeeCharges: Boolean,
    val hasGroundExpense: Boolean,
    /** The ground was entered or changed as a normal cost, so saving the match leaves it alone. */
    val groundEnteredByHand: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MatchesViewModel(
    private val repository: TeamFundRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchesUiState())
    val uiState: StateFlow<MatchesUiState> = _uiState.asStateFlow()

    private val saveGuard = SaveGuard()
    val isSaving: StateFlow<Boolean> = saveGuard.isSaving

    private val _detailState = MutableStateFlow(MatchDetailUiState())
    val detailState: StateFlow<MatchDetailUiState> = _detailState.asStateFlow()
    private var detailJob: Job? = null

    init {
        loadMatches()
    }

    private fun loadMatches() {
        viewModelScope.launch {
            userPreferencesRepository.activeTeamIdFlow
                .flatMapLatest { activeId -> repository.getActiveTeamFlow(activeId) }
                .collectLatest { activeTeam ->
                    if (activeTeam == null) {
                        _uiState.value = MatchesUiState(isLoading = false)
                        return@collectLatest
                    }

                    val teamId = activeTeam.id
                    combine(
                        repository.getActiveSeasonFlow(teamId),
                        repository.getSeasonsFlow(teamId),
                        repository.getActivePlayersFlow(teamId)
                    ) { activeSeason, seasons, players ->
                        Triple(activeSeason, seasons, players)
                    }.flatMapLatest { (activeSeason, seasons, players) ->
                        repository.getMatchesFlow(teamId, activeSeason?.id).map { matchesList ->
                            MatchesUiState(
                                isLoading = false,
                                matches = matchesList,
                                currencyCode = activeTeam.currencyCode,
                                activeTeamId = teamId,
                                sport = activeTeam.sport,
                                players = players,
                                seasons = seasons,
                                activeSeason = activeSeason
                            )
                        }
                    }.collect { newState ->
                        _uiState.value = newState
                    }
                }
        }
    }

    fun loadMatchDetail(matchId: Long) {
        // One collector only: returning to the screen used to stack a new one each time.
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            if (_detailState.value.match?.id != matchId) {
                _detailState.value = MatchDetailUiState(isLoading = true)
            }

            userPreferencesRepository.activeTeamIdFlow
                .flatMapLatest { activeId -> repository.getActiveTeamFlow(activeId) }
                .flatMapLatest { team ->
                    if (team == null) {
                        return@flatMapLatest kotlinx.coroutines.flow.flowOf(
                            MatchDetailUiState(isLoading = false)
                        )
                    }
                    combine(
                        combine(
                            repository.getMatchByIdFlow(matchId),
                            repository.getMatchPlayersFlow(matchId),
                            repository.getMatchPlayerStatsFlow(matchId),
                            ::Triple
                        ),
                        combine(
                            repository.getExpensesForMatchFlow(matchId),
                            repository.getAllPlayersFlow(team.id),
                            repository.getSettlementsFlow(team.id),
                            ::Triple
                        )
                    ) { (match, matchPlayers, stats), (expenses, players, settlements) ->
                        val map = players.associateBy { it.id }
                        MatchDetailUiState(
                            isLoading = false,
                            match = match,
                            expenses = expenses,
                            playerMap = map,
                            playerOfTheMatch = match?.playerOfTheMatchId?.let { map[it] },
                            matchPlayers = matchPlayers,
                            playerStats = stats,
                            fines = emptyList(),
                            settlements = settlements.filter { it.matchId == matchId },
                            currencyCode = team.currencyCode
                        )
                    }
                }
                .collectLatest { state ->
                    if (state.match != null) {
                        val fines = repository.getFinesForMatch(matchId)
                        _detailState.value = state.copy(fines = fines)
                    } else {
                        _detailState.value = state
                    }
                }
        }
    }

    /** Saves who, when and where only; the line-up and fees of an existing match stay as they are. */
    fun updateFixture(draft: Match, onSuccess: () -> Unit) {
        if (draft.id == 0L) {
            saveMatch(draft, emptySet(), chargeMatchFee = false, createGroundExpense = false) { onSuccess() }
        } else {
            saveGuard.launch(viewModelScope) {
                if (draft.opponentName.isBlank()) return@launch
                repository.saveMatch(draft.copy(updatedAt = System.currentTimeMillis()))
                onSuccess()
            }
        }
    }

    /** Saves [draft] (id 0 for a new match) with its line-up and, when asked, its fees. */
    fun saveMatch(
        draft: Match,
        selectedXiPlayerIds: Set<Long>,
        chargeMatchFee: Boolean,
        createGroundExpense: Boolean,
        onSuccess: (Long) -> Unit
    ) {
        saveGuard.launch(viewModelScope) {
            val teamId = _uiState.value.activeTeamId
            if (teamId == 0L || draft.opponentName.isBlank()) return@launch

            val matchId = draft.id.takeIf { it > 0L }
            val existing = matchId?.let { repository.getMatchById(it) }
            val existingRoster = matchId?.let { repository.getMatchPlayers(it) }.orEmpty()
            val matchFeeMinorUnits = draft.matchFeeMinorUnits
            val matchToSave = draft.copy(
                teamId = teamId,
                // Editing keeps the match in its own season; only new matches join the active season.
                seasonId = if (existing != null) existing.seasonId else _uiState.value.activeSeason?.id,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            val rosterIds = _uiState.value.players.map { it.id }.toSet()
            val matchPlayers = rosterIds.map { pid ->
                MatchPlayer(
                    matchId = matchToSave.id,
                    playerId = pid,
                    status = if (selectedXiPlayerIds.contains(pid)) {
                        MatchPlayerStatus.SELECTED
                    } else {
                        MatchPlayerStatus.AVAILABLE
                    }
                )
            }
            // Players who left the team are not on the form; keep their place in this match.
            val formerPlayers = existingRoster.filter { it.playerId !in rosterIds }
            // Saves the match and its roster together; returns the real id on both create and edit.
            val savedId = repository.saveMatchWithRoster(matchToSave, matchPlayers + formerPlayers)

            if (chargeMatchFee) {
                repository.chargeMatchFeeToXi(
                    teamId = teamId,
                    matchId = savedId,
                    matchFeeMinorUnits = matchFeeMinorUnits,
                    selectedPlayerIds = selectedXiPlayerIds.toList(),
                    previousFeeMinorUnits = existing?.matchFeeMinorUnits ?: 0L,
                    previousPlayerIds = existingRoster.selectedIds()
                )
            }

            val savedMatch = matchToSave.copy(id = savedId)
            if (createGroundExpense) {
                repository.createGroundFeeExpenseForMatch(
                    teamId, savedMatch, _uiState.value.currencyCode,
                    previousFeeMinorUnits = existing?.groundFeeMinorUnits ?: 0L,
                    playerIds = selectedXiPlayerIds.toList(),
                    previousPlayerIds = existingRoster.selectedIds()
                )
            }

            AppLog.i("Match saved: ${savedMatch.result}")
            onSuccess(savedId)
        }
    }

    suspend fun fetchMatchForEdit(matchId: Long): MatchEditData? {
        val match = repository.getMatchById(matchId) ?: return null
        val groundCosts = repository.getExpensesForMatchFlow(matchId).first().filter { it.category == ExpenseCategory.GROUND }
        return MatchEditData(
            match = match,
            selectedXi = repository.getMatchPlayers(matchId).selectedIds(),
            hasFeeCharges = repository.getFinesForMatch(matchId).any { it.reason == FineReason.MATCH_FEE },
            hasGroundExpense = groundCosts.isNotEmpty(),
            groundEnteredByHand = groundCosts.isNotEmpty() && groundCosts.none {
                it.title.startsWith(GROUND_FEE_TITLE_PREFIX) && it.amountMinorUnits == match.groundFeeMinorUnits
            }
        )
    }

    /** Who played last time, or everyone: a starting point for the next line-up. */
    suspend fun suggestedLineUp(matchId: Long): Set<Long> {
        val active = _uiState.value.players.map { it.id }.toSet()
        val last = _uiState.value.matches
            .filter { it.id != matchId && it.result != MatchResult.UPCOMING }.maxByOrNull { it.date }
        val played = last?.let { repository.getMatchPlayers(it.id).selectedIds() }.orEmpty()
        return played.intersect(active).ifEmpty { active }
    }

    private fun List<MatchPlayer>.selectedIds(): Set<Long> =
        filter { it.status == MatchPlayerStatus.SELECTED }.map { it.playerId }.toSet()

    fun savePlayerStats(matchId: Long, stats: List<MatchPlayerStats>, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveMatchPlayerStats(stats)
            onSaved()
        }
    }

    fun exportMatchCsv(): String? {
        val detail = _detailState.value
        val match = detail.match ?: return null
        return CsvExporter.exportMatchPack(
            match = match,
            players = detail.playerMap,
            matchPlayers = detail.matchPlayers,
            expenses = detail.expenses,
            settlements = detail.settlements,
            fines = detail.fines,
            stats = detail.playerStats,
            currencyCode = detail.currencyCode
        )
    }

    fun deleteMatch(matchId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteMatch(matchId)
            AppLog.i("Match removed")
            onSuccess()
        }
    }

    class Factory(
        private val repository: TeamFundRepository,
        private val userPreferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MatchesViewModel(repository, userPreferencesRepository) as T
        }
    }
}
