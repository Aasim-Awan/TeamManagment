package com.teamfund.manager.feature.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.BigAmount
import com.teamfund.manager.core.designsystem.BigMoneyField
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.DateField
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.PaidCheck
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.DateTimeUtils
import com.teamfund.manager.core.util.MoneyFormatter
import com.teamfund.manager.core.util.TeamMessages
import com.teamfund.manager.domain.model.CricketRole
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.domain.model.PlayerRole
import com.teamfund.manager.domain.model.SportType

@Composable
fun PlayerScreen(
    playerId: Long,
    viewModel: TeamViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAmount: (toPlayer: Boolean) -> Unit,
    onRemind: () -> Unit,
    onExpense: (Long) -> Unit,
    onRecord: (RecordKind, Long) -> Unit,
    onHistory: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val summary = state.summary(playerId) ?: return LoadingScreen()
    val player = summary.player
    val first = player.firstName
    val owed = summary.amountTeamShouldCollectMinorUnits
    val teamOwes = summary.teamOwesMinorUnits
    val ahead = summary.aheadMinorUnits
    val fund = state.finance.teamFundBalanceMinorUnits
    var showCharge by rememberSaveable { mutableStateOf(false) }
    var askPhone by rememberSaveable { mutableStateOf(false) }

    AppScreen(
        player.name,
        onBack = onBack,
        actions = { LinkButton("Edit", onEdit) },
        footer = {
            when {
                owed > 0L -> {
                    AppButton(
                        "Paid ${state.money(owed)}", { viewModel.playerPaid(playerId, owed, onSaved = onBack) },
                        Modifier.fillMaxWidth().testTag("player_paid"), ButtonKind.PAID, !isSaving
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppButton("Other amount", { onAmount(false) }, Modifier.weight(1f), ButtonKind.LINE)
                        AppButton("Remind", {
                            if (TeamMessages.chatNumber(player.phoneNumber, state.currencyCode) == null) askPhone = true else onRemind()
                        }, Modifier.weight(1f), ButtonKind.LINE)
                    }
                }
                teamOwes > 0L -> {
                    Text(
                        "The fund will go from ${state.money(fund)} to ${state.money(fund - teamOwes)}. Or leave it, and it comes off the next charge.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    AppButton("We paid $first ${state.money(teamOwes)}", { viewModel.payPlayerBack(playerId, teamOwes, onSaved = onBack) }, enabled = !isSaving)
                    AppButton("We paid a different amount", { onAmount(true) }, kind = ButtonKind.LINE)
                }
                else -> {
                    if (ahead > 0L) AppButton("Give money back", { onAmount(true) }, kind = ButtonKind.LINE)
                    AppButton("$first paid money up front", { onAmount(false) }, kind = ButtonKind.LINE)
                }
            }
        }
    ) {
        when {
            owed > 0L -> BigAmount(state.money(owed), "still to pay")
            teamOwes > 0L -> BigAmount(state.money(teamOwes), "we owe $first")
            ahead > 0L -> BigAmount(state.money(ahead), "paid extra. It comes off the next charge.", MaterialTheme.colorScheme.secondary)
            else -> BigAmount(state.money(0L), "to pay. All paid up.")
        }

        val about = listOfNotNull(
            "Left the team".takeIf { !player.isActive },
            player.role.displayName.takeIf { player.role != PlayerRole.PLAYER },
            player.cricketRole.displayName.takeIf { player.cricketRole != CricketRole.UNSPECIFIED },
            player.phoneNumber?.takeIf { it.isNotBlank() }
        )
        if (about.isNotEmpty()) Muted(about.joinToString(", "))

        val open = state.owedLines(playerId)
        if (open.isNotEmpty()) {
            Section("What for") {
                open.forEach { charge ->
                    RuledRow(charge.label, DateTimeUtils.formatDate(charge.date), when {
                        charge.expenseId != null -> ({ onExpense(charge.expenseId) })
                        charge.fineId != null -> ({ onRecord(RecordKind.CHARGE, charge.fineId) })
                        else -> null
                    }) { Amount(state.money(charge.amountMinorUnits)) }
                }
            }
        }
        if (teamOwes > 0L) {
            Section("Paid for the team") {
                state.expenses.filter { it.paidByPlayerId == playerId }.take(5).forEach { expense ->
                    RuledRow(expense.title, DateTimeUtils.formatDate(expense.date), { onExpense(expense.id) }) {
                        Amount(state.money(expense.amountMinorUnits))
                    }
                }
            }
        }
        val payments = state.payments(playerId)
        if (payments.isNotEmpty()) {
            Section("Payments") {
                payments.take(5).forEach { payment ->
                    val verb = if (payment.fundSign < 0) "We paid" else "Paid"
                    RuledRow(
                        "$verb ${state.money(payment.amountMinorUnits)}",
                        listOfNotNull(DateTimeUtils.formatDate(payment.date), payment.note?.takeIf { it.isNotBlank() }).joinToString(". "),
                        { onRecord(payment.kind, payment.id) }
                    ) { PaidCheck() }
                }
            }
        }
        androidx.compose.foundation.layout.Column {
            LinkButton("Add a fine or charge", { showCharge = true })
            LinkButton("All of $first's entries", onHistory)
        }
    }

    if (showCharge) ChargeSheet(state, player, viewModel) { showCharge = false }
    if (askPhone) {
        PhoneSheet(
            player, state, viewModel, "Save and write the message",
            onSaved = { askPhone = false; onRemind() }, onDismiss = { askPhone = false }, onSkip = { askPhone = false; onRemind() }
        )
    }
}

@Composable
private fun ChargeSheet(state: TeamState, player: Player, viewModel: TeamViewModel, onDismiss: () -> Unit) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var reason by rememberSaveable { mutableStateOf(FineReason.LATE) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var paidNow by rememberSaveable { mutableStateOf(false) }
    val amount = MoneyFormatter.toMinorUnits(amountText)
    val position = state.summary(player.id)?.positionMinorUnits ?: 0L

    AppSheet("Charge ${player.firstName}", onDismiss) {
        Choices(listOf(FineReason.LATE to "Late", FineReason.NO_SHOW to "No show", FineReason.OTHER to "Other"), { it == reason }, { reason = it })
        if (reason == FineReason.OTHER) AppField("What for", note, { note = it }, placeholder = "Lost ball")
        AppField("Amount", amountText, { amountText = it }, placeholder = "0", keyboardType = KeyboardType.Decimal, testTag = "charge_amount")
        Choices(listOf(false to "Pays later", true to "Paid now"), { it == paidNow }, { paidNow = it })
        if (amount > 0L) {
            val after = position - if (paidNow) 0L else amount
            Text(
                when {
                    paidNow -> "The fund will go up by ${state.money(amount)}."
                    after < 0L -> "${player.firstName} will owe ${state.money(-after)}."
                    else -> "Comes off the ${state.money(position)} ${player.firstName} paid extra."
                },
                style = MaterialTheme.typography.bodyLarge
            )
        }
        AppButton(
            "Add charge",
            { viewModel.addCharge(player.id, reason, amount, note.trim().ifEmpty { null }.takeIf { reason == FineReason.OTHER }, paidNow, onDismiss) },
            Modifier.fillMaxWidth().testTag("add_charge"),
            enabled = amount > 0L && !isSaving
        )
    }
}

/** Any other amount, in either direction. */
@Composable
fun AmountScreen(playerId: Long, toPlayer: Boolean, viewModel: TeamViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val summary = state.summary(playerId) ?: return LoadingScreen()
    var amountText by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf("") }
    val amount = MoneyFormatter.toMinorUnits(amountText)
    val first = summary.player.firstName
    val name = summary.player.name
    val savedNote = note.trim().ifEmpty { null }

    AppScreen(
        if (toPlayer) "We paid $name" else "$name paid",
        onBack = onBack,
        footer = {
            val label = (if (toPlayer) "We paid " else "Paid ") + if (amount > 0L) state.money(amount) else ""
            AppButton(
                label.trim(),
                {
                    if (toPlayer) viewModel.payPlayerBack(playerId, amount, date, savedNote, onSaved)
                    else viewModel.playerPaid(playerId, amount, date = date, note = savedNote, onSaved = onSaved)
                },
                Modifier.fillMaxWidth().testTag("save_payment"),
                if (toPlayer) ButtonKind.ACTION else ButtonKind.PAID,
                amount > 0L && !isSaving
            )
        }
    ) {
        androidx.compose.foundation.layout.Column {
            BigMoneyField(amountText, { amountText = it }, MoneyFormatter.getCurrencySymbol(state.currencyCode), "Amount paid", "payment_amount")
            Spacer(Modifier.height(10.dp))
            Text(paymentEffect(state, summary.positionMinorUnits, amount, toPlayer, first), style = MaterialTheme.typography.bodyLarge)
        }
        DateField("Date", date, { date = it })
        AppField("Note", note, { note = it }, placeholder = "Optional")
    }
}

private fun paymentEffect(state: TeamState, position: Long, amount: Long, toPlayer: Boolean, first: String): String {
    val after = if (toPlayer) position - amount else position + amount
    return when {
        amount == 0L -> when {
            position < 0L -> "$first still has ${state.money(-position)} to pay."
            position > 0L -> "$first has paid ${state.money(position)} extra."
            else -> "$first is all paid up."
        }
        after < 0L -> if (toPlayer) "$first will owe ${state.money(-after)}." else "Leaves ${state.money(-after)} to pay."
        after == 0L -> "$first will be all paid up."
        !toPlayer && position < 0L -> "Clears the ${state.money(-position)}. The other ${state.money(after)} comes off the next charge."
        else -> "$first will have paid ${state.money(after)} extra."
    }
}

@Composable
fun EditPlayerScreen(playerId: Long?, viewModel: TeamViewModel, onBack: () -> Unit, onOpenPlayer: (Long) -> Unit, onRemoved: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val player = playerId?.let { id -> state.players.find { it.id == id } ?: return LoadingScreen() }
    var name by rememberSaveable { mutableStateOf(player?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(player?.phoneNumber.orEmpty()) }
    var role by rememberSaveable { mutableStateOf(player?.role ?: PlayerRole.PLAYER) }
    var cricketRole by rememberSaveable { mutableStateOf(player?.cricketRole ?: CricketRole.UNSPECIFIED) }
    var duplicateId by rememberSaveable { mutableStateOf<Long?>(null) }
    var askLeft by rememberSaveable { mutableStateOf(false) }

    AppScreen(
        player?.name ?: "New player",
        onBack = onBack,
        footer = {
            AppButton(
                if (player == null) "Add player" else "Save",
                {
                    viewModel.savePlayer(playerId, name, role, cricketRole, phone.trim().ifEmpty { null }, onBack) { duplicateId = it.id }
                },
                Modifier.fillMaxWidth().testTag("save_player"),
                enabled = name.isNotBlank() && !isSaving
            )
        }
    ) {
        AppField("Name", name, { name = it }, testTag = "player_name")
        AppField("Phone", phone, { phone = it }, placeholder = "Optional", keyboardType = KeyboardType.Phone)
        if (state.team?.sport == SportType.CRICKET) {
            Choices(
                listOf(CricketRole.BATTER, CricketRole.BOWLER, CricketRole.ALL_ROUNDER, CricketRole.WICKET_KEEPER).map { it to it.displayName },
                { it == cricketRole },
                // A second tap clears it: the role is optional.
                { cricketRole = if (it == cricketRole) CricketRole.UNSPECIFIED else it },
                columns = 2, label = "Plays as"
            )
        }
        Choices(
            listOf(PlayerRole.PLAYER, PlayerRole.CAPTAIN, PlayerRole.VICE_CAPTAIN, PlayerRole.MANAGER).map { it to it.displayName },
            { it == role }, { role = it }, columns = 2, label = "In the team"
        )
        if (player != null) {
            if (player.isActive) LinkButton("${player.firstName} has left the team", { askLeft = true })
            else LinkButton("${player.firstName} is back in the team", { viewModel.playerReturned(player.id, onBack) })
        }
    }

    if (askLeft && player != null) {
        AppSheet("Has ${player.firstName} left?", { askLeft = false }) {
            Muted("New costs will no longer include ${player.firstName}. Their records and anything they owe stay. A player with no records is deleted.")
            AppButton("${player.firstName} has left", { askLeft = false; viewModel.playerLeft(player, onRemoved) }, kind = ButtonKind.REMOVE)
            AppButton("Keep in the team", { askLeft = false })
        }
    }
    state.players.find { it.id == duplicateId }?.let { existing ->
        AppSheet("${existing.name} is already here", { duplicateId = null }) {
            Muted(if (existing.isActive) "There is a player with this name in the team." else "This player left the team. Bring them back to keep their records together.")
            AppButton(if (existing.isActive) "Open ${existing.firstName}" else "Bring ${existing.firstName} back", {
                duplicateId = null
                if (existing.isActive) onOpenPlayer(existing.id) else viewModel.playerReturned(existing.id) { onOpenPlayer(existing.id) }
            })
        }
    }
}
