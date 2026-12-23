package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.domain.Rule

@Composable
internal fun RuleTable(
    rules: List<Rule>,
    selected: Set<String>,
    reorderable: Boolean,
    emptyText: String,
    modifier: Modifier,
    onOpen: (Rule) -> Unit,
    onToggleSelect: (Rule) -> Unit,
    onReorder: (List<String>) -> Unit,
    menu: @Composable (rule: Rule, close: () -> Unit) -> Unit,
) {
    val tokens = LocalTokens.current
    val listState = rememberLazyListState()
    // While dragging, the list shows its own order. The store is updated once, when the drag ends.
    var order by remember(rules) { mutableStateOf(rules) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }

    fun swap(from: Int, to: Int) {
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    val finish by rememberUpdatedState {
        dragged = null
        offset = 0f
        if (order != rules) onReorder(order.map(Rule::id))
    }

    // The gesture code of a row outlives a change of the rules, so it must always reach the current order.
    val drag by rememberUpdatedState { id: String, by: Float ->
        offset += by
        val items = listState.layoutInfo.visibleItemsInfo
        val me = items.firstOrNull { it.key == id } ?: return@rememberUpdatedState
        val center = me.offset + offset + me.size / 2f
        val target = items.firstOrNull { it.key != id && center > it.offset && center < it.offset + it.size }
            ?: return@rememberUpdatedState
        // Swap only past the middle of the neighbor, so rows of different heights do not flicker.
        val middle = target.offset + target.size / 2f
        val below = target.index > me.index
        if (if (below) center > middle else center < middle) {
            offset += if (below) -target.size.toFloat() else target.size.toFloat()
            swap(me.index, target.index)
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(tokens.header).padding(start = 16.dp, end = if (reorderable) 96.dp else 48.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val style = MaterialTheme.typography.labelMedium
            Text(stringResource(R.string.trigger), Modifier.weight(0.3f), tokens.secondary, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.replacement), Modifier.weight(0.7f), tokens.secondary, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (rules.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(emptyText, color = tokens.secondary)
            }
            return
        }
        LazyColumn(Modifier.fillMaxSize(), listState) {
            itemsIndexed(order, key = { _, rule -> rule.id }) { index, rule ->
                val isDragged = dragged == rule.id
                val isSelected = rule.id in selected
                val moveUp = stringResource(R.string.move_up)
                val moveDown = stringResource(R.string.move_down)
                val off = stringResource(R.string.rule_disabled)
                var open by remember { mutableStateOf(false) }

                Column(
                    Modifier.zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (isDragged) offset else 0f }
                        .background(if (isSelected || isDragged) tokens.selectedTab else tokens.background),
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .combinedClickable(
                                onClickLabel = stringResource(if (selected.isEmpty()) R.string.edit else R.string.select),
                                onLongClickLabel = stringResource(R.string.select),
                                onLongClick = { onToggleSelect(rule) },
                                onClick = { if (selected.isEmpty()) onOpen(rule) else onToggleSelect(rule) },
                            )
                            .semantics {
                                if (selected.isNotEmpty()) this.selected = isSelected
                                if (!rule.enabled) stateDescription = off
                                // Dragging needs a gesture, so screen readers get the same thing as actions.
                                if (reorderable) customActions = buildList {
                                    if (index > 0) add(
                                        CustomAccessibilityAction(moveUp) { swap(index, index - 1); finish(); true },
                                    )
                                    if (index < order.lastIndex) add(
                                        CustomAccessibilityAction(moveDown) { swap(index, index + 1); finish(); true },
                                    )
                                }
                            }
                            .padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            Modifier.weight(1f).padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                rule.trigger, Modifier.weight(0.3f), if (rule.enabled) tokens.accentText else tokens.secondary, fontSize = 14.sp,
                                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                lineHeight = 18.sp,
                            )
                            Row(
                                Modifier.weight(0.7f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                            ) {
                                Text(
                                    rule.replacement, Modifier.weight(1f),
                                    if (rule.enabled) tokens.replacement else tokens.secondary, fontSize = 13.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp,
                                )
                                if (!rule.enabled) Text(off, color = tokens.secondary, fontSize = 12.sp)
                            }
                        }
                        if (reorderable) {
                            Box(
                                Modifier.size(48.dp).pointerInput(rule.id) {
                                    detectDragGestures(
                                        onDragStart = { dragged = rule.id; offset = 0f },
                                        onDragEnd = { finish() },
                                        onDragCancel = { finish() },
                                    ) { change, amount -> change.consume(); drag(rule.id, amount.y) }
                                },
                                contentAlignment = Alignment.Center,
                            ) { Icon(painterResource(R.drawable.ic_drag), null, tint = tokens.secondary) }
                        }
                        Box {
                            IconAction(R.drawable.ic_more, stringResource(R.string.options_for, rule.trigger)) { open = true }
                            DropdownMenu(open, { open = false }) { menu(rule) { open = false } }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
