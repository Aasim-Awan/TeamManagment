package com.teamfund.manager.feature.expenses

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.BigMoneyField
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.DateDialog
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.PickSheet
import com.teamfund.manager.core.designsystem.PickerField
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MoneyFormatter
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseCategory
import com.teamfund.manager.feature.team.TeamState
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.feature.team.count
import com.teamfund.manager.feature.team.shortName

private enum class SharedBy { EVERYONE, SOME, NOBODY }

/** New expense, or [expenseId] to change one. */
@Composable
fun SpentScreen(expenseId: Long?, matchId: Long?, viewModel: TeamViewModel, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return LoadingScreen()
    val existing = expenseId?.let { id -> state.expenses.find { it.id == id } ?: return LoadingScreen() }
    SpentForm(state, existing, matchId, viewModel, onBack, onSaved)
}

@Composable
private fun SpentForm(state: TeamState, existing: Expense?, matchId: Long?, viewModel: TeamViewModel, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val activeIds = state.activePlayers.map { it.id }.toSet()
    // Player 0 is the fund's own share, not someone to pick.
    val oldShares = existing?.shares.orEmpty().filter { it.playerId != 0L }
    val oldEach = existing?.let { fixedAmountEach(it) }

    var amountText by rememberSaveable { mutableStateOf(existing?.let { MoneyFormatter.toInput(it.amountMinorUnits) }.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: ExpenseCategory.GROUND) }
    var linkedMatchId by rememberSaveable { mutableStateOf(if (existing != null) existing.matchId else matchId) }
    var name by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var showName by rememberSaveable { mutableStateOf(existing != null) }
    var payerId by rememberSaveable { mutableStateOf(existing?.paidByPlayerId) }
    var byPlayer by rememberSaveable { mutableStateOf(existing?.paidByPlayerId != null) }
    var sharedBy by rememberSaveable {
        mutableStateOf(
            when {
                existing == null -> if (activeIds.isEmpty()) SharedBy.NOBODY else SharedBy.EVERYONE
                oldShares.isEmpty() -> SharedBy.NOBODY
                oldShares.map { it.playerId }.toSet() == activeIds -> SharedBy.EVERYONE
                else -> SharedBy.SOME
            }
        )
    }
    var some by rememberSaveable { mutableStateOf((if (oldShares.isEmpty()) activeIds else oldShares.map { it.playerId }).toList()) }
    var fixed by rememberSaveable { mutableStateOf(oldEach != null) }
    var eachText by rememberSaveable { mutableStateOf(oldEach?.let(MoneyFormatter::toInput).orEmpty()) }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var showNote by rememberSaveable { mutableStateOf(!existing?.notes.isNullOrBlank()) }
    var picker by rememberSaveable { mutableStateOf("") }

    val amount = MoneyFormatter.toMinorUnits(amountText)
    val each = MoneyFormatter.toMinorUnits(eachText)
    val match = state.matches.find { it.id == linkedMatchId }
    val sharerIds = when (sharedBy) {
        SharedBy.EVERYONE -> activeIds.toList()
        SharedBy.SOME -> some
        SharedBy.NOBODY -> emptyList()
    }
    val needsName = category == ExpenseCategory.OTHER
    val title = name.trim().ifEmpty { listOfNotNull(category.shortName, match?.opponentName).joinToString(", ") }
    val missing = when {
        amount <= 0L -> "Enter the amount."
        needsName && name.isBlank() -> "Say what it was for."
        byPlayer && payerId == null -> "Choose who paid."
        sharedBy != SharedBy.NOBODY && sharerIds.isEmpty() -> "Choose who shares it."
        fixed && sharedBy != SharedBy.NOBODY && each <= 0L -> "Enter the amount for each player."
        else -> null
    }

    AppScreen(
        if (existing == null) "We spent" else "Change expense",
        onBack = onBack,
        footer = {
            Text(
                missing ?: splitLine(state, amount, sharerIds.size, each.takeIf { fixed }, payerId.takeIf { byPlayer }),
                style = MaterialTheme.typography.bodyLarge
            )
            AppButton(
                "Save",
                {
                    viewModel.saveExpense(
                        Expense(
                            id = existing?.id ?: 0L, teamId = 0L, matchId = linkedMatchId, title = title, category = category,
                            amountMinorUnits = amount, paidByPlayerId = payerId.takeIf { byPlayer }, date = date,
                            notes = note.trim().ifEmpty { null }
                        ),
                        sharerIds, each.takeIf { fixed && sharerIds.isNotEmpty() }, onSaved
                    )
                },
                Modifier.fillMaxWidth().testTag("save_expense"),
                enabled = missing == null && !isSaving
            )
        }
    ) {
        BigMoneyField(amountText, { amountText = it }, MoneyFormatter.getCurrencySymbol(state.currencyCode), "Amount spent", "expense_amount", autoFocus = existing == null)
        Choices(ExpenseCategory.entries.map { it to it.shortName }, { it == category }, { category = it }, columns = 3, label = "On")
        if (needsName || showName) AppField("What was it?", name, { name = it }, placeholder = "Trophy", testTag = "expense_name")

        Choices(listOf(false to "Team fund", true to "A player"), { it == byPlayer }, {
            byPlayer = it
            if (it && payerId == null) picker = "payer"
        }, label = "Paid from")
        if (byPlayer) PickerField("Who paid", payerId?.let(state::playerName) ?: "Choose a player", { picker = "payer" })

        Choices(
            listOf(SharedBy.EVERYONE to "Everyone", SharedBy.SOME to "Some", SharedBy.NOBODY to "Nobody"),
            { it == sharedBy }, { sharedBy = it }, label = "Who shares it"
        )
        if (sharedBy == SharedBy.SOME) {
            // Former players stay on the list only where they already share this expense.
            val pickable = state.players.filter { it.isActive || oldShares.any { share -> share.playerId == it.id } }
            Choices(pickable.map { it.id to it.name }, { it in some }, { some = if (it in some) some - it else some + it }, columns = 2)
        }
        if (sharedBy != SharedBy.NOBODY) {
            if (fixed) {
                AppField("Each player pays", eachText, { eachText = it }, placeholder = "0", keyboardType = KeyboardType.Decimal, testTag = "amount_each")
                LinkButton("Split it equally", { fixed = false })
            } else {
                LinkButton("Charge a fixed amount each", { fixed = true })
            }
        }

        Column {
            RuledRow(match?.let { "${it.opponentName}, ${DateTimeUtils.formatDate(it.date)}" } ?: "No match", "Match") {
                LinkButton("Change", { picker = "match" })
            }
            RuledRow(DateTimeUtils.formatDate(date), "Date") { LinkButton("Change", { picker = "date" }) }
        }
        if (showNote) AppField("Note", note, { note = it }, placeholder = "Optional")
        Column {
            if (!showName && !needsName) LinkButton("Give it a name", { showName = true })
            if (!showNote) LinkButton("Add a note", { showNote = true })
        }
    }

    when (picker) {
        "payer" -> PickSheet(
            "Who paid?",
            // Keep the saved payer on the list even after they left the team.
            state.players.filter { it.isActive || it.id == existing?.paidByPlayerId }.map { (it.id as Long?) to it.name },
            payerId, { payerId = it }, { picker = "" }
        )
        "match" -> PickSheet(
            "Which match?",
            listOf<Pair<Long?, String>>(null to "No match") + state.matches.map { it.id to "${it.opponentName}, ${DateTimeUtils.formatDate(it.date)}" },
            linkedMatchId, { linkedMatchId = it }, { picker = "" }
        )
        "date" -> DateDialog(date, { date = it }) { picker = "" }
    }
}

/** The amount each player was charged when the split was not equal, otherwise null. */
internal fun fixedAmountEach(expense: Expense): Long? {
    val shares = expense.shares.filter { it.playerId != 0L }.map { it.shareAmountMinorUnits }
    if (shares.isEmpty()) return null
    val equal = expense.amountMinorUnits / shares.size
    // An equal split differs only by the remainder, which one player may carry alone.
    return shares.first().takeIf { shares.any { it < equal || it - equal >= shares.size } }
}

private fun splitLine(state: TeamState, amount: Long, players: Int, each: Long?, payerId: Long?): String {
    val payer = payerId?.let(state::playerName)
    if (players == 0) return if (payer == null) "The team fund pays all of it." else "The team will owe $payer ${state.money(amount)}."
    val share = each ?: (amount / players)
    val about = if (each == null && amount % players != 0L) "about " else ""
    val charged = "${count(players, "player")} ${if (players == 1) "is" else "are"} charged $about${state.money(share)}${if (players == 1) "" else " each"}."
    val rest = if (each == null) 0L else amount - each * players
    return if (rest > 0L) "$charged The fund covers ${state.money(rest)}." else charged
}
