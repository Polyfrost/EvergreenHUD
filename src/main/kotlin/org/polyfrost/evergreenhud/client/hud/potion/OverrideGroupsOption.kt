@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.potion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.function.Predicate
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.config.v1.annotations.Option
import org.polyfrost.oneconfig.api.config.v1.collect.impl.OneConfigCollector
import org.polyfrost.oneconfig.api.ui.v1.catalog.EffectIcon
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.Checkbox
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.PropertyOption
import org.polyfrost.oneconfig.api.ui.v1.components.ProvideOptionWidth
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.currentOptionWidth
import org.polyfrost.oneconfig.api.ui.v1.components.onClick
import org.polyfrost.oneconfig.api.ui.v1.components.rememberInteractionSource
import org.polyfrost.oneconfig.api.ui.v1.keybind.trackTextInputFocus
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.oneconfig.api.ui.v1.theme.concentric

const val OVERRIDE_GROUPS_MODEL = "overrideGroupsModel"
const val OVERRIDE_GROUPS_INHERIT = "overrideGroupsInherit"

/** Sets a newly overridden option to the value it had before being overridden */
fun interface InheritOption {
    fun inherit(settings: EffectComponentSettings, field: String)
}

private val INHERIT_DEFAULTS = InheritOption { settings, field -> settings.copyField(field, EffectComponentSettings.DEFAULTS) }

@Option(display = OverrideGroupsVisualizer::class)
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class OverrideGroupsOption(
    val title: String = "",
    val description: String = "",
    val category: String = "General",
    val subcategory: String = "General",
    val fullWidth: Boolean = true,
)

private val ContainerPadding = 8.dp
private val SummaryChipShape: Shape @Composable get() = PillShape.concentric(2.dp)
private const val SUMMARY_ICONS = 4

class OverrideGroupsVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        val model = prop.getMetadata<OverrideGroupsModel>(OVERRIDE_GROUPS_MODEL) ?: return
        val inherit = prop.getMetadata<InheritOption>(OVERRIDE_GROUPS_INHERIT) ?: INHERIT_DEFAULTS
        (prop.get() as? String)?.let(model::sync)

        val theme = OneConfigTheme.current
        val containerShape = theme.modCardShape
        val groups = remember(model.revision) { model.groups.toList() }
        var expanded by remember(model) { mutableStateOf<Int?>(null) }

        Column(
            modifier = Modifier
                .width(currentOptionWidth)
                .clip(containerShape)
                .background(theme.componentBackground, containerShape)
                .border(1.dp, theme.borderColor, containerShape)
                .padding(ContainerPadding),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            ReorderableColumn(
                items = groups,
                keyOf = { it.uid },
                onMove = { from, to ->
                    model.groups.add(to, model.groups.removeAt(from))
                    model.changed()
                },
            ) { group, handle ->
                GroupCard(
                    group = group,
                    model = model,
                    inherit = inherit,
                    expanded = expanded == group.uid,
                    onToggleExpanded = { expanded = if (expanded == group.uid) null else group.uid },
                    onDuplicate = {
                        val copy = group.copy(name = uniqueName(model.groups, "${group.name} Copy"))
                        model.groups.add(model.groups.indexOf(group) + 1, copy)
                        model.changed()
                        expanded = copy.uid
                    },
                    onDelete = {
                        model.groups.remove(group)
                        model.changed()
                    },
                    dragHandle = handle,
                )
            }

            ActionButton("plus", "New override group", containerShape.concentric(ContainerPadding)) {
                val group = OverrideGroup(name = uniqueName(model.groups, "Group ${model.groups.size + 1}"))
                model.groups.add(group)
                model.changed()
                expanded = group.uid
            }
        }
    }
}

private fun uniqueName(groups: List<OverrideGroup>, base: String): String {
    val taken = groups.mapTo(HashSet()) { it.name }
    if (base !in taken) return base
    var i = 2
    while ("$base $i" in taken) i++
    return "$base $i"
}

@Composable
private fun GroupCard(
    group: OverrideGroup,
    model: OverrideGroupsModel,
    inherit: InheritOption,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    dragHandle: Modifier,
) {
    val theme = OneConfigTheme.current
    val shape = theme.modCardShape.concentric(ContainerPadding)
    val headerInteraction = rememberInteractionSource()
    val hovered by headerInteraction.collectIsHoveredAsState()
    val contentColor by animateColorAsState(if (hovered || expanded) theme.textColor else theme.textColorSecondary)
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 90f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.modCardBackground, shape)
            .border(1.dp, if (expanded) OneConfigTheme.accent.copy(alpha = 0.6f) else theme.borderColor, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .hoverable(headerInteraction)
                .pointerHoverIcon(PointerIcon.Hand)
                .onClick(headerInteraction, onToggleExpanded)
                .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                "dots-grid",
                null,
                modifier = dragHandle.size(16.dp).pointerHoverIcon(PointerIcon.Hand),
                tint = contentColor,
            )
            Checkbox(group.enabled, onCheckedChange = {
                group.enabled = it
                model.changed()
            })
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    group.name.ifBlank { "Unnamed group" },
                    color = if (group.enabled) theme.textColor else theme.textColorSecondary,
                    style = bodyStyle(13.sp, FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GroupSummary(group)
            }
            Icon("up", null, modifier = Modifier.size(10.dp).rotate(chevronRotation), tint = contentColor)
        }

        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            GroupBody(group, model, inherit, onDuplicate, onDelete)
        }
    }
}

@Composable
private fun GroupSummary(group: OverrideGroup) {
    val theme = OneConfigTheme.current
    val rules = group.rules.filter { it.isActive }
    if (rules.isEmpty()) {
        Text("No rules yet", color = theme.textColorSecondary, style = bodyStyle(11.sp), maxLines = 1)
        return
    }

    @Composable
    fun Words(text: String) = Text(
        text,
        color = theme.textColorSecondary,
        style = bodyStyle(11.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )

    @Composable
    fun Conditions(conditions: List<OverrideCondition>) = conditions.forEachIndexed { i, condition ->
        if (i > 0) Words("and")
        if (condition.type == OverrideCondition.Type.EFFECT) {
            if (condition.negated) Words("not")
            for (id in condition.values.take(SUMMARY_ICONS)) EffectIcon(id, Modifier.size(14.dp))
            if (condition.values.size > SUMMARY_ICONS) Words("+${condition.values.size - SUMMARY_ICONS}")
        } else if (condition.type == OverrideCondition.Type.ITEMS) {
            val entries = condition.items.entries
            val required = condition.items.effectiveRequired
            Words((if (condition.negated) "no " else "") + condition.items.location.title.lowercase() + ":" + if (required > 1) " $required of" else "")
            for (entry in entries.take(SUMMARY_ICONS)) ItemKeyIcon(entry.key, Modifier.size(14.dp))
            if (entries.size > SUMMARY_ICONS) Words("+${entries.size - SUMMARY_ICONS}")
        } else {
            Words(describe(condition))
        }
    }

    @Composable
    fun Rule(rule: OverrideRule) {
        val conditions = rule.conditions.filter { it.isActive }
        Conditions(conditions)
        rule.anyOf.filter { it.isActive }.forEachIndexed { i, block ->
            if (i > 0 || conditions.isNotEmpty()) Words("and")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Words("(")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    block.alternatives.filter { it.isActive }.forEachIndexed { j, alternative ->
                        if (j > 0) Words("or")
                        Rule(alternative)
                    }
                }
                Words(")")
            }
        }
    }

    val chipped = rules.size > 1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (group.match == Match.NONE) Words("None of:")
        rules.forEachIndexed { index, rule ->
            if (index > 0) Words("or")
            Row(
                modifier = if (!chipped) Modifier else Modifier
                    .clip(SummaryChipShape)
                    .background(theme.chipBackground, SummaryChipShape)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Rule(rule)
            }
        }
    }
}

private fun describe(condition: OverrideCondition): String {
    if (condition.type == OverrideCondition.Type.DURATION) {
        if (!condition.isFinite) return "Permanent"
        val ranges = rangeLabels(condition.ranges).joinToString("/") { "${it}s" }
        return when {
            ranges.isEmpty() -> "Finite"
            condition.negated -> "outside $ranges"
            else -> ranges
        }
    }
    val labels = when (condition.type) {
        OverrideCondition.Type.EFFECT -> condition.values.map { EffectCatalog.byId[it]?.title ?: it }
        OverrideCondition.Type.AMPLIFIER -> rangeLabels(condition.ranges).map { "amplifier $it" }
        OverrideCondition.Type.ELAPSED -> rangeLabels(condition.ranges).map { "${it}s elapsed" }
        OverrideCondition.Type.STARTED_AT -> rangeLabels(condition.ranges).map { "started at ${it}s" }
        OverrideCondition.Type.PERCENT_LEFT -> rangeLabels(condition.ranges).map { "$it% left" }
        else -> condition.values.map { value -> choicesFor(condition.type).firstOrNull { it.first == value }?.second ?: value }
    }
    val text = labels.joinToString("/")
    return if (condition.negated) "not $text" else text
}

@Composable
private fun GroupBody(
    group: OverrideGroup,
    model: OverrideGroupsModel,
    inherit: InheritOption,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val theme = OneConfigTheme.current
    val innerShape = ControlShape

    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NameField(group.name, innerShape) {
            group.name = it
            model.changed()
        }

        SectionLabel("Applies when")
        Segmented(
            options = Match.entries.map { it to it.title },
            selected = group.match,
            shape = innerShape,
        ) {
            group.match = it
            model.changed()
        }

        group.rules.forEachIndexed { index, rule ->
            key(rule.uid) {
                if (index > 0) Joiner("or")
                RuleCard(
                    index = index,
                    rule = rule,
                    shape = innerShape,
                    onChange = model::changed,
                    onRemove = {
                        group.rules.remove(rule)
                        model.changed()
                    },
                )
            }
        }

        MenuButton(
            icon = "plus",
            label = "Add rule",
            shape = innerShape,
            sections = listOf(null to CONDITION_TYPES),
        ) { type ->
            group.rules += OverrideRule(listOf(OverrideCondition(type)))
            model.changed()
        }

        SectionLabel("Overridden options")
        OverriddenOptions(group, model, inherit, innerShape)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("copy", "Duplicate", innerShape, Modifier.weight(1f), onClick = onDuplicate)
            DeleteButton(innerShape, Modifier.weight(1f), onDelete)
        }
    }
}

@Composable
private fun NameField(value: String, shape: Shape, onChange: (String) -> Unit) {
    val theme = OneConfigTheme.current
    val interaction = rememberInteractionSource()
    val focused by interaction.collectIsFocusedAsState()

    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = theme.textColor, fontSize = 12.sp, fontFamily = theme.fontFamily),
        cursorBrush = SolidColor(theme.textColor),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().trackTextInputFocus(),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .clip(shape)
                    .background(theme.componentBackground, shape)
                    .border(1.dp, if (focused) OneConfigTheme.accent else theme.borderColor, shape)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) Text("Group name", color = theme.textColorSecondary, style = bodyStyle(12.sp))
                    inner()
                }
            }
        },
    )
}

@Composable
private fun RuleCard(index: Int, rule: OverrideRule, shape: Shape, onChange: () -> Unit, onRemove: () -> Unit) {
    val theme = OneConfigTheme.current
    val removeIfEmpty = { if (rule.conditions.isEmpty() && rule.anyOf.isEmpty()) onRemove() else onChange() }

    ConditionsCard(shape, active = rule.isActive) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Rule ${index + 1}",
                modifier = Modifier.weight(1f),
                color = theme.textColorSecondary,
                style = bodyStyle(11.sp, FontWeight.Medium),
            )
            HoverIcon("trash", onClick = onRemove)
        }

        RuleConditions(rule, emptyList(), shape, onChange, onEmpty = removeIfEmpty)

        rule.anyOf.forEachIndexed { i, block ->
            key(block.uid) {
                if (i > 0 || rule.conditions.isNotEmpty()) Joiner("and")
                AnyOfCard(rule, block, shape, onChange) {
                    rule.anyOf.remove(block)
                    removeIfEmpty()
                }
            }
        }

        AddCondition(rule, emptyList(), shape, onChange)

        val blockAlongside = rule.conditions + rule.anyOf.flatMap { it.conditions }
        val blockTypes = CONDITION_TYPES.filter { OverrideRule().canAdd(it.first, blockAlongside) }
        if (blockTypes.isNotEmpty()) {
            MenuButton("plus", "+ Any of", shape, listOf(null to blockTypes), compact = true) { type ->
                rule.anyOf += AnyOf(listOf(OverrideRule().also { it.add(type, blockAlongside) }))
                onChange()
            }
        }
    }
}

@Composable
private fun AnyOfCard(rule: OverrideRule, block: AnyOf, shape: Shape, onChange: () -> Unit, onRemove: () -> Unit) {
    val theme = OneConfigTheme.current
    val alongside = rule.alongside(block)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.modCardBackground, shape)
            .border(1.dp, theme.borderColor, shape)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Any of", modifier = Modifier.weight(1f), color = theme.textColorSecondary, style = bodyStyle(11.sp, FontWeight.Medium))
            HoverIcon("trash", onClick = onRemove)
        }

        block.alternatives.forEachIndexed { i, alternative ->
            key(alternative.uid) {
                if (i > 0) Joiner("or")
                RuleConditions(alternative, alongside, shape, onChange, onEmpty = {
                    block.alternatives.remove(alternative)
                    if (block.alternatives.isEmpty()) onRemove() else onChange()
                })
                AddCondition(alternative, alongside, shape, onChange, compactLabel = "+ And")
            }
        }

        val types = CONDITION_TYPES.filter { OverrideRule().canAdd(it.first, alongside) }
        if (types.isNotEmpty()) {
            MenuButton("plus", "+ Or", shape, listOf(null to types), compact = true) { type ->
                block.alternatives += OverrideRule().also { it.add(type, alongside) }
                onChange()
            }
        }
    }
}

@Composable
private fun ConditionsCard(shape: Shape, active: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val theme = OneConfigTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.componentBackground, shape)
            .border(1.dp, if (active) theme.borderColor else theme.borderColor.copy(alpha = 0.4f), shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

internal fun rangeLabels(ranges: FloatArray): List<String> {
    fun format(value: Float) = if (value % 1f == 0f) value.toInt().toString() else value.toString()
    return (0 until ranges.size / 2).map {
        val start = ranges[it * 2]
        val end = ranges[it * 2 + 1]
        when {
            start == end -> format(start)
            start == 0f -> "<${format(end)}"
            else -> "${format(start)}-${format(end)}"
        }
    }
}

@Composable
private fun OverriddenOptions(group: OverrideGroup, model: OverrideGroupsModel, inherit: InheritOption, shape: Shape) {
    val theme = OneConfigTheme.current
    val props = remember(group.uid) { optionProperties(group.settings, model) }
    val settings = group.settings
    val chosen = remember(model.revision, props) { settings.overriddenOptions.filter { it in props } }

    for (field in chosen) {
        key(field) {
            OptionEntry(props.getValue(field), shape) {
                settings.copyField(field, EffectComponentSettings.DEFAULTS)
                settings.overriddenOptions = settings.overriddenOptions.filter { it != field }.toTypedArray()
                model.changed()
            }
        }
    }

    val remaining = props.keys.filter { it !in chosen }
    if (remaining.isNotEmpty()) {
        val sections = remaining
            .groupBy { props.getValue(it).getMetadata<String>("subcategory") }
            .map { (section, fields) -> section to fields.map { it to (props.getValue(it).title?.toString() ?: it) } }
        MenuButton(icon = "plus", label = "Add option", shape = shape, sections = sections) { field ->
            inherit.inherit(settings, field)
            settings.overriddenOptions = EffectComponentSettings.OPTION_FIELDS
                .filter { it in settings.overriddenOptions || it == field }
                .toTypedArray()
            model.changed()
        }
    }
}

private fun optionProperties(settings: EffectComponentSettings, model: OverrideGroupsModel): Map<String, Property<*>> {
    val tree = Tree.tree("overrideGroup")
    OneConfigCollector().handle(tree, settings, 0)
    return EffectComponentSettings.OPTION_FIELDS.mapNotNull { field ->
        val prop = tree.getProp(field) ?: return@mapNotNull null
        Property.recast<Any?>(prop).addCallback(Predicate { model.changed(); false })
        field to prop
    }.toMap()
}

@Composable
private fun OptionEntry(prop: Property<*>, shape: Shape, onRemove: () -> Unit) {
    val theme = OneConfigTheme.current
    val inline = prop.get() is Boolean

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.componentBackground, shape)
            .border(1.dp, theme.borderColor, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                (prop.title ?: prop.id).toString(),
                modifier = Modifier.weight(1f),
                color = theme.textColor,
                style = bodyStyle(12.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (inline) PropertyOption(prop)
            HoverIcon("trash", onClick = onRemove)
        }
        if (!inline) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                ProvideOptionWidth(maxWidth) {
                    PropertyOption(prop)
                }
            }
        }
    }
}
