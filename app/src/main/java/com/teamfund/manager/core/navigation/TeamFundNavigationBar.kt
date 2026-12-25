package com.teamfund.manager.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.teamfund.manager.core.designsystem.AppButton

private val tabs = listOf(
    Triple(Routes.TEAM, "Team", Icons.Outlined.Group),
    Triple(Routes.MATCHES, "Matches", Icons.Outlined.SportsScore),
    Triple(Routes.HISTORY, "History", Icons.AutoMirrored.Outlined.ReceiptLong)
)

val topLevelRoutes = tabs.map { it.first }.toSet()

/** Three places to look, and one button for everything that gets added. */
@Composable
fun TeamFundNavigationBar(currentRoute: String?, onNavigate: (String) -> Unit, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.background(colors.background)) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (route, label, icon) ->
                val selected = route == currentRoute
                val color = if (selected) colors.onSurface else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp)
                        .selectable(selected, role = Role.Tab) { onNavigate(route) }
                        .testTag("nav_$label"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = null, tint = color)
                    Text(
                        label, color = color, maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                    )
                }
            }
            AppButton("Add", onAdd, Modifier.width(96.dp).testTag("nav_Add"), minHeight = 52.dp)
        }
    }
}
