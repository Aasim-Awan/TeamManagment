package com.teamfund.manager.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.PayAccount
import com.teamfund.manager.core.util.TeamMessages
import com.teamfund.manager.feature.team.TeamViewModel

/** The account written in messages to players. Each team has its own. */
@Composable
fun PayToScreen(viewModel: TeamViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val settings = viewModel.shareSettings.collectAsStateWithLifecycle().value ?: return LoadingScreen()
    val saved = settings.account
    val isPkr = state.currencyCode == "PKR"
    var service by rememberSaveable { mutableStateOf(saved?.service ?: if (isPkr) PayAccount.PAKISTAN.first() else "") }
    var number by rememberSaveable { mutableStateOf(saved?.number.orEmpty()) }
    var holder by rememberSaveable { mutableStateOf(saved?.holder.orEmpty()) }
    val account = PayAccount(service.trim(), number.trim(), holder.trim())
    val isReady = account.service.isNotEmpty() && account.number.isNotEmpty()

    AppScreen(
        "Where players pay you",
        onBack = onBack,
        footer = {
            AppButton("Save", { viewModel.setPayAccount(account, onBack) }, Modifier.fillMaxWidth().testTag("save_pay_to"), enabled = isReady && !isSaving)
            if (saved != null) {
                AppButton("Leave it out of messages", { viewModel.setPayAccount(null, onBack) }, kind = ButtonKind.LINE, enabled = !isSaving)
            }
        }
    ) {
        if (isPkr) Choices(PayAccount.PAKISTAN.map { it to it }, { it == service }, { service = it }, columns = 2)
        else AppField("Bank or app", service, { service = it }, placeholder = "PayPal", testTag = "pay_service")
        AppField(
            if (service == PayAccount.BANK) "Account number or IBAN" else "Number", number, { number = it },
            placeholder = if (isPkr && service != PayAccount.BANK) "0300 0000000" else "",
            keyboardType = if (isPkr && service != PayAccount.BANK) KeyboardType.Phone else KeyboardType.Text, testTag = "pay_number"
        )
        AppField("Name on the account", holder, { holder = it }, placeholder = "Optional", testTag = "pay_holder")
        if (isReady) {
            Section("In your messages") {
                Text(TeamMessages.payLine(account, settings.language), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Muted("SquadTally only writes this in the message. Money goes straight to you, and you mark it paid.")
    }
}
