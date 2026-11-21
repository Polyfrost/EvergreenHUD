@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.potion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.DropdownMenu
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.NumberField
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.UiSound
import org.polyfrost.oneconfig.api.ui.v1.components.fadingEdges
import org.polyfrost.oneconfig.api.ui.v1.components.onClick
import org.polyfrost.oneconfig.api.ui.v1.components.playUiSound
import org.polyfrost.oneconfig.api.ui.v1.components.rememberInteractionSource
import org.polyfrost.oneconfig.api.ui.v1.components.rememberReorderState
import org.polyfrost.oneconfig.api.ui.v1.components.reorderHandle
import org.polyfrost.oneconfig.api.ui.v1.components.reorderItem
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.oneconfig.api.ui.v1.theme.concentric

@Composable
internal fun bodyStyle(size: TextUnit, weight: FontWeight = FontWeight.Normal): TextStyle =
    OneConfigTheme.typography.body.copy(fontSize = size, fontWeight = weight)

internal val CardSpacing = 8.dp
private val EntryHeight = 34.dp
internal val PickerWidth = 380.dp
internal val PickerShape: Shape @Composable get() = OneConfigTheme.current.popupShape
internal val PillShape: Shape @Composable get() = OneConfigTheme.current.checkBoxShape
internal val ControlShape: Shape @Composable get() = OneConfigTheme.current.sideBarNavigationEntryShape
private const val DELETE_CONFIRM_MS = 3000L

/**
 * A column of cards that can be dragged by their handle where cards may differ in height, unlike the
 * fixed-height lists OneConfig provides
 */
@Composable
internal fun <T> ReorderableColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    spacing: Dp = CardSpacing,
    card: @Composable (item: T, handle: Modifier) -> Unit,
) {
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    var draggingUid by remember { mutableStateOf<Any?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }

    val dragIndex = items.indexOfFirst { keyOf(it) == draggingUid }
    fun stride(index: Int): Float = (heights[keyOf(items[index])] ?: 0) + spacingPx

    val targetIndex = if (dragIndex < 0) -1 else {
        var target = dragIndex
        var passed = 0f
        if (dragOffset > 0f) {
            for (j in dragIndex + 1..items.lastIndex) {
                if (dragOffset <= passed + stride(j) / 2f) break
                target = j
                passed += stride(j)
            }
        } else {
            for (j in dragIndex - 1 downTo 0) {
                if (-dragOffset <= passed + stride(j) / 2f) break
                target = j
                passed += stride(j)
            }
        }
        target
    }

    var lastTickIndex by remember { mutableStateOf(-1) }
    LaunchedEffect(targetIndex) {
        if (dragIndex >= 0 && targetIndex != lastTickIndex) {
            lastTickIndex = targetIndex
            playUiSound(UiSound.SliderTick)
        }
    }

    val draggableState: DraggableState = rememberDraggableState { delta ->
        if (dragIndex < 0) return@rememberDraggableState
        val min = -(0 until dragIndex).sumOf { stride(it).toDouble() }.toFloat()
        val max = (dragIndex + 1..items.lastIndex).sumOf { stride(it).toDouble() }.toFloat()
        dragOffset = (dragOffset + delta).coerceIn(min, max)
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEachIndexed { index, item ->
            key(keyOf(item)) {
                val isDragging = index == dragIndex
                val shift = when {
                    dragIndex < 0 || isDragging -> 0f
                    index in (dragIndex + 1)..targetIndex -> -stride(dragIndex)
                    index in targetIndex until dragIndex -> stride(dragIndex)
                    else -> 0f
                }
                // snap rather than animate once a drop lands, as the column has already moved the card
                val animated = remember { Animatable(0f) }
                LaunchedEffect(shift, dragIndex >= 0) {
                    if (dragIndex >= 0) animated.animateTo(shift) else animated.snapTo(0f)
                }
                val offset = when {
                    isDragging -> dragOffset
                    dragIndex >= 0 -> animated.value
                    else -> 0f
                }

                val handle = Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = draggableState,
                    onDragStarted = {
                        lastTickIndex = index
                        draggingUid = keyOf(item)
                        dragOffset = 0f
                    },
                    onDragStopped = {
                        val from = items.indexOfFirst { keyOf(it) == draggingUid }
                        val to = targetIndex
                        draggingUid = null
                        dragOffset = 0f
                        if (from >= 0 && to >= 0 && from != to) onMove(from, to)
                    },
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { heights[keyOf(item)] = it.height }
                        .offset { IntOffset(0, offset.roundToInt()) }
                        .zIndex(if (isDragging) 1f else 0f),
                ) {
                    card(item, handle)
                }
            }
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text,
        color = OneConfigTheme.current.textColor,
        style = bodyStyle(12.sp, FontWeight.Medium),
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    shape: Shape,
    locked: (T) -> Boolean = { false },
    onSelect: (T) -> Unit,
) {
    val segmentShape = shape.concentric(3.dp)
    val theme = OneConfigTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(shape)
            .background(theme.componentBackground, shape)
            .border(1.dp, theme.borderColor, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for ((value, label) in options) {
            val active = value == selected
            val enabled = !locked(value)
            val interaction = rememberInteractionSource()
            val hovered by interaction.collectIsHoveredAsState()
            val background by animateColorAsState(
                when {
                    active -> OneConfigTheme.accent
                    hovered && enabled -> theme.modCardBackground
                    else -> theme.modCardBackground.copy(alpha = 0f)
                }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .alpha(if (enabled) 1f else 0.5f)
                    .clip(segmentShape)
                    .background(background, segmentShape)
                    .hoverable(interaction)
                    .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand).onClick(interaction) { onSelect(value) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (active) theme.accentTextColor else theme.textColor,
                    style = bodyStyle(11.sp, FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun Joiner(word: String) {
    val theme = OneConfigTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f).height(1.dp).background(theme.borderColor))
        Text(word, color = theme.textColorSecondary, style = bodyStyle(10.sp, FontWeight.Medium))
        Box(Modifier.weight(1f).height(1.dp).background(theme.borderColor))
    }
}

/** Start/end rows kept flat in [ranges] as `[start, end, start, end, ...]` */
@Composable
internal fun RangeList(
    owner: Any,
    ranges: FloatArray,
    max: Float,
    addText: String,
    reorderable: Boolean,
    onChange: (FloatArray) -> Unit,
) {
    val theme = OneConfigTheme.current
    val commit by rememberUpdatedState(onChange)
    val pairs = ranges.size / 2

    var nextRowKey by remember(owner) { mutableStateOf(0) }
    val rowKeys = remember(owner) { mutableStateListOf<Int>() }
    while (rowKeys.size < pairs) rowKeys.add(nextRowKey++)
    while (rowKeys.size > pairs) rowKeys.removeAt(rowKeys.lastIndex)

    fun write(values: FloatArray) = commit(values)
    fun set(index: Int, start: Float, end: Float) {
        val copy = ranges.copyOf(pairs * 2)
        copy[index * 2] = start
        copy[index * 2 + 1] = end
        write(copy)
    }

    val reorder = rememberReorderState { from, to ->
        val rows = (0 until pairs).map { ranges[it * 2] to ranges[it * 2 + 1] }.toMutableList()
        rows.add(to, rows.removeAt(from))
        rowKeys.add(to, rowKeys.removeAt(from))
        write(FloatArray(rows.size * 2) { if (it % 2 == 0) rows[it / 2].first else rows[it / 2].second })
    }
    val rowShape = theme.sideBarNavigationEntryShape

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (index in 0 until pairs) {
            val start = ranges[index * 2]
            val end = ranges[index * 2 + 1]
            key(rowKeys[index]) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .reorderItem(reorder, rowKeys[index], index, enabled = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (reorderable) {
                        Icon(
                            "dots-grid",
                            null,
                            modifier = Modifier
                                .size(16.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .reorderHandle(reorder, rowKeys[index]),
                            tint = theme.textColorSecondary,
                        )
                    }
                    NumberField(
                        value = start,
                        onValueChange = { set(index, it, maxOf(it, end)) },
                        modifier = Modifier.weight(1f),
                        range = 0f..max,
                    )
                    Text("-", color = theme.textColorSecondary, style = bodyStyle(13.sp))
                    NumberField(
                        value = end,
                        onValueChange = { set(index, minOf(it, start), it) },
                        modifier = Modifier.weight(1f),
                        range = 0f..max,
                    )
                    HoverIcon("trash") {
                        rowKeys.removeAt(index)
                        write(ranges.filterIndexed { i, _ -> i / 2 != index }.toFloatArray())
                    }
                }
            }
        }
        ActionButton("plus", addText, rowShape) {
            write(ranges.copyOf(pairs * 2) + floatArrayOf(0f, max))
        }
    }
}

@Composable
internal fun Pill(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val theme = OneConfigTheme.current
    val interaction = rememberInteractionSource()
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateColorAsState(
        when {
            selected -> OneConfigTheme.accent
            hovered && enabled -> theme.chipBackground.copy(alpha = 1f).compositeOver(theme.componentBackground)
            else -> theme.chipBackground
        }
    )
    Box(
        modifier = Modifier
            .height(24.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(PillShape)
            .background(background, PillShape)
            .border(1.dp, theme.borderColor, PillShape)
            .hoverable(interaction)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand).onClick(interaction, onClick) else Modifier)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) theme.accentTextColor else theme.textColor, style = bodyStyle(11.sp), maxLines = 1)
    }
}

@Composable
internal fun HoverIcon(icon: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val theme = OneConfigTheme.current
    val interaction = rememberInteractionSource()
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(if (hovered) theme.textColor else theme.textColorSecondary)
    Icon(
        icon,
        null,
        modifier = modifier
            .size(14.dp)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .onClick(interaction, onClick),
        tint = color,
    )
}

@Composable
internal fun ActionButton(
    icon: String,
    label: String,
    shape: Shape,
    modifier: Modifier = Modifier.fillMaxWidth(),
    highlight: Color? = null,
    onClick: () -> Unit,
) {
    val theme = OneConfigTheme.current
    val interaction = rememberInteractionSource()
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(highlight ?: if (hovered) theme.textColor else theme.textColorSecondary)

    Row(
        modifier = modifier
            .height(EntryHeight)
            .clip(shape)
            .border(1.dp, highlight ?: theme.borderColor, shape)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .onClick(interaction, onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, modifier = Modifier.size(14.dp), tint = color)
        Text(label, color = color, style = bodyStyle(12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DeleteButton(shape: Shape, modifier: Modifier, onDelete: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(DELETE_CONFIRM_MS)
            armed = false
        }
    }
    ActionButton(
        icon = "trash",
        label = if (armed) "Confirm" else "Delete",
        shape = shape,
        modifier = modifier,
        highlight = if (armed) Color(0xFFFF5555) else null,
    ) {
        if (armed) onDelete() else armed = true
    }
}

@Composable
internal fun <T> MenuButton(
    icon: String,
    label: String,
    shape: Shape,
    sections: List<Pair<String?, List<Pair<T, String>>>>,
    compact: Boolean = false,
    onPick: (T) -> Unit,
) {
    val theme = OneConfigTheme.current
    var open by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    Box(Modifier.fillMaxWidth().onSizeChanged { widthPx = it.width }) {
        if (compact) Pill(label, selected = open) { open = !open }
        else ActionButton(icon, label, shape) { open = !open }

        DropdownMenu(
            expanded = open,
            onDismiss = { open = false },
            modifier = Modifier.width(with(density) { widthPx.toDp() }),
        ) {
            val menuShape = theme.sideBarNavigationEntryShape
            val itemShape = menuShape.concentric(4.dp)
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .clip(menuShape)
                    .background(theme.componentBackground, menuShape)
                    .border(1.dp, theme.borderColor, menuShape),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 280.dp)
                        .fadingEdges(scrollState, theme.componentBackground)
                        .verticalScroll(scrollState)
                        .padding(4.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for ((section, entries) in sections) {
                        if (section != null && sections.size > 1) {
                            Text(
                                section,
                                color = theme.textColorSecondary,
                                style = bodyStyle(10.sp, FontWeight.Medium),
                                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }
                        for ((value, entryLabel) in entries) {
                            val interaction = rememberInteractionSource()
                            val hovered by interaction.collectIsHoveredAsState()
                            val background by animateColorAsState(
                                if (hovered) theme.modCardBackground else theme.modCardBackground.copy(alpha = 0f)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(background, itemShape)
                                    .hoverable(interaction)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .onClick(interaction) {
                                        open = false
                                        onPick(value)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(entryLabel, color = theme.textColor, style = bodyStyle(12.sp), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
