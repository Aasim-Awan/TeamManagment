package com.teamfund.manager.feature.team

import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseCategory
import com.teamfund.manager.domain.model.ExpenseShare
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.domain.model.PlayerFinancialSummary
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.usecase.AllocatePaymentsUseCase
import com.teamfund.manager.feature.expenses.fixedAmountEach
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeamStateTest {
    private val sam = Player(id = 1, teamId = 1, name = "Sam Patel")
    private val lee = Player(id = 2, teamId = 1, name = "Lee Wong")

    private fun state(settlements: List<Settlement>, contributions: List<Contribution> = emptyList()): TeamState {
        val ground = Expense(
            id = 10, teamId = 1, title = "Ground", category = ExpenseCategory.GROUND, amountMinorUnits = 2000, date = 1_000,
            shares = listOf(
                ExpenseShare(id = 1, expenseId = 10, playerId = 1, shareAmountMinorUnits = 1000),
                ExpenseShare(id = 2, expenseId = 10, playerId = 2, shareAmountMinorUnits = 1000)
            )
        )
        val fine = Fine(id = 5, teamId = 1, playerId = 1, amountMinorUnits = 500, reason = FineReason.LATE, date = 2_000)
        val allocate = AllocatePaymentsUseCase()
        return TeamState(
            players = listOf(sam, lee),
            expenses = allocate.execute(listOf(ground), contributions, settlements, listOf(fine)),
            contributions = contributions, settlements = settlements, fines = listOf(fine),
            openFines = allocate.openFines(listOf(ground), contributions, settlements, listOf(fine))
        )
    }

    @Test
    fun payment_clearsOldestFirst_andLeavesTheRestOpen() {
        val state = state(listOf(Settlement(id = 7, teamId = 1, date = 3_000, fromPlayerId = 1, amountMinorUnits = 1200)))
        assertEquals(listOf("Late" to 300L), state.openCharges(1).map { it.label to it.amountMinorUnits })
        assertEquals(1000L, state.openCharges(2).single().amountMinorUnits)
    }

    @Test
    fun covers_listsOnlyThePayersOwnCharges() {
        val state = state(listOf(Settlement(id = 7, teamId = 1, date = 3_000, fromPlayerId = 1, amountMinorUnits = 1200)))
        val covered = state.covers(state.record(RecordKind.PAYMENT, 7)!!)
        assertEquals(listOf("Ground" to 1000L, "Late" to 200L), covered.map { it.label to it.amountMinorUnits })
    }

    @Test
    fun covers_leavesMoneyUpFrontOut() {
        val state = state(emptyList(), listOf(Contribution(id = 3, teamId = 1, playerId = 1, amountMinorUnits = 5000, date = 500)))
        assertEquals(1500L, state.covers(state.record(RecordKind.CONTRIBUTION, 3)!!).sumOf { it.amountMinorUnits })
    }

    @Test
    fun positiveBalance_splitsIntoOwedByTeamAndPaidAhead() {
        // Paid a shop 2400 for the team and 500 up front, with nothing to pay.
        val summary = PlayerFinancialSummary(player = sam, netBalanceMinorUnits = 2900, totalPaidOnBehalfMinorUnits = 2400)
        assertEquals(2400L, summary.teamOwesMinorUnits)
        assertEquals(500L, summary.aheadMinorUnits)
    }

    @Test
    fun fixedAmount_isToldApartFromAnEqualSplitWithARemainder() {
        fun expense(total: Long, vararg shares: Long) = Expense(
            teamId = 1, title = "x", category = ExpenseCategory.OTHER, amountMinorUnits = total,
            shares = shares.mapIndexed { i, amount -> ExpenseShare(playerId = i + 1L, shareAmountMinorUnits = amount) }
        )
        assertNull(fixedAmountEach(expense(1000, 334, 333, 333)))
        assertNull(fixedAmountEach(expense(1001, 335, 333, 333)))
        assertEquals(500L, fixedAmountEach(expense(1000, 500, 500, 500)))
        assertEquals(200L, fixedAmountEach(expense(1000, 200, 200, 200)))
    }

    @Test
    fun pastedNames_skipBlanksAndRepeats() {
        assertEquals(listOf("Sam", "Lee", "Ana"), addNames(listOf("Sam"), " Lee\n\nsam, Ana ,lee"))
    }
}
