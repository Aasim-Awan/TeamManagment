package com.teamfund.manager.feature.team

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.ButtonKind
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.LinkButton
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.MutedSmall
import com.teamfund.manager.core.designsystem.PickSheet
import com.teamfund.manager.core.designsystem.PickerField
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.Section
import com.teamfund.manager.core.util.Currencies
import com.teamfund.manager.domain.model.SportType

/** Two steps, one save: the team, then who plays. */
@Composable
fun CreateTeamScreen(viewModel: TeamViewModel, onBack: () -> Unit, onCreated: () -> Unit) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableStateOf(1) }
    var name by rememberSaveable { mutableStateOf("") }
    var sport by rememberSaveable { mutableStateOf(SportType.CRICKET) }
    var currency by rememberSaveable { mutableStateOf(Currencies.phoneDefault()) }
    var players by rememberSaveable { mutableStateOf(listOf<String>()) }

    BackHandler(enabled = step == 2) { step = 1 }

    if (step == 1) {
        var pickCurrency by rememberSaveable { mutableStateOf(false) }
        AppScreen(
            "Your team",
            onBack = onBack,
            footer = {
                AppButton("Next: add players", { step = 2 }, Modifier.fillMaxWidth().testTag("team_next"), enabled = name.isNotBlank())
            }
        ) {
            Muted("Step 1 of 2")
            AppField("Team name", name, { name = it }, placeholder = "Northside Cricket", testTag = "team_name")
            Choices(SportType.entries.map { it to it.displayName }, { it == sport }, { sport = it }, columns = 3, label = "Sport")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PickerField("Currency", Currencies.label(currency), { pickCurrency = true })
                if (currency == Currencies.phoneDefault()) MutedSmall("Taken from your phone settings.")
            }
        }
        if (pickCurrency) {
            PickSheet("Currency", Currencies.choices(currency), currency, { currency = it }, { pickCurrency = false })
        }
    } else {
        var newName by rememberSaveable { mutableStateOf("") }
        var paste by rememberSaveable { mutableStateOf(false) }
        fun add(text: String) { players = addNames(players, text) }
        // A name still in the box counts; nobody should lose it by pressing Start.
        val all = addNames(players, newName)

        AppScreen(
            "Who plays?",
            onBack = { step = 1 },
            footer = {
                val label = if (all.isEmpty()) "Add players later" else "Start with ${count(all.size, "player")}"
                AppButton(
                    label,
                    { viewModel.createTeam(name, sport, currency, all, onCreated) },
                    Modifier.fillMaxWidth().testTag("team_create"),
                    kind = if (all.isEmpty()) ButtonKind.LINE else ButtonKind.ACTION,
                    enabled = !isSaving
                )
            }
        ) {
            Muted("Step 2 of 2")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                AppField(
                    "Player name", newName, { newName = it }, Modifier.weight(1f), placeholder = "Evan Price",
                    keyboardActions = KeyboardActions { add(newName); newName = "" }, testTag = "new_player_name"
                )
                AppButton(
                    "Add", { add(newName); newName = "" }, Modifier.width(84.dp).testTag("add_player_name"),
                    kind = ButtonKind.LINE, enabled = newName.isNotBlank(), minHeight = 52.dp
                )
            }
            LinkButton("Paste a list of names", { paste = true })
            if (players.isNotEmpty()) {
                Section(count(players.size, "player")) {
                    players.forEach { player ->
                        RuledRow(player, minHeight = 56.dp) { LinkButton("Remove", { players = players - player }) }
                    }
                }
            }
        }
        if (paste) {
            var text by rememberSaveable { mutableStateOf("") }
            AppSheet("Paste names", { paste = false }) {
                AppField("One name on each line", text, { text = it }, minLines = 6, testTag = "paste_names")
                AppButton("Add names", { add(text); paste = false }, enabled = text.isNotBlank())
            }
        }
    }
}

/** Splits on new lines and commas; skips blanks and names already on the list. */
internal fun addNames(existing: List<String>, text: String): List<String> =
    (existing + text.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }).distinctBy { it.lowercase() }
