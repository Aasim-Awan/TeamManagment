package com.teamfund.manager.feature.team

import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MoneyFormatter
import com.teamfund.manager.core.util.TeamList
import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.DueSchedule
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseCategory
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.domain.model.PlayerFinancialSummary
import com.teamfund.manager.domain.model.Season
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.SettlementAdjustmentKind
import com.teamfund.manager.domain.model.Team
import com.teamfund.manager.domain.model.TeamFinancialSummary
import com.teamfund.manager.domain.usecase.AllocatePaymentsUseCase

/** Something a player still has to pay, or a part of it. */
data class OpenCharge(
    val label: String,
    val shortLabel: String,
    val date: Long,
    val amountMinorUnits: Long,
    val expenseId: Long? = null,
    val fineId: Long? = null
)

enum class RecordKind { PAYMENT, CONTRIBUTION, CHARGE }

/**
 * One payment or charge as the user sees it. [fundSign] and [owedSign] say how its amount moves the
 * fund and what the player owes, so a change can be shown before it is saved.
 */
data class MoneyRecord(
    val kind: RecordKind,
    val id: Long,
    val playerId: Long,
    val title: String,
    val amountMinorUnits: Long,
    val date: Long,
    val note: String?,
    val fundSign: Int,
    val owedSign: Int
)

/** Everything the screens show about the open team. Totals are always worked out from the records. */
data class TeamState(
    val isLoading: Boolean = true,
    val team: Team? = null,
    val teams: List<Team> = emptyList(),
    val players: List<Player> = emptyList(),
    val summaries: List<PlayerFinancialSummary> = emptyList(),
    val finance: TeamFinancialSummary = TeamFinancialSummary(),
    val expenses: List<Expense> = emptyList(),
    val contributions: List<Contribution> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val fines: List<Fine> = emptyList(),
    val openFines: Map<Long, Long> = emptyMap(),
    val matches: List<Match> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val dueSchedules: List<DueSchedule> = emptyList()
) {
    val currencyCode: String get() = team?.currencyCode ?: "USD"
    val activePlayers: List<Player> get() = players.filter { it.isActive }
    val activeSeason: Season? get() = seasons.find { it.isActive }
    val owing: List<PlayerFinancialSummary>
        get() = summaries.filter { it.amountTeamShouldCollectMinorUnits > 0L }.sortedByDescending { it.amountTeamShouldCollectMinorUnits }
    val hasNoRecords: Boolean
        get() = expenses.isEmpty() && contributions.isEmpty() && settlements.isEmpty() && fines.isEmpty() && matches.isEmpty()

    fun money(minorUnits: Long): String = MoneyFormatter.display(minorUnits, currencyCode)

    /** Player 0 is the team fund; a missing player keeps the entry readable. */
    fun playerName(playerId: Long?): String =
        if (playerId == null || playerId == 0L) "Team fund" else players.find { it.id == playerId }?.name ?: "Former player"

    /** What the team group is told: the same totals and names as the Team tab. */
    fun shareList(date: String): TeamList {
        val active = summaries.filter { it.player.isActive }
        val paid = active.filter { it.amountTeamShouldCollectMinorUnits == 0L }
        return TeamList(
            team?.name.orEmpty(), date, money(finance.teamFundBalanceMinorUnits), money(finance.totalOutstandingDebtMinorUnits),
            owing.map { it.player.name.trim() to money(it.amountTeamShouldCollectMinorUnits) },
            paid.map { it.player.name.trim() }.sortedBy { it.lowercase() }, paid.size, active.size
        )
    }

    fun summary(playerId: Long): PlayerFinancialSummary? = summaries.find { it.player.id == playerId }

    fun openCharges(playerId: Long): List<OpenCharge> {
        val shares = expenses.flatMap { expense ->
            expense.shares.filter { it.playerId == playerId && it.remainingAmountMinorUnits > 0L }.map {
                OpenCharge(
                    label = expense.title,
                    shortLabel = expense.category.takeIf { c -> c != ExpenseCategory.OTHER }?.shortName?.lowercase() ?: expense.title,
                    date = expense.date,
                    amountMinorUnits = it.remainingAmountMinorUnits,
                    expenseId = expense.id
                )
            }
        }
        val charges = fines.filter { it.playerId == playerId && (openFines[it.id] ?: 0L) > 0L }.map {
            OpenCharge(fineLabel(it), fineShortLabel(it), it.date, openFines.getValue(it.id), fineId = it.id)
        }
        return (shares + charges).sortedBy { it.date }
    }

    /**
     * Everything behind the amount a player owes. Money the team gave them is owed back but belongs to
     * no charge, so without its own line the list would add up to less than the total.
     */
    fun owedLines(playerId: Long): List<OpenCharge> {
        val open = openCharges(playerId)
        val rest = (summary(playerId)?.amountTeamShouldCollectMinorUnits ?: 0L) - open.sumOf { it.amountMinorUnits }
        val received = settlements.filter { it.toPlayerId == playerId }.maxByOrNull { it.date }
        if (rest <= 0L || received == null) return open
        return open + OpenCharge("Money from the team", "money from the team", received.date, rest)
    }

    fun openSummary(playerId: Long): String {
        val labels = openCharges(playerId).map { it.shortLabel }.distinct()
        val shown = labels.take(3).joinToString(", ") + if (labels.size > 3) " and ${labels.size - 3} more" else ""
        return shown.replaceFirstChar { it.uppercase() }
    }

    fun fineLabel(fine: Fine): String = when (fine.reason) {
        FineReason.MATCH_FEE -> listOfNotNull("Match fee", matches.find { it.id == fine.matchId }?.opponentName).joinToString(", ")
        FineReason.DUES -> "${fine.note ?: "Monthly dues"}, ${DateTimeUtils.formatMonth(DateTimeUtils.toYearMonth(fine.date))}"
        FineReason.LATE -> "Late"
        FineReason.NO_SHOW -> "No show"
        FineReason.OTHER, FineReason.CHARGE -> fine.note ?: "Charge"
    }

    private fun fineShortLabel(fine: Fine): String = when (fine.reason) {
        FineReason.MATCH_FEE -> "match fee"
        FineReason.DUES -> fine.note ?: "dues"
        FineReason.LATE -> "late"
        FineReason.NO_SHOW -> "no show"
        else -> fineLabel(fine)
    }

    fun record(kind: RecordKind, id: Long): MoneyRecord? = when (kind) {
        RecordKind.PAYMENT -> settlements.find { it.id == id }?.let(::paymentRecord)
        RecordKind.CONTRIBUTION -> contributions.find { it.id == id }?.let(::contributionRecord)
        RecordKind.CHARGE -> fines.find { it.id == id }?.let(::chargeRecord)
    }

    fun paymentRecord(s: Settlement): MoneyRecord {
        val toPlayer = s.fromPlayerId == 0L
        return MoneyRecord(
            kind = RecordKind.PAYMENT,
            id = s.id,
            playerId = if (toPlayer) s.toPlayerId ?: 0L else s.fromPlayerId,
            title = when {
                toPlayer -> "The team paid ${playerName(s.toPlayerId)}"
                s.toPlayerId != null -> "${playerName(s.fromPlayerId)} paid ${playerName(s.toPlayerId)}"
                else -> "${playerName(s.fromPlayerId)} paid"
            },
            amountMinorUnits = s.amountMinorUnits,
            date = s.date,
            note = s.note,
            fundSign = when {
                toPlayer -> -1
                s.toPlayerId == null -> 1
                else -> 0
            },
            owedSign = if (toPlayer) 1 else -1
        )
    }

    fun contributionRecord(c: Contribution) = MoneyRecord(
        RecordKind.CONTRIBUTION, c.id, c.playerId, "${playerName(c.playerId)} paid",
        c.amountMinorUnits, c.date, c.notes, fundSign = 1, owedSign = -1
    )

    fun chargeRecord(f: Fine): MoneyRecord {
        // A charge saved as paid carries its own payment, so both move together.
        val paid = settlements.any { it.id == f.settlementId }
        return MoneyRecord(
            RecordKind.CHARGE, f.id, f.playerId, fineLabel(f), f.amountMinorUnits, f.date,
            // Match fees carry an internal note that means nothing to the reader.
            f.note.takeIf { f.reason != FineReason.MATCH_FEE },
            fundSign = if (paid) 1 else 0, owedSign = if (paid) 0 else 1
        )
    }

    /** Money a player paid or was paid, newest first. */
    fun payments(playerId: Long): List<MoneyRecord> =
        (settlements.filter { it.fromPlayerId == playerId || it.toPlayerId == playerId }.map(::paymentRecord) +
            contributions.filter { it.playerId == playerId }.map(::contributionRecord))
            .sortedByDescending { it.date }

    /**
     * What a player's payment covers: the charges that would be open again without it.
     * Anything left over is money up front.
     */
    fun covers(record: MoneyRecord): List<OpenCharge> {
        if (record.kind == RecordKind.CHARGE || record.fundSign <= 0) return emptyList()
        val openNow = openCharges(record.playerId, without = null).associate { (it.expenseId to it.fineId) to it.amountMinorUnits }
        return openCharges(record.playerId, without = record).mapNotNull { charge ->
            val covered = charge.amountMinorUnits - (openNow[charge.expenseId to charge.fineId] ?: 0L)
            charge.copy(amountMinorUnits = covered).takeIf { covered > 0L }
        }
    }

    /** Open charges worked out again as if [without] had never been entered. */
    private fun openCharges(playerId: Long, without: MoneyRecord?): List<OpenCharge> {
        val keptSettlements = settlements.filterNot { without?.kind == RecordKind.PAYMENT && it.id == without.id }
        val keptContributions = contributions.filterNot { without?.kind == RecordKind.CONTRIBUTION && it.id == without.id }
        // Start each share from the payments that name its expense; the rest is worked out oldest first.
        val fresh = expenses.map { expense ->
            expense.copy(shares = expense.shares.map { share ->
                val linked = keptSettlements.filter {
                    it.expenseId == expense.id && it.fromPlayerId == share.playerId &&
                        it.adjustmentKind == SettlementAdjustmentKind.PLAYER_TO_TEAM
                }.sumOf { it.amountMinorUnits }
                share.copy(paidAmountMinorUnits = if (share.playerId == 0L) share.shareAmountMinorUnits else linked)
            })
        }
        val allocate = AllocatePaymentsUseCase()
        return copy(
            expenses = allocate.execute(fresh, keptContributions, keptSettlements, fines),
            openFines = allocate.openFines(fresh, keptContributions, keptSettlements, fines)
        ).openCharges(playerId)
    }
}

/** The part of a positive balance the team really owes: what the player paid to others and did not get back. */
val PlayerFinancialSummary.teamOwesMinorUnits: Long
    get() = minOf(positionMinorUnits, totalPaidOnBehalfMinorUnits - settlementsReceivedMinorUnits).coerceAtLeast(0L)

/** The rest of a positive balance is money paid up front. */
val PlayerFinancialSummary.aheadMinorUnits: Long
    get() = positionMinorUnits.coerceAtLeast(0L) - teamOwesMinorUnits

val ExpenseCategory.shortName: String
    get() = when (this) {
        ExpenseCategory.GROUND -> "Ground"
        ExpenseCategory.BALL -> "Balls"
        ExpenseCategory.UMPIRE -> "Umpire"
        ExpenseCategory.TRANSPORT -> "Transport"
        ExpenseCategory.FOOD -> "Food"
        ExpenseCategory.WATER -> "Water"
        ExpenseCategory.EQUIPMENT -> "Equipment"
        ExpenseCategory.OTHER -> "Other"
    }

val Player.firstName: String get() = name.trim().substringBefore(' ')

fun count(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"
