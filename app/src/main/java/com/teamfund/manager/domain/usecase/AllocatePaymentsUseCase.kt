package com.teamfund.manager.domain.usecase

import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseShare
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.SettlementAdjustmentKind

/**
 * Works out how much of each expense share is really paid.
 *
 * Only payments linked to an expense are stored on its share. Contributions, general payments and
 * expenses a player paid for the team also reduce what the player owes, so they are applied here to
 * the oldest unpaid charges and shares first. Totals per player do not change.
 */
class AllocatePaymentsUseCase {

    fun execute(
        expenses: List<Expense>,
        contributions: List<Contribution>,
        settlements: List<Settlement>,
        fines: List<Fine>
    ): List<Expense> {
        val covered = allocate(expenses, contributions, settlements, fines).coveredByShareId
        return expenses.map { expense ->
            expense.copy(shares = expense.shares.map { share -> share.withCovered(covered[share.id] ?: 0L) })
        }
    }

    /** What is still open on each fine, fee or due, by fine id. Accepts expenses already run through [execute]. */
    fun openFines(
        expenses: List<Expense>,
        contributions: List<Contribution>,
        settlements: List<Settlement>,
        fines: List<Fine>
    ): Map<Long, Long> = allocate(expenses, contributions, settlements, fines).openByFineId

    private fun allocate(
        expenses: List<Expense>,
        contributions: List<Contribution>,
        settlements: List<Settlement>,
        fines: List<Fine>
    ): Allocation {
        val sharesByPlayer = expenses
            .flatMap { expense -> expense.shares.map { expense to it } }
            .filter { (_, share) -> share.playerId != TEAM_FUND_ID }
            .groupBy { (_, share) -> share.playerId }
        val payerIds = expenses.mapNotNull { it.paidByPlayerId }
        val settlementIds = settlements.map { it.id }.toSet()

        val coveredByShareId = mutableMapOf<Long, Long>()
        val openByFineId = mutableMapOf<Long, Long>()
        (sharesByPlayer.keys + payerIds + fines.map { it.playerId }).toSet().forEach { playerId ->
            val shares = sharesByPlayer[playerId].orEmpty()
            val playerFines = fines.filter { it.playerId == playerId }
            // A charge recorded as paid has its own payment, which must not cover anything else.
            val (paidFines, openFines) = playerFines.partition { it.settlementId in settlementIds }

            val credit = contributions.filter { it.playerId == playerId }.sumOf { it.amountMinorUnits } +
                expenses.filter { it.paidByPlayerId == playerId }.sumOf { it.amountMinorUnits } +
                settlements.filter { it.fromPlayerId == playerId }.sumOf { it.amountMinorUnits } -
                settlements.filter { it.toPlayerId == playerId }.sumOf { it.amountMinorUnits }
            val alreadyApplied = paidFines.sumOf { it.amountMinorUnits } +
                shares.sumOf { (_, share) -> minOf(share.paidAmountMinorUnits, share.shareAmountMinorUnits) }

            val debts = openFines.map { Debt(it.date, it.amountMinorUnits, fineId = it.id) } +
                shares.map { (expense, share) -> Debt(expense.date, share.remainingAmountMinorUnits, shareId = share.id) }
            var available = (credit - alreadyApplied).coerceAtLeast(0L)
            debts.sortedBy { it.date }.forEach { debt ->
                val used = minOf(available, debt.amountMinorUnits)
                available -= used
                if (debt.shareId != null) coveredByShareId[debt.shareId] = used
                if (debt.fineId != null) openByFineId[debt.fineId] = debt.amountMinorUnits - used
            }

            // What the team still owes this player limits what is open on the fund's shares.
            var owedToPlayer = credit - playerFines.sumOf { it.amountMinorUnits } -
                shares.sumOf { (_, share) -> share.shareAmountMinorUnits }
            expenses.filter { it.paidByPlayerId == playerId }.sortedByDescending { it.date }.forEach { expense ->
                val paidBack = settlements.filter {
                    it.expenseId == expense.id && it.toPlayerId == playerId &&
                        it.adjustmentKind == SettlementAdjustmentKind.TEAM_TO_PLAYER
                }.sumOf { it.amountMinorUnits }
                expense.shares.filter { it.playerId == TEAM_FUND_ID }.forEach { share ->
                    val open = (share.shareAmountMinorUnits - paidBack)
                        .coerceAtMost(owedToPlayer)
                        .coerceAtLeast(0L)
                    owedToPlayer -= open
                    coveredByShareId[share.id] =
                        share.shareAmountMinorUnits - open - share.paidAmountMinorUnits
                }
            }
        }

        return Allocation(coveredByShareId, openByFineId)
    }

    private fun ExpenseShare.withCovered(amountMinorUnits: Long): ExpenseShare {
        if (amountMinorUnits == 0L) return this
        val paid = paidAmountMinorUnits + amountMinorUnits
        return copy(paidAmountMinorUnits = paid, isSettled = paid >= shareAmountMinorUnits)
    }

    private data class Debt(val date: Long, val amountMinorUnits: Long, val shareId: Long? = null, val fineId: Long? = null)

    private class Allocation(val coveredByShareId: Map<Long, Long>, val openByFineId: Map<Long, Long>)

    private companion object {
        const val TEAM_FUND_ID = 0L
    }
}
