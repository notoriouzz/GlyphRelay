package com.tartaruzz.glyphrelay.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tartaruzz.glyphrelay.R

@Composable
internal fun IconAction(
    @DrawableRes icon: Int,
    description: String,
    tint: Color = LocalTokens.current.secondary,
    onClick: () -> Unit,
) {
    IconButton(onClick) { Icon(painterResource(icon), description, tint = tint) }
}

@Composable
internal fun MenuItem(@StringRes label: Int, close: () -> Unit, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { close(); onClick() })
}

/** Screen frame with a back button, title and optional actions. The caller decides how content scrolls. */
@Composable
internal fun Page(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconAction(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
                Text(
                    title, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                actions()
            }
            content()
        }
    }
}

/** One full-width switch or checkbox row, so the label is part of the touch target. */
@Composable
internal fun ToggleRow(
    label: String,
    checked: Boolean,
    detail: String? = null,
    checkbox: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, role = if (checkbox) Role.Checkbox else Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label)
            if (detail != null) {
                Text(detail, color = LocalTokens.current.secondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (checkbox) Checkbox(checked, null) else Switch(checked, null)
    }
}

@Composable
internal fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected, null)
        Text(label)
    }
}

/**
 * Opens a choice, or another screen with [icon] `ic_forward`. An action has no icon.
 * With a [label], the value is shown below it.
 */
@Composable
internal fun ValueRow(
    value: String,
    label: String? = null,
    @DrawableRes icon: Int? = R.drawable.ic_expand,
    color: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val tokens = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (label != null) Text(label)
            if (label == null) Text(value, color = color)
            else Text(value, color = tokens.secondary, style = MaterialTheme.typography.bodySmall)
        }
        if (icon != null) Icon(painterResource(icon), null, tint = tokens.secondary)
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() },
        color = LocalTokens.current.accentText, style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
    )
}

/** A shortcut, drawn as a key of a keyboard. */
@Composable
private fun Key(text: String, enabled: Boolean) {
    val tokens = LocalTokens.current
    val shape = MaterialTheme.shapes.extraSmall
    Text(
        text,
        Modifier.background(if (enabled) tokens.keyEdge else tokens.border, shape).padding(bottom = 3.dp)
            .background(if (enabled) tokens.selectedTab else tokens.header, shape).padding(horizontal = 8.dp, vertical = 4.dp),
        color = if (enabled) tokens.accentText else tokens.secondary, fontSize = 14.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The key that is typed, the chevron of the logo and the text it becomes. The chevrons of short keys are in one line.
 * Behind a wide key there is too little room, so the text goes below it.
 */
@Composable
internal fun Relay(trigger: String, text: String, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val tokens = LocalTokens.current
    Layout(
        content = {
            Key(trigger, enabled)
            Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(20.dp), if (enabled) tokens.primary else tokens.secondary)
            Text(
                text, color = if (enabled) tokens.replacement else tokens.secondary, fontSize = 14.sp, lineHeight = 19.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
    ) { (keyPart, arrowPart, textPart), constraints ->
        val gap = 6.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val key = keyPart.measure(loose)
        val arrow = arrowPart.measure(loose)
        val beside = key.width <= constraints.maxWidth * 0.45f
        val arrowX = if (beside) maxOf(key.width + gap, 78.dp.roundToPx()) else 0
        val textX = arrowX + arrow.width + gap
        val result = textPart.measure(loose.copy(maxWidth = (constraints.maxWidth - textX).coerceAtLeast(0)))
        val line = maxOf(arrow.height, result.height, if (beside) key.height else 0)
        val top = if (beside) 0 else key.height + gap
        layout(constraints.maxWidth, top + line) {
            key.placeRelative(0, if (beside) (line - key.height) / 2 else 0)
            arrow.placeRelative(arrowX, top + (line - arrow.height) / 2)
            result.placeRelative(textX, top + (line - result.height) / 2)
        }
    }
}

/** The logo follows the theme chosen in the app. The launcher icon has the same geometry in `ic_logo.xml`. */
@Composable
internal fun Logo(modifier: Modifier) {
    val tokens = LocalTokens.current
    val arrow = if (tokens.dark) tokens.accentText else tokens.primary
    Canvas(modifier.background(tokens.iconTile, MaterialTheme.shapes.small)) {
        scale(size.width / 64, Offset.Zero) {
            drawLine(tokens.primary, Offset(12f, 14f), Offset(52f, 14f), 7f, StrokeCap.Round)
            drawLine(tokens.primary, Offset(32f, 14f), Offset(32f, 50f), 7f, StrokeCap.Round)
            val chevron = Path().apply { moveTo(42f, 37f); lineTo(51f, 45f); lineTo(42f, 53f) }
            drawPath(chevron, arrow, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
