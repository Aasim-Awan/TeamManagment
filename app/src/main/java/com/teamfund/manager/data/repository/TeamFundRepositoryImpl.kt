package com.teamfund.manager.data.repository

import com.teamfund.manager.data.local.database.TeamFundDatabase
import com.teamfund.manager.data.mapper.toDomain
import com.teamfund.manager.data.mapper.toEntity
import com.teamfund.manager.domain.model.*
import com.teamfund.manager.domain.repository.TeamFundRepository
import com.teamfund.manager.domain.usecase.AllocatePaymentsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction

/** Title prefix of the ground-fee expense created from a match; used to find it again on delete. */
internal const val GROUND_FEE_TITLE_PREFIX = "Ground fee — "

class TeamFundRepositoryImpl(
    private val database: TeamFundDatabase
) : TeamFundRepository {

    private val teamDao = database.teamDao()
    private val playerDao = database.playerDao()
    private val matchDao = database.matchDao()
    private val expenseDao = database.expenseDao()
    private val contributionDao = database.contributionDao()
    private val settlementDao = database.settlementDao()
    private val matchPlayerDao = database.matchPlayerDao()
    private val seasonDao = database.seasonDao()
    private val matchPlayerStatsDao = database.matchPlayerStatsDao()
    private val fineDao = database.fineDao()
    private val inventoryDao = database.inventoryDao()
    private val dueScheduleDao = database.dueScheduleDao()
    private val allocatePayments = AllocatePaymentsUseCase()

    override fun getActiveTeamFlow(activeTeamId: Long?): Flow<Team?> {
        return if (activeTeamId != null) {
            teamDao.getTeamByIdFlow(activeTeamId).map { it?.toDomain() }
        } else {
            teamDao.getActiveTeamFlow().map { it?.toDomain() }
        }
    }

    override suspend fun getTeamById(teamId: Long): Team? {
        return teamDao.getTeamById(teamId)?.toDomain()
    }

    override fun getAllTeamsFlow(): Flow<List<Team>> {
        return teamDao.getAllTeamsFlow().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun createTeam(team: Team): Long {
        val id = teamDao.insertTeam(team.toEntity())
        //  returns -1 when it updates an existing row.
        return if (team.id != 0L) team.id else id
    }

    override suspend fun createTeamWithPlayers(team: Team, playerNames: List<String>): Long = database.withTransaction {
        val teamId = createTeam(team)
        playerNames.forEach { addPlayer(Player(teamId = teamId, name = it)) }
        teamId
    }

    override suspend fun updateTeam(team: Team) {
        teamDao.updateTeam(team.toEntity())
    }

    override suspend fun setActiveTeam(teamId: Long) {
        teamDao.setActiveTeamFlags(teamId)
    }

    override fun getActivePlayersFlow(teamId: Long): Flow<List<Player>> {
        return playerDao.getActivePlayersForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getAllPlayersFlow(teamId: Long): Flow<List<Player>> {
        return playerDao.getAllPlayersForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getPlayerById(playerId: Long): Player? {
        return playerDao.getPlayerById(playerId)?.toDomain()
    }

    override suspend fun addPlayer(player: Player): Long {
        val id = playerDao.insertPlayer(player.toEntity())
        return if (player.id != 0L) player.id else id
    }

    override suspend fun updatePlayer(player: Player) {
        playerDao.updatePlayer(player.toEntity())
    }

    override suspend fun deactivatePlayer(playerId: Long) {
        playerDao.deactivatePlayer(playerId)
    }

    override suspend fun reactivatePlayer(playerId: Long) {
        playerDao.reactivatePlayer(playerId)
    }

    override suspend fun findPlayerByName(teamId: Long, name: String): Player? {
        return playerDao.findPlayerByName(teamId, name)?.toDomain()
    }

    override suspend fun deletePlayer(playerId: Long) {
        playerDao.deletePlayer(playerId)
    }

    override suspend fun deletePlayerSafely(playerId: Long): PlayerSafeDeleteOutcome = database.withTransaction {
        val hasHistory =
            playerDao.countExpenseSharesForPlayer(playerId) > 0 ||
                playerDao.countContributionsForPlayer(playerId) > 0 ||
                playerDao.countSettlementsForPlayer(playerId) > 0 ||
                playerDao.countFinesForPlayer(playerId) > 0 ||
                playerDao.countExpensesPaidByPlayer(playerId) > 0
        if (hasHistory) {
            playerDao.deactivatePlayer(playerId)
            return@withTransaction PlayerSafeDeleteOutcome.DEACTIVATED_HAS_HISTORY
        }
        playerDao.deleteMatchPlayersForPlayer(playerId)
        playerDao.deleteMatchStatsForPlayer(playerId)
        playerDao.clearPlayerOfTheMatch(playerId)
        playerDao.deletePlayer(playerId)
        PlayerSafeDeleteOutcome.HARD_DELETED
    }

    override fun getMatchesFlow(teamId: Long): Flow<List<Match>> {
        return matchDao.getMatchesForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getMatchesFlow(teamId: Long, seasonId: Long?): Flow<List<Match>> {
        return matchDao.getMatchesForTeamAndSeasonFlow(teamId, seasonId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getMatchById(matchId: Long): Match? {
        return matchDao.getMatchById(matchId)?.toDomain()
    }

    override fun getMatchByIdFlow(matchId: Long): Flow<Match?> {
        return matchDao.getMatchByIdFlow(matchId).map { it?.toDomain() }
    }

    override suspend fun saveMatch(match: Match): Long {
        val id = matchDao.insertMatch(match.toEntity())
        //  returns -1 when it updates an existing row, so keep the known id on edit.
        return if (match.id != 0L) match.id else id
    }

    override suspend fun saveMatchWithRoster(match: Match, players: List<MatchPlayer>): Long =
        database.withTransaction {
            val matchId = saveMatch(match)
            matchPlayerDao.replaceForMatch(matchId, players.map { it.copy(matchId = matchId).toEntity() })
            matchId
        }

    override suspend fun deleteMatch(matchId: Long) {
        database.withTransaction {
            // Remove charges the app created automatically for this match.
            matchDao.deleteFinesForMatch(matchId, FineReason.MATCH_FEE)
            matchDao.deleteAutoExpensesForMatch(matchId, ExpenseCategory.GROUND, GROUND_FEE_TITLE_PREFIX)
            // Keep records entered by hand, but clear their link to the deleted match.
            matchDao.unlinkExpensesFromMatch(matchId)
            matchDao.unlinkFinesFromMatch(matchId)
            matchDao.unlinkSettlementsFromMatch(matchId)
            matchDao.unlinkInventoryMovementsFromMatch(matchId)
            // Roster and player stats are removed by their ON DELETE CASCADE.
            matchDao.deleteMatchById(matchId)
        }
    }

    override fun getExpensesFlow(teamId: Long): Flow<List<Expense>> {
        return combine(
            expenseDao.getExpensesWithSharesForTeamFlow(teamId).map { list -> list.map { it.toDomain() } },
            getContributionsFlow(teamId),
            getSettlementsFlow(teamId),
            getFinesForTeamFlow(teamId),
            allocatePayments::execute
        )
    }

    override fun getExpensesForMatchFlow(matchId: Long): Flow<List<Expense>> {
        return expenseDao.getExpensesForMatchFlow(matchId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getExpenseById(expenseId: Long): Expense? {
        return expenseDao.getExpenseWithSharesById(expenseId)?.toDomain()
    }

    override suspend fun saveExpenseWithShares(expense: Expense, shares: List<ExpenseShare>): Long {
        val expenseEntity = expense.toEntity()
        val sharesEntities = shares.map { it.toEntity() }
        
        return if (expense.id == 0L) {
            expenseDao.insertExpenseWithShares(expenseEntity, sharesEntities)
        } else {
            // Reconcile payments: Preserve existing paid amounts when updating an expense
            val existingExpense = expenseDao.getExpenseWithSharesById(expense.id)
            val existingShares = existingExpense?.shares ?: emptyList()
            
            val reconciledShares = sharesEntities.map { newShare ->
                val matchingOldShare = existingShares.find { it.playerId == newShare.playerId }
                // The Team Fund's own share (player 0) is recalculated, never carried over.
                if (matchingOldShare != null && newShare.playerId != 0L) {
                    // Keep what the player really paid. Raising the expense leaves the rest unpaid;
                    // lowering it turns any extra into credit through the balance calculation.
                    val paidAmount = matchingOldShare.paidAmountMinorUnits
                    val isNowSettled = paidAmount >= newShare.shareAmountMinorUnits
                    newShare.copy(
                        paidAmountMinorUnits = paidAmount,
                        isSettled = isNowSettled,
                        settledAt = if (isNowSettled) (matchingOldShare.settledAt ?: System.currentTimeMillis()) else null
                    )
                } else {
                    newShare
                }
            }
            
            // Keep the original creation time when editing.
            val createdAt = existingExpense?.expense?.createdAt ?: expenseEntity.createdAt
            expenseDao.updateExpenseWithShares(expenseEntity.copy(createdAt = createdAt, updatedAt = System.currentTimeMillis()), reconciledShares)
            expense.id
        }
    }

    override suspend fun deleteExpense(expenseId: Long) {
        expenseDao.deleteExpenseById(expenseId)
    }

    override fun getAllExpenseSharesFlow(teamId: Long): Flow<List<ExpenseShare>> {
        return getExpensesFlow(teamId).map { expenses -> expenses.flatMap { it.shares } }
    }

    override fun getContributionsFlow(teamId: Long): Flow<List<Contribution>> {
        return contributionDao.getContributionsForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getContributionsForPlayerFlow(playerId: Long): Flow<List<Contribution>> {
        return contributionDao.getContributionsForPlayerFlow(playerId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun addContribution(contribution: Contribution): Long {
        return contributionDao.insertContribution(contribution.toEntity())
    }

    override suspend fun deleteContribution(contributionId: Long) {
        contributionDao.deleteContributionById(contributionId)
    }

    override suspend fun updateContribution(contributionId: Long, amountMinorUnits: Long, notes: String?, date: Long) {
        val existing = contributionDao.getContributionById(contributionId) ?: return
        contributionDao.updateContribution(
            existing.copy(amountMinorUnits = amountMinorUnits, notes = notes, date = date, updatedAt = System.currentTimeMillis())
        )
    }

    override fun getSettlementsFlow(teamId: Long): Flow<List<Settlement>> {
        return settlementDao.getSettlementsForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getSettlementsForPlayerFlow(playerId: Long): Flow<List<Settlement>> {
        return settlementDao.getSettlementsForPlayerFlow(playerId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun addSettlement(settlement: Settlement): Long {
        return settlementDao.insertSettlement(settlement.toEntity())
    }

    override suspend fun recordPlayerPayment(settlement: Settlement, shareId: Long?, expenseId: Long?): Long =
        database.withTransaction {
            val settlementId = settlementDao.insertSettlement(settlement.toEntity())
            val now = System.currentTimeMillis()
            when {
                shareId != null -> expenseDao.incrementSharePaymentById(shareId, settlement.amountMinorUnits, now)
                expenseId != null -> expenseDao.incrementSharePayment(expenseId, settlement.fromPlayerId, settlement.amountMinorUnits, now)
            }
            settlementId
        }

    override suspend fun deleteSettlement(settlementId: Long) {
        database.withTransaction {
            val settlement = settlementDao.getSettlementById(settlementId) ?: return@withTransaction
            settlementDao.deleteSettlementById(settlementId)
            // Only player-to-team payments were applied to a share, so only they are taken back.
            if (settlement.adjustmentKind != SettlementAdjustmentKind.PLAYER_TO_TEAM) return@withTransaction
            val expenseId = settlement.expenseId ?: return@withTransaction
            val playerId = when {
                settlement.fromPlayerId != 0L -> settlement.fromPlayerId
                settlement.toPlayerId != null -> settlement.toPlayerId
                else -> return@withTransaction
            }

            // Decrement the paid amount instead of full reset to handle partial settlements correctly
            expenseDao.decrementSharePayment(expenseId, playerId, settlement.amountMinorUnits)
        }
    }

    override suspend fun updateSettlement(settlementId: Long, amountMinorUnits: Long, note: String?, date: Long) {
        database.withTransaction {
            val old = settlementDao.getSettlementById(settlementId) ?: return@withTransaction
            val expenseId = old.expenseId
            val playerId = when {
                old.fromPlayerId != 0L -> old.fromPlayerId
                else -> old.toPlayerId
            }
            // Keep the linked share's paid amount in step with the payment.
            if (expenseId != null && playerId != null && old.adjustmentKind == SettlementAdjustmentKind.PLAYER_TO_TEAM) {
                val delta = amountMinorUnits - old.amountMinorUnits
                if (delta > 0) expenseDao.incrementSharePayment(expenseId, playerId, delta, System.currentTimeMillis())
                if (delta < 0) expenseDao.decrementSharePayment(expenseId, playerId, -delta)
            }
            settlementDao.insertSettlement(old.copy(amountMinorUnits = amountMinorUnits, note = note, date = date))
        }
    }

    override suspend fun markExpenseShareSettled(shareId: Long) {
        expenseDao.markShareSettled(shareId, System.currentTimeMillis())
    }

    override suspend fun markPlayerExpenseShareSettled(expenseId: Long, playerId: Long) {
        expenseDao.markPlayerShareSettledForExpense(
            expenseId = expenseId,
            playerId = playerId,
            settledAt = System.currentTimeMillis()
        )
    }

    override suspend fun recordExpenseSharePayment(expenseId: Long, playerId: Long, amountMinorUnits: Long) {
        expenseDao.incrementSharePayment(
            expenseId = expenseId,
            playerId = playerId,
            amount = amountMinorUnits,
            settledAt = System.currentTimeMillis()
        )
    }

    override suspend fun recordExpenseSharePaymentById(shareId: Long, amountMinorUnits: Long) {
        expenseDao.incrementSharePaymentById(
            shareId = shareId,
            amount = amountMinorUnits,
            settledAt = System.currentTimeMillis()
        )
    }

    override suspend fun clearAllData() {
        withContext(Dispatchers.IO) { database.clearAllTables() }
    }

    override fun getMatchPlayersFlow(matchId: Long): Flow<List<MatchPlayer>> {
        return matchPlayerDao.getPlayersForMatchFlow(matchId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getMatchPlayers(matchId: Long): List<MatchPlayer> {
        return matchPlayerDao.getPlayersForMatch(matchId).map { it.toDomain() }
    }

    override suspend fun replaceMatchPlayers(matchId: Long, players: List<MatchPlayer>) {
        matchPlayerDao.replaceForMatch(matchId, players.map { it.toEntity() })
    }

    override suspend fun chargeMatchFeeToXi(
        teamId: Long,
        matchId: Long,
        matchFeeMinorUnits: Long,
        selectedPlayerIds: List<Long>,
        previousFeeMinorUnits: Long,
        previousPlayerIds: Set<Long>
    ) {
        database.withTransaction {
            val charges = fineDao.getFinesForMatch(matchId).filter { it.reason == FineReason.MATCH_FEE }
            charges.filter { it.settlementId == null && it.amountMinorUnits == previousFeeMinorUnits }.forEach { charge ->
                if (matchFeeMinorUnits <= 0L || charge.playerId !in selectedPlayerIds) {
                    fineDao.deleteFine(charge.id)
                } else if (matchFeeMinorUnits != previousFeeMinorUnits) {
                    fineDao.insertFine(charge.copy(amountMinorUnits = matchFeeMinorUnits))
                }
            }
            if (matchFeeMinorUnits <= 0L) return@withTransaction

            selectedPlayerIds.forEach { playerId ->
                // Never charge the same player twice for one match (e.g. when the match is edited).
                if (charges.any { it.playerId == playerId }) return@forEach
                // The match was charged before without this player: the owner removed that charge.
                if (charges.isNotEmpty() && playerId in previousPlayerIds) return@forEach
                fineDao.insertFine(
                    Fine(
                        teamId = teamId,
                        playerId = playerId,
                        matchId = matchId,
                        amountMinorUnits = matchFeeMinorUnits,
                        reason = FineReason.MATCH_FEE,
                        note = "Match fee (match #$matchId)"
                    ).toEntity()
                )
            }
        }
    }

    override fun getSeasonsFlow(teamId: Long): Flow<List<Season>> {
        return seasonDao.getSeasonsForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getActiveSeasonFlow(teamId: Long): Flow<Season?> {
        return seasonDao.getActiveSeasonFlow(teamId).map { it?.toDomain() }
    }

    override suspend fun saveSeason(season: Season): Long {
        val id = seasonDao.insertSeason(season.toEntity())
        return if (season.id != 0L) season.id else id
    }

    override suspend fun setActiveSeason(teamId: Long, seasonId: Long) {
        database.withTransaction {
            seasonDao.clearActiveForTeam(teamId)
            seasonDao.setActiveSeason(seasonId)
        }
    }

    override fun getMatchPlayerStatsFlow(matchId: Long): Flow<List<MatchPlayerStats>> {
        return matchPlayerStatsDao.getStatsForMatchFlow(matchId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun saveMatchPlayerStats(stats: List<MatchPlayerStats>) {
        if (stats.isNotEmpty()) {
            matchPlayerStatsDao.upsertAll(stats.map { it.toEntity() })
        }
    }

    override fun getFinesForTeamFlow(teamId: Long): Flow<List<Fine>> {
        return fineDao.getFinesForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override fun getFinesForPlayerFlow(playerId: Long): Flow<List<Fine>> {
        return fineDao.getFinesForPlayerFlow(playerId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getFinesForMatch(matchId: Long): List<Fine> {
        return fineDao.getFinesForMatch(matchId).map { it.toDomain() }
    }

    override suspend fun addFineWithSettlement(fine: Fine, recordPayment: Boolean): Long = database.withTransaction {
        var settlementId: Long? = null
        if (recordPayment) {
            val settlement = Settlement(
                teamId = fine.teamId,
                fromPlayerId = fine.playerId,
                toPlayerId = null,
                matchId = fine.matchId,
                amountMinorUnits = fine.amountMinorUnits,
                adjustmentKind = SettlementAdjustmentKind.PLAYER_TO_TEAM,
                note = "Fine: ${fine.reason.displayName}",
                date = fine.date
            )
            settlementId = settlementDao.insertSettlement(settlement.toEntity())
        }
        fineDao.insertFine(fine.copy(settlementId = settlementId).toEntity())
    }

    override suspend fun updateFine(fineId: Long, amountMinorUnits: Long, note: String?, date: Long) {
        database.withTransaction {
            val fine = fineDao.getFineById(fineId) ?: return@withTransaction
            fineDao.insertFine(fine.copy(amountMinorUnits = amountMinorUnits, note = note, date = date))
            // A charge recorded as paid has its own payment; keep both amounts equal.
            fine.settlementId?.let { id ->
                settlementDao.getSettlementById(id)?.let { s ->
                    settlementDao.insertSettlement(s.copy(amountMinorUnits = amountMinorUnits, date = date))
                }
            }
        }
    }

    override suspend fun addFine(fine: Fine): Long {
        return fineDao.insertFine(fine.toEntity())
    }

    override suspend fun deleteFine(fineId: Long) {
        database.withTransaction {
            val fine = fineDao.getFineById(fineId) ?: return@withTransaction
            fineDao.deleteFine(fineId)
            // A fine recorded as paid created a settlement; remove it so balances stay correct.
            fine.settlementId?.let { settlementDao.deleteSettlementById(it) }
        }
    }

    override fun getInventoryItemsFlow(teamId: Long): Flow<List<InventoryItem>> {
        return inventoryDao.getItemsForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun saveInventoryItem(item: InventoryItem): Long {
        val id = inventoryDao.insertItem(item.toEntity())
        return if (item.id != 0L) item.id else id
    }

    override suspend fun adjustInventoryItem(itemId: Long, delta: Int, movement: InventoryMovement) {
        database.withTransaction {
            val current = inventoryDao.getQuantity(itemId) ?: return@withTransaction
            // Stock never goes below 0; record only the change that actually happened.
            val applied = delta.coerceAtLeast(-current)
            if (applied == 0) return@withTransaction
            inventoryDao.adjustQuantity(itemId, applied)
            inventoryDao.insertMovement(movement.copy(delta = applied).toEntity())
        }
    }

    override fun getDueSchedulesFlow(teamId: Long): Flow<List<DueSchedule>> {
        return dueScheduleDao.getSchedulesForTeamFlow(teamId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun saveDueSchedule(schedule: DueSchedule): Long {
        val id = dueScheduleDao.insertSchedule(schedule.toEntity())
        return if (schedule.id != 0L) schedule.id else id
    }

    override suspend fun generateDueContributions(teamId: Long, scheduleId: Long): List<Long> = database.withTransaction {
        val schedule = dueScheduleDao.getScheduleById(scheduleId) ?: return@withTransaction emptyList()
        if (!schedule.isActive) return@withTransaction emptyList()
        // Charge each period once: nothing to generate until the due date is reached.
        if (schedule.nextDueDate > System.currentTimeMillis()) return@withTransaction emptyList()
        val players = playerDao.getActivePlayersForTeam(teamId)
        if (players.isEmpty()) return@withTransaction emptyList()
        val fineIds = players.map { player ->
            fineDao.insertFine(
                Fine(
                    teamId = teamId,
                    playerId = player.id,
                    amountMinorUnits = schedule.amountMinorUnits,
                    reason = FineReason.DUES,
                    date = schedule.nextDueDate,
                    note = schedule.name
                ).toEntity()
            )
        }
        val nextMonth = nextDueDate(schedule.nextDueDate, schedule.period)
        dueScheduleDao.updateSchedule(schedule.copy(nextDueDate = nextMonth))
        fineIds
    }

    override suspend fun undoDueContributions(schedule: DueSchedule, fineIds: List<Long>) {
        database.withTransaction {
            fineIds.forEach { deleteFine(it) }
            dueScheduleDao.updateSchedule(schedule.toEntity())
        }
    }

    /** Next due date one calendar period later (e.g. 31 Jan → 28/29 Feb for monthly). */
    private fun nextDueDate(current: Long, period: DuePeriod): Long {
        val zone = java.time.ZoneId.systemDefault()
        val date = java.time.Instant.ofEpochMilli(current).atZone(zone)
        val next = when (period) {
            DuePeriod.MONTHLY -> date.plusMonths(1)
        }
        return next.toInstant().toEpochMilli()
    }

    /** Moves the automatic ground-fee expense to the new fee, unless its amount or split was changed by hand. */
    private suspend fun updateGroundFeeExpense(
        match: Match,
        previousFeeMinorUnits: Long,
        playerIds: List<Long>,
        previousPlayerIds: Set<Long>
    ) {
        val expense = getExpensesForMatchFlow(match.id).first().firstOrNull {
            it.category == ExpenseCategory.GROUND &&
                it.title.startsWith(GROUND_FEE_TITLE_PREFIX) &&
                it.amountMinorUnits == previousFeeMinorUnits
        } ?: return
        if (match.groundFeeMinorUnits <= 0L) {
            deleteExpense(expense.id)
            return
        }
        val shares = expense.shares
        if (shares.isEmpty() || shares.any { it.playerId == 0L }) return
        // An equal split differs only by the remainder, which is smaller than the number of players.
        val amounts = shares.map { it.shareAmountMinorUnits }
        if (amounts.max() - amounts.min() >= shares.size) return

        // A split between the players who played follows a changed line-up; any other split keeps its players.
        val sharedBy = shares.map { it.playerId }
        val splitBetween = if (playerIds.isNotEmpty() && sharedBy.toSet() == previousPlayerIds) playerIds else sharedBy
        saveExpenseWithShares(
            expense.copy(amountMinorUnits = match.groundFeeMinorUnits),
            equalShares(match.groundFeeMinorUnits, splitBetween)
        )
    }

    /** Equal split; the first player carries the remainder. */
    private fun equalShares(amountMinorUnits: Long, playerIds: List<Long>): List<ExpenseShare> =
        playerIds.mapIndexed { index, playerId ->
            ExpenseShare(
                playerId = playerId,
                shareAmountMinorUnits = amountMinorUnits / playerIds.size + if (index == 0) amountMinorUnits % playerIds.size else 0L
            )
        }

    override suspend fun createGroundFeeExpenseForMatch(
        teamId: Long,
        match: Match,
        currencyCode: String,
        previousFeeMinorUnits: Long,
        playerIds: List<Long>,
        previousPlayerIds: Set<Long>
    ) {
        if (match.id <= 0L) return
        // Only one ground-fee expense per match, so re-saving a match does not charge again.
        if (expenseDao.countExpensesForMatch(match.id, ExpenseCategory.GROUND) > 0) {
            if (match.groundFeeMinorUnits != previousFeeMinorUnits || playerIds.toSet() != previousPlayerIds) {
                updateGroundFeeExpense(match, previousFeeMinorUnits, playerIds, previousPlayerIds)
            }
            return
        }
        if (match.groundFeeMinorUnits <= 0L) return
        val sharedBy = playerIds.ifEmpty { playerDao.getActivePlayersForTeam(teamId).map { it.id } }
        if (sharedBy.isEmpty()) return
        val expenseEntity = Expense(
            teamId = teamId,
            matchId = match.id,
            title = "$GROUND_FEE_TITLE_PREFIX${match.opponentName}",
            category = ExpenseCategory.GROUND,
            amountMinorUnits = match.groundFeeMinorUnits,
            currencyCode = currencyCode,
            date = match.date,
            notes = match.venue
        ).toEntity()
        expenseDao.insertExpenseWithShares(
            expenseEntity,
            equalShares(match.groundFeeMinorUnits, sharedBy).map { it.toEntity() }
        )
    }
}
