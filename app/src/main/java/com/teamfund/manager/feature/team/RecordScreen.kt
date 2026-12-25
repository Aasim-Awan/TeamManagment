package com.teamfund.manager.feature.team

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.BigAmount
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.DateField
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RemoveSheet
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MoneyFormatter

/** One payment or charge: look at it, change it or remove it. */
@Composable
fun RecordScreen(kind: RecordKind, id: Long, viewModel: TeamViewModel, onBack: () -> Unit, onRules: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val record = state.record(kind, id) ?: return LoadingScreen()
    var editing by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val noun = if (kind == RecordKind.CHARGE) "charge" else "payment"

    if (editing) {
        BackHandler { editing = false }
        EditRecord(state, record, noun, isSaving, { editing = false }) { amount, note, date ->
            viewModel.updateRecord(record, amount, note, date) { editing = false }
        }
        return
    }

    AppScreen(
        if (kind == RecordKind.CHARGE) state.playerName(record.playerId) else "Payment",
        onBack = onBack,
        footer = {
            AppButton("Change $noun", { editing = true }, Modifier.fillMaxWidth().testTag("change_record"))
            AppButton("Remove $noun", { removing = true }, Modifier.fillMaxWidth().testTag("remove_record"), ButtonKind.REMOVE)
        }
    ) {
        BigAmount(
            state.money(record.amountMinorUnits),
            "${record.title}. ${DateTimeUtils.formatDate(record.date)}",
            if (record.fundSign > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
        record.note?.takeIf { it.isNotBlank() && it != record.title }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }

        if (kind == RecordKind.CHARGE) {
            val left = state.openFines[id] ?: 0L
            Muted(if (left > 0L) "${state.money(left)} still to pay." else "Paid.")
        } else if (record.fundSign > 0) {
            val covers = state.covers(record)
            val upFront = record.amountMinorUnits - covers.sumOf { it.amountMinorUnits }
            Section("What it covers") {
                covers.forEach { RuledRow(it.label, DateTimeUtils.formatDate(it.date)) { Amount(state.money(it.amountMinorUnits)) } }
                if (upFront > 0L) RuledRow("Money up front", "Comes off the next charge") { Amount(state.money(upFront)) }
            }
            Muted("Payments clear the oldest charge first.")
        }
        LinkButton("How payments work", onRules)
    }

    if (removing) {
        RemoveSheet(
            "Remove this ${state.money(record.amountMinorUnits)} $noun?",
            "Use this only if it was entered by mistake.",
            "Remove $noun",
            onRemove = { removing = false; viewModel.removeRecord(record, onBack) },
            onDismiss = { removing = false }
        ) { Effect(state, record, newAmount = 0L) }
    }
}

@Composable
private fun EditRecord(
    state: TeamState,
    record: MoneyRecord,
    noun: String,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSave: (Long, String?, Long) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf(MoneyFormatter.toInput(record.amountMinorUnits)) }
    var note by rememberSaveable { mutableStateOf(record.note.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(record.date) }
    val amount = MoneyFormatter.toMinorUnits(amountText)
    AppScreen(
        "Change $noun",
        onBack = onBack,
        footer = {
            AppButton("Save change", { onSave(amount, note.trim().ifEmpty { null }, date) }, Modifier.fillMaxWidth().testTag("save_record"), enabled = amount > 0L && !isSaving)
        }
    ) {
        AppField(record.title, amountText, { amountText = it }, keyboardType = KeyboardType.Decimal, testTag = "record_amount")
        DateField("Date", date, { date = it })
        AppField("Note", note, { note = it }, placeholder = "Optional")
        if (amount > 0L && amount != record.amountMinorUnits) {
            Section("After this change") { Effect(state, record, amount) }
        }
    }
}

/** What the fund and the player's balance become when the record's amount is [newAmount]. */
@Composable
private fun Effect(state: TeamState, record: MoneyRecord, newAmount: Long) {
    val delta = newAmount - record.amountMinorUnits
    val fund = state.finance.teamFundBalanceMinorUnits
    if (record.fundSign != 0) {
        RuledRow("In the fund", "Now ${state.money(fund)}") { Amount(state.money(fund + record.fundSign * delta)) }
    }
    val summary = state.summary(record.playerId)
    if (summary != null && record.owedSign != 0) {
        val after = summary.positionMinorUnits - record.owedSign * delta
        RuledRow("${summary.player.firstName} ${if (after > 0L) "paid extra" else "owes"}") { Amount(state.money(kotlin.math.abs(after))) }
    }
}

@Composable
fun RulesScreen(onBack: () -> Unit) {
    AppScreen("How payments work", onBack = onBack, gap = 14.dp) {
        listOf(
            "A charge is not a payment" to "A shared cost, match fee, fine or due adds to what a player owes. The fund changes only when money moves.",
            "Oldest first" to "A payment clears the oldest charge first. Paying part of a charge leaves the rest open.",
            "Paid too much" to "The extra stays with the player and comes off the next charge.",
            "A player paid the shop" to "That money counts as theirs. It covers what they owe, and the team owes them the rest.",
            "Entered something wrong" to "Change or remove the entry. Every total is worked out again.",
            "Removing a cost" to "The charge goes away for everyone. Money already paid for it stays with the player.",
            "A player leaves" to "Their records and anything they owe stay."
        ).forEach { (title, text) ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.bodyLarge)
                Muted(text, Modifier.padding(bottom = 11.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
