package com.teamfund.manager.feature.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.teamfund.manager.core.common.SaveGuard
import com.teamfund.manager.core.datastore.UserPreferencesRepository
import com.teamfund.manager.core.util.AppLog
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.PayAccount
import com.teamfund.manager.data.backup.BackupException
import com.teamfund.manager.data.backup.BackupInfo
import com.teamfund.manager.data.backup.BackupManager
import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.CricketRole
import com.teamfund.manager.domain.model.DuePeriod
import com.teamfund.manager.domain.model.DueSchedule
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseShare
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.domain.model.PlayerRole
import com.teamfund.manager.domain.model.PlayerSafeDeleteOutcome
import com.teamfund.manager.domain.model.Season
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.SettlementAdjustmentKind
import com.teamfund.manager.domain.model.SportType
import com.teamfund.manager.domain.model.Team
import com.teamfund.manager.domain.repository.TeamFundRepository
import com.teamfund.manager.domain.usecase.AllocatePaymentsUseCase
import com.teamfund.manager.domain.usecase.CalculateExpenseSharesUseCase
import com.teamfund.manager.domain.usecase.CalculatePlayerBalancesUseCase
import com.teamfund.manager.domain.usecase.CalculateTeamBalanceUseCase
import com.teamfund.manager.domain.usecase.ImportCsvUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneId

/** Shown at the bottom of any screen; [undo] takes the action back. */
class AppMessage(val text: String, val undo: (suspend () -> Unit)? = null)

/** What messages to players need besides the records. */
data class ShareSettings(val account: PayAccount?, val language: MessageLanguage)

/** The open team and every change to its players and money. One instance is shared by all screens. */
@OptIn(ExperimentalCoroutinesApi::class)
class TeamViewModel(
    private val repository: TeamFundRepository,
    private val preferences: UserPreferencesRepository,
    private val backups: BackupManager
) : ViewModel() {

    private val calculateBalances = CalculatePlayerBalancesUseCase()
    private val calculateTeamBalance = CalculateTeamBalanceUseCase()
    private val calculateShares = CalculateExpenseSharesUseCase()
    private val allocatePayments = AllocatePaymentsUseCase()

    private val saveGuard = SaveGuard()
    val isSaving: StateFlow<Boolean> = saveGuard.isSaving

    private val messageChannel = Channel<AppMessage>(Channel.CONFLATED)
    val messages: Flow<AppMessage> = messageChannel.receiveAsFlow()

    val state: StateFlow<TeamState> =
        combine(preferences.activeTeamIdFlow, repository.getAllTeamsFlow()) { activeId, teams ->
            (teams.find { it.id == activeId } ?: teams.find { it.isActive } ?: teams.firstOrNull()) to teams
        }.flatMapLatest { (team, teams) ->
            if (team == null) flowOf(TeamState(isLoading = false)) else teamFlow(team, teams)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TeamState())

    /** Null until the saved choices are read, so a message is never shown without its account. */
    val shareSettings: StateFlow<ShareSettings?> = state.map { it.team?.id }.distinctUntilChanged().flatMapLatest { teamId ->
        if (teamId == null) flowOf(null)
        else combine(preferences.payAccountFlow(teamId), preferences.messageLanguageFlow, ::ShareSettings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @Suppress("UNCHECKED_CAST")
    private fun teamFlow(team: Team, teams: List<Team>): Flow<TeamState> = combine(
        repository.getAllPlayersFlow(team.id),
        repository.getExpensesFlow(team.id),
        repository.getContributionsFlow(team.id),
        repository.getSettlementsFlow(team.id),
        repository.getFinesForTeamFlow(team.id),
        repository.getMatchesFlow(team.id),
        repository.getSeasonsFlow(team.id),
        repository.getDueSchedulesFlow(team.id)
    ) { flows: Array<Any> ->
        val players = flows[0] as List<Player>
        val expenses = flows[1] as List<Expense>
        val contributions = flows[2] as List<Contribution>
        val settlements = flows[3] as List<Settlement>
        val fines = flows[4] as List<Fine>
        val summaries = calculateBalances.execute(
            players, contributions, expenses, expenses.flatMap { it.shares }, settlements, fines
        )
        TeamState(
            isLoading = false,
            team = team,
            teams = teams,
            players = players,
            summaries = summaries,
            finance = calculateTeamBalance.execute(contributions, expenses, settlements, summaries),
            expenses = expenses,
            contributions = contributions,
            settlements = settlements,
            fines = fines,
            openFines = allocatePayments.openFines(expenses, contributions, settlements, fines),
            matches = flows[5] as List<Match>,
            seasons = flows[6] as List<Season>,
            dueSchedules = flows[7] as List<DueSchedule>
        )
    }

    private fun say(text: String, undo: (suspend () -> Unit)? = null) {
        messageChannel.trySend(AppMessage(text, undo))
    }

    // ---- Money ----

    /**
     * Money a player gave the team. With nothing to pay it is saved as money up front, so it can be
     * exported and imported again as a contribution.
     */
    fun playerPaid(
        playerId: Long,
        amountMinorUnits: Long,
        expenseId: Long? = null,
        date: Long = System.currentTimeMillis(),
        note: String? = null,
        onSaved: () -> Unit = {}
    ) {
        saveGuard.launch(viewModelScope) {
            val current = state.value
            val team = current.team ?: return@launch
            val summary = current.summary(playerId) ?: return@launch
            if (amountMinorUnits <= 0L) return@launch
            val undo: suspend () -> Unit
            if (summary.amountTeamShouldCollectMinorUnits > 0L || expenseId != null) {
                val id = repository.recordPlayerPayment(
                    Settlement(
                        teamId = team.id, date = date, fromPlayerId = playerId, expenseId = expenseId,
                        amountMinorUnits = amountMinorUnits, note = note
                    ),
                    shareId = null, expenseId = expenseId
                )
                undo = { repository.deleteSettlement(id) }
                // Hold the guard until the totals show this payment, so a second tap cannot pay twice.
                state.first { s -> s.team?.id != team.id || s.settlements.any { it.id == id } }
            } else {
                val id = repository.addContribution(
                    Contribution(teamId = team.id, playerId = playerId, amountMinorUnits = amountMinorUnits, date = date, notes = note)
                )
                undo = { repository.deleteContribution(id) }
                state.first { s -> s.team?.id != team.id || s.contributions.any { it.id == id } }
            }
            AppLog.i("Payment saved")
            say("${summary.player.firstName} paid ${current.money(amountMinorUnits)}", undo)
            onSaved()
        }
    }

    fun payPlayerBack(
        playerId: Long,
        amountMinorUnits: Long,
        date: Long = System.currentTimeMillis(),
        note: String? = null,
        onSaved: () -> Unit
    ) {
        saveGuard.launch(viewModelScope) {
            val current = state.value
            val team = current.team ?: return@launch
            if (amountMinorUnits <= 0L) return@launch
            val id = repository.addSettlement(
                Settlement(
                    teamId = team.id, date = date, fromPlayerId = 0L, toPlayerId = playerId, amountMinorUnits = amountMinorUnits,
                    adjustmentKind = SettlementAdjustmentKind.TEAM_TO_PLAYER, note = note
                )
            )
            AppLog.i("Money given back saved")
            say("Paid ${current.playerName(playerId)} ${current.money(amountMinorUnits)}") { repository.deleteSettlement(id) }
            onSaved()
        }
    }

    fun addCharge(playerId: Long, reason: FineReason, amountMinorUnits: Long, note: String?, paidNow: Boolean, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            val current = state.value
            val team = current.team ?: return@launch
            if (amountMinorUnits <= 0L) return@launch
            val id = repository.addFineWithSettlement(
                Fine(teamId = team.id, playerId = playerId, amountMinorUnits = amountMinorUnits, reason = reason, note = note),
                recordPayment = paidNow
            )
            AppLog.i("Charge saved")
            say("${current.money(amountMinorUnits)} charge added") { repository.deleteFine(id) }
            onSaved()
        }
    }

    fun updateRecord(record: MoneyRecord, amountMinorUnits: Long, note: String?, date: Long, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            if (amountMinorUnits <= 0L) return@launch
            when (record.kind) {
                RecordKind.PAYMENT -> repository.updateSettlement(record.id, amountMinorUnits, note, date)
                RecordKind.CONTRIBUTION -> repository.updateContribution(record.id, amountMinorUnits, note, date)
                RecordKind.CHARGE -> repository.updateFine(record.id, amountMinorUnits, note, date)
            }
            AppLog.i("Entry changed: ${record.kind}")
            onSaved()
        }
    }

    fun removeRecord(record: MoneyRecord, onRemoved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            when (record.kind) {
                RecordKind.PAYMENT -> repository.deleteSettlement(record.id)
                RecordKind.CONTRIBUTION -> repository.deleteContribution(record.id)
                RecordKind.CHARGE -> repository.deleteFine(record.id)
            }
            AppLog.i("Entry removed: ${record.kind}")
            say(if (record.kind == RecordKind.CHARGE) "Charge removed" else "Payment removed")
            onRemoved()
        }
    }

    fun chargeDues(schedule: DueSchedule) {
        saveGuard.launch(viewModelScope) {
            val current = state.value
            val fineIds = repository.generateDueContributions(schedule.teamId, schedule.id)
            AppLog.i("Dues charged to ${fineIds.size} players")
            if (fineIds.isNotEmpty()) {
                say("${count(fineIds.size, "player")} charged ${current.money(schedule.amountMinorUnits)}") {
                    repository.undoDueContributions(schedule, fineIds)
                }
            }
        }
    }

    /** Stops asking; charges already made stay. */
    fun stopDues(schedule: DueSchedule) {
        saveGuard.launch(viewModelScope) {
            repository.saveDueSchedule(schedule.copy(isActive = false))
            say("${schedule.name} stopped") { repository.saveDueSchedule(schedule) }
        }
    }

    // ---- Expenses ----

    /** [amountEach] charges every selected player that fixed amount instead of an equal share. */
    fun saveExpense(expense: Expense, playerIds: List<Long>, amountEach: Long?, onSaved: (Long) -> Unit) {
        saveGuard.launch(viewModelScope) {
            val team = state.value.team ?: return@launch
            if (expense.amountMinorUnits <= 0L) return@launch
            val shares = if (amountEach != null) {
                calculateShares.executeManual(expense.id, playerIds.associateWith { amountEach })
            } else {
                calculateShares.execute(expense.id, expense.amountMinorUnits, playerIds)
            }
            // Whatever the players do not cover is the team fund's own share. A fixed amount may add up
            // to more than the expense; the extra reaches the fund as players pay.
            val rest = expense.amountMinorUnits - shares.sumOf { it.shareAmountMinorUnits }
            val fundPaid = expense.paidByPlayerId == null
            val fundShare = ExpenseShare(
                expenseId = expense.id,
                playerId = 0L,
                shareAmountMinorUnits = rest,
                // When a player paid the shop, the team still owes them this part.
                paidAmountMinorUnits = if (fundPaid) rest else 0L,
                isSettled = fundPaid,
                settledAt = if (fundPaid) System.currentTimeMillis() else null
            )
            val id = repository.saveExpenseWithShares(
                expense.copy(teamId = team.id, currencyCode = team.currencyCode),
                if (rest > 0L) shares + fundShare else shares
            )
            AppLog.i("Cost saved, shared by ${playerIds.size}")
            onSaved(id)
        }
    }

    fun deleteExpense(expenseId: Long, onDeleted: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            repository.deleteExpense(expenseId)
            AppLog.i("Cost removed")
            say("Expense removed")
            onDeleted()
        }
    }

    // ---- Players and teams ----

    fun savePlayer(
        playerId: Long?,
        name: String,
        role: PlayerRole,
        cricketRole: CricketRole,
        phoneNumber: String?,
        onSaved: () -> Unit,
        onDuplicate: (Player) -> Unit
    ) {
        saveGuard.launch(viewModelScope) {
            val team = state.value.team ?: return@launch
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            val existing = playerId?.let { repository.getPlayerById(it) }
            if (existing != null) {
                repository.updatePlayer(
                    existing.copy(name = trimmed, role = role, cricketRole = cricketRole, phoneNumber = phoneNumber, updatedAt = System.currentTimeMillis())
                )
            } else {
                repository.findPlayerByName(team.id, trimmed)?.let { duplicate ->
                    onDuplicate(duplicate)
                    return@launch
                }
                repository.addPlayer(Player(teamId = team.id, name = trimmed, role = role, cricketRole = cricketRole, phoneNumber = phoneNumber))
            }
            onSaved()
        }
    }

    fun savePhone(playerId: Long, phoneNumber: String, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            val player = repository.getPlayerById(playerId) ?: return@launch
            repository.updatePlayer(player.copy(phoneNumber = phoneNumber.trim(), updatedAt = System.currentTimeMillis()))
            onSaved()
        }
    }

    /** A player with records is kept as a former player, so nothing they owe or paid is lost. */
    fun playerLeft(player: Player, onDone: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            when (repository.deletePlayerSafely(player.id)) {
                PlayerSafeDeleteOutcome.HARD_DELETED -> say("${player.firstName} removed")
                PlayerSafeDeleteOutcome.DEACTIVATED_HAS_HISTORY ->
                    say("${player.firstName} moved to former players") { repository.reactivatePlayer(player.id) }
            }
            onDone()
        }
    }

    fun playerReturned(playerId: Long, onDone: () -> Unit = {}) {
        saveGuard.launch(viewModelScope) {
            repository.reactivatePlayer(playerId)
            onDone()
        }
    }

    fun createTeam(name: String, sport: SportType, currencyCode: String, playerNames: List<String>, onCreated: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            if (name.isBlank()) return@launch
            val id = repository.createTeamWithPlayers(Team(name = name.trim(), sport = sport, currencyCode = currencyCode), playerNames)
            openTeam(id)
            AppLog.i("Team created with ${playerNames.size} players")
            // Leave the form only once the new team is on screen behind it.
            state.first { it.team?.id == id }
            onCreated()
        }
    }

    fun switchTeam(teamId: Long) {
        viewModelScope.launch { openTeam(teamId) }
    }

    private suspend fun openTeam(teamId: Long) {
        preferences.setActiveTeamId(teamId)
        repository.setActiveTeam(teamId)
    }

    fun undo(message: AppMessage) {
        AppLog.i("Undo")
        viewModelScope.launch { message.undo?.invoke() }
    }

    // ---- Settings ----

    val themeMode: Flow<String> = preferences.themeModeFlow

    fun setThemeMode(mode: String) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setMessageLanguage(language: MessageLanguage) {
        viewModelScope.launch { preferences.setMessageLanguage(language) }
    }

    fun setPayAccount(account: PayAccount?, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            preferences.setPayAccount(state.value.team?.id ?: return@launch, account)
            onSaved()
        }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { state.value.team?.let { repository.updateTeam(it.copy(currencyCode = code)) } }
    }

    fun startSeason(name: String, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            val team = state.value.team ?: return@launch
            if (name.isBlank()) return@launch
            val id = repository.saveSeason(
                Season(teamId = team.id, name = name.trim(), startDate = System.currentTimeMillis(), isActive = false)
            )
            repository.setActiveSeason(team.id, id)
            onSaved()
        }
    }

    fun switchSeason(season: Season) {
        viewModelScope.launch { repository.setActiveSeason(season.teamId, season.id) }
    }

    /** First due on the 1st of next month, so the Team tab does not ask right after saving. */
    fun addMonthlyDues(name: String, amountMinorUnits: Long, onSaved: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            val team = state.value.team ?: return@launch
            if (name.isBlank() || amountMinorUnits <= 0L) return@launch
            val firstOfMonth = LocalDate.now().withDayOfMonth(1).plusMonths(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            repository.saveDueSchedule(
                DueSchedule(
                    teamId = team.id, name = name.trim(), amountMinorUnits = amountMinorUnits,
                    period = DuePeriod.MONTHLY, nextDueDate = firstOfMonth
                )
            )
            onSaved()
        }
    }

    /** [csv] is null when the chosen file could not be read. */
    fun importCsv(csv: String?, expenses: Boolean) {
        saveGuard.launch(viewModelScope) {
            val team = state.value.team ?: return@launch
            if (csv == null) {
                say("That file could not be read")
                return@launch
            }
            AppLog.i("CSV import: ${if (expenses) "costs" else "payments"}")
            val importer = ImportCsvUseCase(repository)
            say(
                if (expenses) importer.importExpenses(team.id, team.currencyCode, csv).message("expenses (splits are not in the file)")
                else importer.importContributions(team.id, csv).message("payments")
            )
        }
    }

    // ---- Backup ----

    val lastBackup: Flow<Long?> = preferences.lastBackupFlow

    /** A checked file waiting for the user to confirm; restoring replaces everything. */
    private val _openedBackup = MutableStateFlow<BackupInfo?>(null)
    val openedBackup: StateFlow<BackupInfo?> = _openedBackup.asStateFlow()

    /** [output] opens the place the user chose. */
    fun backUp(output: () -> OutputStream?) {
        saveGuard.launch(viewModelScope) {
            try {
                val now = System.currentTimeMillis()
                backups.writeTo(now, output)
                preferences.setLastBackup(now)
                AppLog.i("Backup saved")
                say("Backup saved")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w("Backup not saved", e)
                say("The backup was not saved. Try another place.")
            }
        }
    }

    fun openBackup(input: () -> InputStream?) {
        saveGuard.launch(viewModelScope) {
            try {
                _openedBackup.value = backups.open(input)
                AppLog.i("Backup file opened")
            } catch (e: BackupException) {
                AppLog.w("Backup file refused", e.cause)
                say(e.message)
            }
        }
    }

    /** The records from before the last restore, or null when there are none. */
    fun openBeforeRestore() = openBackup { backups.beforeRestore.inputStream() }

    fun hasBeforeRestore(): Boolean = backups.beforeRestore.exists()

    fun closeBackup() {
        _openedBackup.value = null
        backups.close()
    }

    fun restoreBackup(onDone: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            _openedBackup.value = null
            try {
                backups.restoreOpened()
                val undo: suspend () -> Unit = {
                    try {
                        backups.open { backups.beforeRestore.inputStream() }
                        backups.restoreOpened()
                        AppLog.i("Restore undone")
                    } catch (e: BackupException) {
                        AppLog.w("Restore not undone", e.cause)
                        say(e.message)
                    }
                }
                AppLog.i("Backup restored")
                say("Backup restored", undo.takeIf { hasBeforeRestore() })
                onDone()
            } catch (e: BackupException) {
                AppLog.w("Backup not restored", e.cause)
                say(e.message)
            }
        }
    }

    fun deleteEverything(onDone: () -> Unit) {
        saveGuard.launch(viewModelScope) {
            repository.clearAllData()
            preferences.clearActiveTeamId()
            preferences.clearPayAccounts()
            preferences.clearLastBackup()
            backups.beforeRestore.delete()
            AppLog.i("Everything deleted")
            onDone()
        }
    }

    class Factory(
        private val repository: TeamFundRepository,
        private val preferences: UserPreferencesRepository,
        private val backups: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TeamViewModel(repository, preferences, backups) as T
    }
}
