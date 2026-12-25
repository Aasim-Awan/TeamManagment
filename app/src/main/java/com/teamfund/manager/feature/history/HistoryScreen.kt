package com.teamfund.manager.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.IconAction
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.PickSheet
import com.teamfund.manager.core.designsystem.PickerField
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.domain.model.ActivityItem
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.feature.allexpenses.AllExpensesLedger
import com.teamfund.manager.feature.allexpenses.LedgerFilters
import com.teamfund.manager.feature.allexpenses.LedgerTypeFilter
import com.teamfund.manager.feature.team.MoneyRecord
import com.teamfund.manager.feature.team.RecordKind
import com.teamfund.manager.feature.team.TeamState
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count
import com.teamfund.manager.feature.team.shortName
import java.time.YearMonth

/** Every entry, newest first, and where the money went. [onlyPlayerId] opens it for one player. */
@Composable
fun HistoryScreen(
    viewModel: TeamViewModel,
    onExpense: (Long) -> Unit,
    onRecord: (RecordKind, Long) -> Unit,
    onlyPlayerId: Long? = null,
    onBack: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return LoadingScreen()
    var showTotals by rememberSaveable { mutableStateOf(false) }
    var playerId by rememberSaveable { mutableStateOf(onlyPlayerId) }
    var type by rememberSaveable { mutableStateOf(LedgerTypeFilter.ALL) }
    // Kept as text because YearMonth cannot go in a saved-state bundle on every version.
    var monthText by rememberSaveable { mutableStateOf<String?>(null) }
    val month = monthText?.let(YearMonth::parse)
    var filtering by rememberSaveable { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf(false) }

    val items = remember(state) {
        AllExpensesLedger.toActivities(state.players, state.expenses, state.contributions, state.settlements, state.fines)
    }
    AppScreen(
        if (onlyPlayerId == null) "History" else state.playerName(onlyPlayerId),
        onBack = onBack,
        actions = { if (onlyPlayerId == null) IconAction(Icons.Outlined.Share, "Export CSV", { exporting = true }, Modifier.testTag("export_button")) }
    ) {
        if (onlyPlayerId == null) {
            Choices(listOf(false to "Entries", true to "Totals"), { it == showTotals }, { showTotals = it })
        }
        if (showTotals) {
            Totals(state)
        } else {
            val filters = LedgerFilters(type, playerId, month)
            val isFiltered = type != LedgerTypeFilter.ALL || playerId != onlyPlayerId || month != null
            if (isFiltered) {
                val what = listOfNotNull(
                    type.label.takeIf { type != LedgerTypeFilter.ALL }, playerId?.let(state::playerName), month?.let(DateTimeUtils::formatMonth)
                )
                RuledRow(what.joinToString(", "), "Showing only these") {
                    LinkButton("Show all", { type = LedgerTypeFilter.ALL; playerId = onlyPlayerId; monthText = null })
                }
            }
            val months = AllExpensesLedger.group(AllExpensesLedger.filter(items, filters))
            if (months.isEmpty()) Muted(if (isFiltered) "Nothing matches." else "Nothing entered yet. Costs, payments and charges show up here.")
            months.forEach { section ->
                val spent = section.expenseTotalMinorUnits
                Section(DateTimeUtils.formatMonth(section.month), { if (spent > 0L) MutedSmall("${state.money(spent)} spent") }) {
                    section.days.flatMap { it.items }.forEach { item -> Entry(state, item, onExpense, onRecord) }
                }
            }
            if (items.isNotEmpty()) LinkButton("Filter", { filtering = true }, Modifier.testTag("filter_button"))
        }
    }

    if (exporting) ExportSheet(state) { exporting = false }
    if (filtering) {
        var picker by rememberSaveable { mutableStateOf("") }
        AppSheet("Filter", { filtering = false }) {
            Choices(LedgerTypeFilter.entries.map { it to it.label }, { it == type }, { type = it }, columns = 2, label = "Show")
            if (onlyPlayerId == null) PickerField("Player", playerId?.let(state::playerName) ?: "Everyone", { picker = "player" })
            PickerField("Month", month?.let(DateTimeUtils::formatMonth) ?: "All time", { picker = "month" })
            AppButton("Show entries", { filtering = false })
        }
        when (picker) {
            "player" -> PickSheet(
                "Player", listOf<Pair<Long?, String>>(null to "Everyone") + state.players.map { it.id to it.name },
                playerId, { playerId = it }, { picker = "" }
            )
            "month" -> PickSheet(
                "Month",
                listOf<Pair<String?, String>>(null to "All time") +
                    items.map { DateTimeUtils.toYearMonth(it.timestamp) }.distinct().sortedDescending().map { it.toString() to DateTimeUtils.formatMonth(it) },
                monthText, { monthText = it }, { picker = "" }
            )
        }
    }
}

@Composable
private fun Entry(state: TeamState, item: ActivityItem, onExpense: (Long) -> Unit, onRecord: (RecordKind, Long) -> Unit) {
    when (item) {
        is ActivityItem.ExpenseActivity -> ExpenseEntry(state, item.expense) { onExpense(item.id) }
        is ActivityItem.ContributionActivity -> RecordEntry(state, state.contributionRecord(item.contribution), onRecord)
        is ActivityItem.SettlementActivity -> RecordEntry(state, state.paymentRecord(item.settlement), onRecord)
        is ActivityItem.FineActivity -> RecordEntry(state, state.chargeRecord(item.fine), onRecord)
        is ActivityItem.MatchActivity -> Unit
    }
}

@Composable
private fun ExpenseEntry(state: TeamState, expense: Expense, onClick: () -> Unit) {
    val unpaid = expense.shares.count { it.playerId != 0L && it.remainingAmountMinorUnits > 0L }
    val detail = listOfNotNull(
        DateTimeUtils.formatDate(expense.date),
        expense.paidByPlayerId?.let { "${state.playerName(it)} paid" },
        if (unpaid > 0) "${count(unpaid, "player")} still to pay" else null
    )
    RuledRow(expense.title, detail.joinToString(". "), onClick) { Amount("−" + state.money(expense.amountMinorUnits)) }
}

@Composable
private fun RecordEntry(state: TeamState, record: MoneyRecord, onRecord: (RecordKind, Long) -> Unit) {
    val isCharge = record.kind == RecordKind.CHARGE
    val title = if (isCharge) "${state.playerName(record.playerId)}, ${record.title}" else record.title
    val detail = listOfNotNull(
        DateTimeUtils.formatDate(record.date), if (isCharge) "Charge" else record.note?.takeIf { it.isNotBlank() }
    ).joinToString(". ")
    RuledRow(title, detail, { onRecord(record.kind, record.id) }) {
        val amount = state.money(record.amountMinorUnits)
        when {
            // A charge moves no money until it is paid, so it carries no sign.
            isCharge || record.fundSign == 0 -> Amount(amount, MaterialTheme.colorScheme.onSurfaceVariant)
            record.fundSign > 0 -> Amount("+$amount", MaterialTheme.colorScheme.secondary)
            else -> Amount("−$amount")
        }
    }
}

@Composable
private fun Totals(state: TeamState) {
    val fundSpent = state.expenses.filter { it.paidByPlayerId == null }.sumOf { it.amountMinorUnits }
    val paidOut = fundSpent + state.settlements.filter { it.fromPlayerId == 0L }.sumOf { it.amountMinorUnits }
    val fund = state.finance.teamFundBalanceMinorUnits
    Section("All time") {
        // Worked back from the balance, so the three lines always add up.
        RuledRow("Money in", minHeight = 52.dp) { Amount(state.money(fund + paidOut)) }
        RuledRow("Money out", minHeight = 52.dp) { Amount(state.money(paidOut)) }
        RuledRow("In the fund", minHeight = 52.dp) { Amount(state.money(fund)) }
        val toCollect = state.finance.totalOutstandingDebtMinorUnits
        if (toCollect > 0L) RuledRow("Still to collect", minHeight = 52.dp) { Amount(state.money(toCollect)) }
    }
    val total = state.expenses.sumOf { it.amountMinorUnits }
    if (total <= 0L) return
    val byPlayers = total - fundSpent
    val caption = state.money(total) + if (byPlayers > 0L) ", with ${state.money(byPlayers)} paid by players" else ""
    Section("Where it went") {
        Muted(caption, Modifier.padding(vertical = 10.dp))
        state.expenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amountMinorUnits } }
            .entries.sortedByDescending { it.value }.forEach { (category, amount) ->
                Column {
                    RuledRow(category.shortName, minHeight = 52.dp) { Amount(state.money(amount)) }
                    Box(
                        Modifier.fillMaxWidth(amount.toFloat() / total).height(6.dp).background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
    }
}
