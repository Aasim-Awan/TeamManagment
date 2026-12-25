package com.teamfund.manager.core.designsystem

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teamfund.manager.core.util.DateTimeUtils
import java.time.Instant
import java.time.ZoneId

enum class ButtonKind { ACTION, PAID, LINE, REMOVE }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    kind: ButtonKind = ButtonKind.ACTION,
    enabled: Boolean = true,
    minHeight: Dp = 56.dp
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (kind) {
        ButtonKind.ACTION -> colors.primary to colors.onPrimary
        ButtonKind.PAID -> Lime to OnLime
        ButtonKind.LINE -> Color.Transparent to colors.onSurface
        ButtonKind.REMOVE -> Color.Transparent to colors.error
    }
    val border = when (kind) {
        ButtonKind.LINE -> BorderStroke(1.dp, colors.outline)
        ButtonKind.REMOVE -> BorderStroke(1.dp, colors.error)
        else -> null
    }
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        border = border,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** Underlined text action with a 48dp touch target. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun AppField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    minLines: Int = 1,
    testTag: String = ""
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().testTag(testTag).semantics { contentDescription = label },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.onSurface),
            singleLine = minLines == 1,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None
            ),
            keyboardActions = keyboardActions,
            decorationBox = { input ->
                FieldBox {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = minLines, overflow = TextOverflow.Ellipsis)
                        }
                        input()
                    }
                }
            }
        )
    }
}

@Composable
private fun FieldBox(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outline, MaterialTheme.shapes.small)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Looks like a field and opens a picker. */
@Composable
fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, testTag: String = "") {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        FieldBox(
            Modifier.testTag(testTag)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClickLabel = "Change $label", onClick = onClick)
        ) {
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** Keeps the time of day when the date changes. */
@Composable
fun DateField(label: String, millis: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier, testTag: String = "date_field") {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, DateTimeUtils.formatDate(millis), { open = true }, modifier, testTag)
    if (open) DateDialog(millis, onChange) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(millis: Long, onChange: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = DateTimeUtils.localMillisToUtcPicker(millis))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onChange(DateTimeUtils.withDate(millis, DateTimeUtils.utcPickerMillisToLocal(it))) }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) { DatePicker(state = state) }
}

@Composable
fun TimeField(label: String, millis: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    PickerField(label, DateTimeUtils.formatTime(millis), {
        val current = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        TimePickerDialog(context, { _, hour, minute ->
            onChange(current.withHour(hour).withMinute(minute).toInstant().toEpochMilli())
        }, current.hour, current.minute, DateFormat.is24HourFormat(context)).show()
    }, modifier, "time_field")
}

/** The amount is the page: one large underlined number. */
@Composable
fun BigMoneyField(value: String, onValueChange: (String) -> Unit, currencySymbol: String, label: String, testTag: String, autoFocus: Boolean = false) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    val colors = MaterialTheme.colorScheme
    val style = numberStyle(64.sp).copy(color = colors.onSurface)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(currencySymbol, style = style)
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= 12) onValueChange(it) },
                modifier = Modifier.weight(1f).focusRequester(focus).testTag(testTag).semantics { contentDescription = label },
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(colors.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                decorationBox = { input ->
                    Box {
                        if (value.isEmpty()) Text("0", style = style.copy(color = colors.outline))
                        input()
                    }
                }
            )
        }
        HorizontalDivider(thickness = 2.dp, color = colors.strongRule)
    }
}

/** Grid of choice buttons; works for one choice or several. */
@Composable
fun <T> Choices(
    options: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    onClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = options.size,
    label: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) FieldLabel(label)
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (value, text) ->
                    val selected = isSelected(value)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (selected) colors.primary else Color.Transparent)
                            .border(1.dp, if (selected) colors.primary else colors.outline, MaterialTheme.shapes.small)
                            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick(value) })
                            .testTag("choice_$text")
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                            color = if (selected) colors.onPrimary else colors.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
