package com.teamfund.manager.feature.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.core.designsystem.Amount
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.IconAction
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.domain.model.InventoryCategory

@Composable
fun KitScreen(viewModel: KitViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (state.isLoading) return LoadingScreen()
    var name by rememberSaveable { mutableStateOf("") }

    AppScreen(
        "Kit",
        onBack = onBack,
        footer = {
            AppButton(
                "Add item", { viewModel.addItem(name, InventoryCategory.OTHER, 1); name = "" },
                Modifier.fillMaxWidth().testTag("add_kit"), enabled = name.isNotBlank()
            )
        }
    ) {
        if (state.items.isEmpty()) Muted("Keep count of balls, pads and anything else the team owns.")
        if (state.items.isNotEmpty()) Column {
            state.items.forEach { item ->
                RuledRow(item.name, minHeight = 68.dp) {
                    // The stock never goes below zero.
                    IconAction(Icons.Outlined.Remove, "Remove one, ${item.name}", { if (item.quantity > 0) viewModel.adjustStock(item.id, -1, null) })
                    Amount(item.quantity.toString())
                    IconAction(Icons.Outlined.Add, "Add one, ${item.name}", { viewModel.adjustStock(item.id, 1, null) })
                }
            }
        }
        AppField("New item", name, { name = it }, placeholder = "Practice net", testTag = "kit_name")
    }
}
