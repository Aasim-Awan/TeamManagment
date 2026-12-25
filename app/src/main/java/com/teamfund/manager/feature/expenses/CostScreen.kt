package com.teamfund.manager.feature.expenses

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.BigAmount
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RemoveSheet
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.designsystem.StatusText
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.feature.team.MarkPaidButton
import com.teamfund.manager.feature.team.TeamViewModel

/** One expense and who has paid their share. */
@Composable
fun CostScreen(expenseId: Long, viewModel: TeamViewModel, onBack: () -> Unit, onEdit: () -> Unit, onPlayer: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val expense = state.expenses.find { it.id == expenseId } ?: return LoadingScreen()
    var removing by rememberSaveable { mutableStateOf(false) }
    val shares = expense.shares.filter { it.playerId != 0L }
    val (open, paid) = shares.partition { it.remainingAmountMinorUnits > 0L }
    val fundShare = expense.shares.filter { it.playerId == 0L }.sumOf { it.shareAmountMinorUnits }

    AppScreen(expense.title, onBack = onBack, actions = { LinkButton("Edit", onEdit) }) {
        val from = expense.paidByPlayerId?.let { "Paid by ${state.playerName(it)}" } ?: "From the team fund"
        BigAmount(state.money(expense.amountMinorUnits), "$from. ${DateTimeUtils.formatDate(expense.date)}")
        expense.notes?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }

        if (open.isNotEmpty()) {
            Section("Still to pay", { StatusText(state.money(open.sumOf { it.remainingAmountMinorUnits }), MaterialTheme.colorScheme.onSurface) }) {
                open.sortedBy { state.playerName(it.playerId).lowercase() }.forEach { share ->
                    val left = share.remainingAmountMinorUnits
                    val name = state.playerName(share.playerId)
                    val partly = if (left < share.shareAmountMinorUnits) "of ${state.money(share.shareAmountMinorUnits)}" else null
                    RuledRow(name, partly, { onPlayer(share.playerId) }, 66.dp) {
                        Amount(state.money(left))
                        MarkPaidButton(name) { viewModel.playerPaid(share.playerId, left, expenseId) }
                    }
                }
            }
        }
        if (paid.isNotEmpty()) {
            Section("Paid", { StatusText(state.money(paid.sumOf { it.shareAmountMinorUnits }), MaterialTheme.colorScheme.onSurface) }) {
                Text(
                    paid.map { state.playerName(it.playerId) }.sortedBy { it.lowercase() }.joinToString(", "),
                    Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        if (shares.isEmpty()) {
            Muted("No player is charged for this.")
        } else if (fundShare > 0L) {
            Muted("The team fund covers ${state.money(fundShare)}.")
        }
        LinkButton("Remove this expense", { removing = true })
    }

    if (removing) {
        RemoveSheet(
            "Remove this ${state.money(expense.amountMinorUnits)} expense?",
            "The charge goes away for everyone. Money players already paid for it stays with them and comes off their next charge.",
            "Remove expense",
            onRemove = { removing = false; viewModel.deleteExpense(expenseId, onBack) },
            onDismiss = { removing = false }
        )
    }
}
