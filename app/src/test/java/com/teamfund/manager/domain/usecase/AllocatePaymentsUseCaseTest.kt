package com.teamfund.manager.domain.usecase

import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseShare
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.SettlementAdjustmentKind
import org.junit.Assert.assertEquals
import org.junit.Test

class AllocatePaymentsUseCaseTest {

    private val useCase = AllocatePaymentsUseCase()

    private fun expense(id: Long, date: Long, paidBy: Long? = null, vararg shares: ExpenseShare) = Expense(
        id = id, teamId = 1L, title = "Expense $id", amountMinorUnits = shares.sumOf { it.shareAmountMinorUnits },
        paidByPlayerId = paidBy, date = date, shares = shares.toList()
    )

    private fun share(id: Long, playerId: Long, amount: Long, paid: Long = 0L) =
        ExpenseShare(id = id, playerId = playerId, shareAmountMinorUnits = amount, paidAmountMinorUnits = paid)

    private fun payment(amount: Long, expenseId: Long? = null, id: Long = 1L) =
        Settlement(id = id, teamId = 1L, fromPlayerId = 1L, expenseId = expenseId, amountMinorUnits = amount)

    private fun payout(amount: Long, expenseId: Long? = null) = Settlement(
        id = 2L, teamId = 1L, fromPlayerId = 0L, toPlayerId = 1L, expenseId = expenseId,
        amountMinorUnits = amount, adjustmentKind = SettlementAdjustmentKind.TEAM_TO_PLAYER
    )

    private fun remaining(
        expenses: List<Expense>,
        contributions: List<Contribution> = emptyList(),
        settlements: List<Settlement> = emptyList(),
        fines: List<Fine> = emptyList()
    ): Map<Long, Long> = useCase.execute(expenses, contributions, settlements, fines)
        .flatMap { it.shares }.associate { it.id to it.remainingAmountMinorUnits }

    @Test
    fun generalPayment_coversOldestShareFirst() {
        val expenses = listOf(
            expense(2L, date = 20L, shares = arrayOf(share(12L, 1L, 1000L))),
            expense(1L, date = 10L, shares = arrayOf(share(11L, 1L, 1000L), share(13L, 2L, 1000L)))
        )

        val result = remaining(expenses, settlements = listOf(payment(1500L)))

        // Player 2 paid nothing, so their share stays open.
        assertEquals(mapOf(11L to 0L, 12L to 500L, 13L to 1000L), result)
    }

    @Test
    fun contribution_coversShare() {
        val expenses = listOf(expense(1L, date = 10L, shares = arrayOf(share(11L, 1L, 1000L))))
        val contribution = Contribution(teamId = 1L, playerId = 1L, amountMinorUnits = 1000L)

        assertEquals(0L, remaining(expenses, contributions = listOf(contribution))[11L])
    }

    @Test
    fun linkedPayment_isNotCountedTwice() {
        val expenses = listOf(
            expense(1L, date = 10L, shares = arrayOf(share(11L, 1L, 1000L))),
            expense(2L, date = 20L, shares = arrayOf(share(12L, 1L, 1000L, paid = 1000L)))
        )

        val result = remaining(expenses, settlements = listOf(payment(1000L, expenseId = 2L)))

        assertEquals(mapOf(11L to 1000L, 12L to 0L), result)
    }

    @Test
    fun olderCharge_isPaidBeforeShare() {
        val expenses = listOf(expense(1L, date = 20L, shares = arrayOf(share(11L, 1L, 1000L))))
        val fine = Fine(id = 1L, teamId = 1L, playerId = 1L, amountMinorUnits = 400L, date = 10L)

        assertEquals(400L, remaining(expenses, settlements = listOf(payment(1000L)), fines = listOf(fine))[11L])
    }

    @Test
    fun chargePaidOnTheSpot_doesNotCoverShare() {
        val expenses = listOf(expense(1L, date = 10L, shares = arrayOf(share(11L, 1L, 1000L))))
        val fine = Fine(id = 1L, teamId = 1L, playerId = 1L, amountMinorUnits = 400L, date = 20L, settlementId = 1L)

        assertEquals(1000L, remaining(expenses, settlements = listOf(payment(400L)), fines = listOf(fine))[11L])
    }

    @Test
    fun payersOwnShare_isCoveredByWhatTheyPaid() {
        val expenses = listOf(
            expense(1L, date = 10L, paidBy = 1L, shares = arrayOf(share(11L, 1L, 500L), share(12L, 2L, 500L)))
        )

        assertEquals(mapOf(11L to 0L, 12L to 500L), remaining(expenses))
    }

    @Test
    fun fundShare_closesOnlyWhenPayerIsPaidBack() {
        val expenses = listOf(expense(1L, date = 10L, paidBy = 1L, shares = arrayOf(share(11L, 0L, 1000L))))

        assertEquals(1000L, remaining(expenses)[11L])
        assertEquals(400L, remaining(expenses, settlements = listOf(payout(600L, expenseId = 1L)))[11L])
        assertEquals(0L, remaining(expenses, settlements = listOf(payout(1000L, expenseId = 1L)))[11L])
        // A payout that is not linked to the expense also closes it, so it cannot be paid twice.
        assertEquals(0L, remaining(expenses, settlements = listOf(payout(1000L)))[11L])
    }

    @Test
    fun fundShare_ignoresOldFundToFundPayment() {
        val expenses = listOf(
            expense(1L, date = 10L, paidBy = 1L, shares = arrayOf(share(11L, 0L, 1000L, paid = 1000L)))
        )
        val fundToFund = Settlement(id = 3L, teamId = 1L, fromPlayerId = 0L, expenseId = 1L, amountMinorUnits = 1000L)

        assertEquals(1000L, remaining(expenses, settlements = listOf(fundToFund))[11L])
    }

    @Test
    fun fundShareOfFundExpense_staysSettled() {
        val expenses = listOf(expense(1L, date = 10L, shares = arrayOf(share(11L, 0L, 1000L, paid = 1000L))))

        assertEquals(0L, remaining(expenses)[11L])
    }
}
