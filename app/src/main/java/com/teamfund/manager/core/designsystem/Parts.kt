package com.teamfund.manager.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Every screen: title row, optional full-width [banner], scrolling content and a fixed [footer]
 * for the main action.
 */
@Composable
fun AppScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    banner: (@Composable () -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    gap: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .padding(start = if (onBack == null) 20.dp else 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, Modifier.testTag("top_bar_back_button"))
            }
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (onTitleClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Switch team", onClick = onTitleClick) else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    Modifier.weight(1f, fill = false).semantics { heading() },
                    style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (onTitleClick != null) {
                    Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.padding(start = 6.dp).size(20.dp))
                }
            }
            actions()
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            banner?.invoke()
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = if (banner == null) 12.dp else 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(gap),
                content = content
            )
        }
        if (footer != null) {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = footer
            )
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.size(48.dp)) { Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface) }
}

/** Heading on a strong rule, then its rows. */
@Composable
fun Section(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            trailing?.invoke()
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.strongRule)
        content()
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun MutedSmall(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One ruled line of a list. */
@Composable
fun RuledRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    minHeight: Dp = 60.dp,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier.then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = minHeight).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun Chevron() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
}

@Composable
fun PaidCheck() {
    Icon(Icons.Outlined.Check, contentDescription = "Paid up", tint = MaterialTheme.colorScheme.secondary)
}

@Composable
fun StatusText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
}

@Composable
fun Amount(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text, style = numberStyle(24.sp), color = color, maxLines = 1)
}

/** One line that steps down in size until the whole amount fits, so long currencies are never cut. */
@Composable
fun FittingNumber(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier) {
    var fitted by remember(text.length, size) { mutableStateOf(size) }
    var ready by remember(text.length, size) { mutableStateOf(false) }
    Text(
        text,
        modifier.drawWithContent { if (ready) drawContent() },
        style = numberStyle(fitted),
        color = color,
        maxLines = 1,
        softWrap = false,
        onTextLayout = {
            if (it.didOverflowWidth && fitted.value > 20f) fitted *= 0.9f else ready = true
        }
    )
}

@Composable
fun BigAmount(text: String, caption: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column {
        FittingNumber(text, 72.sp, color)
        Muted(caption)
    }
}

/** One block per player; lime once the player is paid up. */
@Composable
fun Pegs(paid: Int, total: Int) {
    if (total == 0) return
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = "$paid of $total players paid up" },
        horizontalArrangement = Arrangement.spacedBy(if (total > 16) 2.dp else 6.dp)
    ) {
        repeat(total) { index ->
            val color by animateColorAsState(if (index < paid) Lime else PegEmpty, label = "peg")
            Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(3.dp)).background(color))
        }
    }
}

@Composable
fun Scoreboard(fund: String, toCollect: String?, paid: Int, total: Int, line: String) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.board).padding(20.dp).testTag("scoreboard"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(if (toCollect == null) 1f else 1.7f)) {
                BoardLabel("In the fund")
                FittingNumber(fund, 76.sp, Lime)
            }
            if (toCollect != null) {
                Column(Modifier.weight(1f).padding(bottom = 8.dp), horizontalAlignment = Alignment.End) {
                    BoardLabel("To collect")
                    FittingNumber(toCollect, 36.sp, OnBoard)
                }
            }
        }
        Pegs(paid, total)
        Text(line, style = MaterialTheme.typography.labelSmall.copy(fontSize = 15.sp), color = OnBoard)
    }
}

@Composable
fun BoardLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.copy(fontSize = 15.sp), color = OnBoardMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                LinkButton("Close", onDismiss)
            }
            content()
        }
    }
}

/** Asks before something is removed; [content] shows what will change. */
@Composable
fun RemoveSheet(
    title: String,
    message: String,
    removeLabel: String,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    AppSheet(title, onDismiss) {
        Muted(message)
        Column(content = content)
        AppButton(removeLabel, onRemove, kind = ButtonKind.REMOVE, modifier = Modifier.fillMaxWidth().testTag("confirm_remove"))
        AppButton("Keep it", onDismiss)
    }
}

/** A list to pick one entry from. */
@Composable
fun <T> PickSheet(title: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit, onDismiss: () -> Unit, message: String? = null) {
    AppSheet(title, onDismiss) {
        if (message != null) Muted(message)
        Column {
            options.forEach { (value, label) ->
                RuledRow(label, onClick = { onPick(value); onDismiss() }, minHeight = 56.dp) {
                    if (value == selected) Icon(Icons.Outlined.Check, contentDescription = "Selected")
                }
            }
        }
    }
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { Spacer(Modifier.size(1.dp)) }
}
