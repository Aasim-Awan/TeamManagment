package com.teamfund.manager.feature.team

import com.teamfund.manager.core.util.AppLog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.TeamMessages
import com.teamfund.manager.domain.model.Player
import com.teamfund.manager.feature.matches.shareText

/** The reminder for one player, ready to change and send. The user presses send in their chat app. */
@Composable
fun RemindScreen(playerId: Long, viewModel: TeamViewModel, onBack: () -> Unit, onPayTo: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = viewModel.shareSettings.collectAsStateWithLifecycle().value ?: return LoadingScreen()
    val context = LocalContext.current
    val summary = state.summary(playerId) ?: return LoadingScreen()
    val player = summary.player
    val first = player.firstName
    val number = TeamMessages.chatNumber(player.phoneNumber, state.currencyCode)

    val written = TeamMessages.reminder(
        first, state.team?.name.orEmpty(), summary.amountTeamShouldCollectMinorUnits,
        state.owedLines(playerId).map { it.label to it.amountMinorUnits }, state.currencyCode, settings.account, settings.language
    )
    // A new amount, account or language writes the message again.
    var message by rememberSaveable(written) { mutableStateOf(written) }
    var askPhone by rememberSaveable { mutableStateOf(false) }

    AppScreen(
        "Remind $first",
        onBack = onBack,
        footer = {
            if (number != null) {
                Muted("The chat with $first opens with this message. You press send there.")
                AppButton("Open the chat", { openChat(context, number, message) }, Modifier.fillMaxWidth().testTag("open_chat"), enabled = message.isNotBlank())
                AppButton("Send another way", { shareText(context, message) }, kind = ButtonKind.LINE, enabled = message.isNotBlank())
            } else {
                AppButton("Choose where to send", { shareText(context, message) }, enabled = message.isNotBlank())
            }
        }
    ) {
        LanguageChoice(settings.language, viewModel::setMessageLanguage)
        AppField("Message", message, { message = it }, minLines = 6, testTag = "message")
        Column {
            RuledRow(settings.account?.line ?: "Not in the message", "Where $first pays you") {
                LinkButton(if (settings.account == null) "Add" else "Change", onPayTo)
            }
            RuledRow(player.phoneNumber?.takeIf { it.isNotBlank() } ?: "No number yet", "$first's mobile number") {
                LinkButton(if (player.phoneNumber.isNullOrBlank()) "Add" else "Change", { askPhone = true })
            }
        }
    }
    if (askPhone) PhoneSheet(player, state, viewModel, "Save", onSaved = { askPhone = false }, onDismiss = { askPhone = false })
}

@Composable
internal fun LanguageChoice(language: MessageLanguage, onPick: (MessageLanguage) -> Unit, label: String? = null) {
    Choices(MessageLanguage.entries.map { it to it.label }, { it == language }, onPick, label = label)
}

/** Asks once for a number a chat can open with; [onSkip] goes on without one. */
@Composable
internal fun PhoneSheet(
    player: Player,
    state: TeamState,
    viewModel: TeamViewModel,
    saveLabel: String,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
    onSkip: (() -> Unit)? = null
) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var phone by rememberSaveable { mutableStateOf(player.phoneNumber.orEmpty()) }
    val isPkr = state.currencyCode == "PKR"
    val usable = TeamMessages.chatNumber(phone, state.currencyCode) != null
    AppSheet("${player.firstName}'s mobile number", onDismiss) {
        AppField("Phone", phone, { phone = it }, placeholder = if (isPkr) "0321 0000000" else "+44 7700 900000", keyboardType = KeyboardType.Phone, testTag = "chat_phone")
        if (phone.isNotBlank() && !usable) {
            Text(
                if (isPkr) "Enter all 11 digits, or start with + and the country code." else "Start with + and the country code.",
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            Muted("Saved with ${player.firstName}'s details, so you add it once.")
        }
        AppButton(saveLabel, { viewModel.savePhone(player.id, phone, onSaved) }, Modifier.fillMaxWidth().testTag("save_phone"), enabled = usable && !isSaving)
        if (onSkip != null) AppButton("Continue without a number", onSkip, kind = ButtonKind.LINE)
    }
}

/** Opens the chat with [number]; a phone without that chat app gets the share sheet. */
private fun openChat(context: Context, number: String, message: String) {
    AppLog.i("Reminder: open chat")
    val link = Uri.parse("https://wa.me/$number?text=${Uri.encode(message)}")
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link).setPackage(app))
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
    shareText(context, message)
}
