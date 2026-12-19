@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.potion

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.oneconfig.api.ui.v1.catalog.EffectIcon
import org.polyfrost.oneconfig.api.ui.v1.catalog.rememberEffectCatalog
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.DropdownMenu
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TilePicker
import org.polyfrost.oneconfig.api.ui.v1.components.Tooltip
import org.polyfrost.oneconfig.api.ui.v1.components.onClick
import org.polyfrost.oneconfig.api.ui.v1.components.rememberInteractionSource
import org.polyfrost.oneconfig.api.ui.v1.components.toggleEntry
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme

private val EffectTileSize = 30.dp

internal val CATEGORY_CHOICES = buildList {
    add(CATEGORY_BENEFICIAL to "Beneficial")
    //? if > 1.8.9
    add(CATEGORY_NEUTRAL to "Neutral")
    add(CATEGORY_HARMFUL to "Harmful")
}

private val AMBIENT_CHOICES = listOf(AMBIENT to "Ambient", NON_AMBIENT to "Non-ambient")

private val DURATION_CHOICES = listOf(PERMANENT to "Permanent", FINITE to "Finite")

internal fun choicesFor(type: OverrideCondition.Type): List<Pair<String, String>> = when (type) {
    OverrideCondition.Type.EFFECT -> emptyList()
    OverrideCondition.Type.CATEGORY -> CATEGORY_CHOICES
    OverrideCondition.Type.AMBIENT -> AMBIENT_CHOICES
    OverrideCondition.Type.DURATION -> DURATION_CHOICES
    OverrideCondition.Type.AMPLIFIER, OverrideCondition.Type.ELAPSED, OverrideCondition.Type.STARTED_AT, OverrideCondition.Type.PERCENT_LEFT,
    OverrideCondition.Type.ITEMS -> emptyList()
}

internal val CONDITION_TYPES = OverrideCondition.Type.entries.map { it to it.title }

/** [onEmpty] runs instead of the change callback once the last condition is removed */
@Composable
internal fun RuleConditions(
    rule: OverrideRule,
    alongside: List<OverrideCondition>,
    shape: Shape,
    onChange: () -> Unit,
    onEmpty: () -> Unit,
) {
    rule.conditions.forEachIndexed { i, condition ->
        key(System.identityHashCode(condition)) {
            if (i > 0) Joiner("and")
            ConditionSection(
                condition = condition,
                shape = shape,
                negationLocked = condition.type == OverrideCondition.Type.EFFECT && rule.locksEffectNegation(alongside),
                permanentLocked = condition.type == OverrideCondition.Type.DURATION && rule.locksFinite(alongside),
                onChange = onChange,
                onRemove = {
                    rule.conditions.remove(condition)
                    if (rule.conditions.isEmpty()) onEmpty() else onChange()
                },
            )
        }
    }

}

@Composable
internal fun AddCondition(
    rule: OverrideRule,
    alongside: List<OverrideCondition>,
    shape: Shape,
    onChange: () -> Unit,
    compactLabel: String? = null,
) {
    val addable = CONDITION_TYPES.filter { rule.canAdd(it.first, alongside) }
    if (addable.isEmpty()) return
    MenuButton("plus", compactLabel ?: "Add condition", shape, listOf(null to addable), compact = compactLabel != null) { type ->
        rule.add(type, alongside)
        onChange()
    }
}

@Composable
internal fun ConditionSection(
    condition: OverrideCondition,
    shape: Shape,
    negationLocked: Boolean,
    permanentLocked: Boolean,
    onChange: () -> Unit,
    onRemove: () -> Unit,
) {
    val theme = OneConfigTheme.current
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(condition.type.title, color = theme.textColor, style = bodyStyle(12.sp, FontWeight.Medium))
            if (condition.type.choices == null) {
                Pill(if (condition.negated) "is not" else "is", selected = condition.negated, enabled = !negationLocked) {
                    condition.negated = !condition.negated
                    onChange()
                }
            }
            Box(Modifier.weight(1f))
            HoverIcon("trash", onClick = onRemove)
        }

        when (condition.type) {
            OverrideCondition.Type.EFFECT -> EffectValues(condition, onChange)
            OverrideCondition.Type.CATEGORY -> ChoiceValues(condition, CATEGORY_CHOICES, onChange)
            OverrideCondition.Type.AMBIENT -> Segmented(AMBIENT_CHOICES, condition.values.firstOrNull() ?: AMBIENT, shape) {
                condition.values = listOf(it)
                onChange()
            }
            OverrideCondition.Type.DURATION -> {
                Segmented(DURATION_CHOICES, condition.values.firstOrNull() ?: PERMANENT, shape, locked = { it == PERMANENT && permanentLocked }) {
                    condition.values = listOf(it)
                    if (it == PERMANENT) {
                        condition.ranges = floatArrayOf()
                        condition.negated = false
                    }
                    onChange()
                }
                if (condition.isFinite) {
                    if (condition.ranges.isNotEmpty()) {
                        Segmented(listOf(false to "Within", true to "Outside"), condition.negated, shape) {
                            condition.negated = it
                            onChange()
                        }
                    }
                    RangeList(condition, condition.ranges, MAX_DURATION_SECONDS, "Add time range", reorderable = false) {
                        condition.ranges = it
                        onChange()
                    }
                }
            }
            OverrideCondition.Type.AMPLIFIER -> RangeList(condition, condition.ranges, MAX_AMPLIFIER, "Add amplifier range", reorderable = false) {
                condition.ranges = it
                onChange()
            }
            OverrideCondition.Type.ELAPSED, OverrideCondition.Type.STARTED_AT -> RangeList(condition, condition.ranges, MAX_DURATION_SECONDS, "Add time range", reorderable = false) {
                condition.ranges = it
                onChange()
            }
            OverrideCondition.Type.ITEMS -> ItemValues(condition, shape, onChange)
            OverrideCondition.Type.PERCENT_LEFT -> RangeList(condition, condition.ranges, 100f, "Add percent range", reorderable = false) {
                condition.ranges = it
                onChange()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceValues(condition: OverrideCondition, choices: List<Pair<String, String>>, onChange: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((value, label) in choices) {
            Pill(label, selected = value in condition.values) {
                condition.values = if (value in condition.values) condition.values - value
                else choices.map { it.first }.filter { it in condition.values || it == value }
                onChange()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EffectValues(condition: OverrideCondition, onChange: () -> Unit) {
    val theme = OneConfigTheme.current
    var picking by remember { mutableStateOf(false) }
    val catalog = rememberEffectCatalog()

    Box(Modifier.fillMaxWidth()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (id in condition.values) {
                key(id) {
                    EffectTile(id) {
                        condition.values = condition.values - id
                        onChange()
                    }
                }
            }

            val interaction = rememberInteractionSource()
            val hovered by interaction.collectIsHoveredAsState()
            val color by animateColorAsState(if (hovered || picking) theme.textColor else theme.textColorSecondary)
            Box(
                modifier = Modifier
                    .size(EffectTileSize)
                    .clip(PillShape)
                    .border(1.dp, theme.borderColor, PillShape)
                    .hoverable(interaction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .onClick(interaction) { picking = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon("plus", null, modifier = Modifier.size(14.dp), tint = color)
            }
        }

        DropdownMenu(
            expanded = picking,
            onDismiss = { picking = false },
            modifier = Modifier.width(PickerWidth),
        ) {
            TilePicker(
                entries = catalog,
                selected = condition.values,
                modifier = Modifier
                    .clip(PickerShape)
                    .background(theme.popupBackground, PickerShape)
                    .border(1.dp, theme.borderColor, PickerShape)
                    .padding(vertical = 12.dp),
                onToggle = { id ->
                    condition.values = toggleEntry(condition.values, id, maxEntries = 0)
                    onChange()
                },
                icon = { effect, modifier, alpha -> EffectIcon(effect.id, modifier, alpha) },
                onClose = { picking = false },
                titleKey = "Effects",
                searchPlaceholderKey = "Search effects",
                emptyKey = "No effects found",
            )
        }
    }
}

/** A picked effect where hovering shows it can be clicked away */
@Composable
private fun EffectTile(id: String, onRemove: () -> Unit) {
    val theme = OneConfigTheme.current
    val interaction = rememberInteractionSource()
    val hovered by interaction.collectIsHoveredAsState()
    val border by animateColorAsState(if (hovered) Color(0xFFFF5555) else theme.borderColor)
    val title = EffectCatalog.byId[id]?.title ?: id

    Tooltip(
        text = { Text("$title (click to remove)", color = theme.textColor, style = bodyStyle(11.sp)) },
        modifier = Modifier,
        anchor = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .size(EffectTileSize)
                .clip(PillShape)
                .background(theme.modCardBackground, PillShape)
                .border(1.dp, border, PillShape)
                .hoverable(interaction)
                .pointerHoverIcon(PointerIcon.Hand)
                .onClick(interaction, onRemove)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            EffectIcon(id, Modifier.fillMaxSize(), alpha = if (hovered) 0.5f else 1f)
            if (hovered) Icon("close", null, modifier = Modifier.size(12.dp), tint = theme.textColor)
        }
    }
}
