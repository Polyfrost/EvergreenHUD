@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.config.v1.annotations.Option
import org.polyfrost.oneconfig.api.config.v1.collect.impl.OneConfigCollector
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.ProvideOptionWidth
import org.polyfrost.oneconfig.api.ui.v1.components.PropertyOption
import org.polyfrost.oneconfig.api.ui.v1.components.currentOptionWidthOrNull
import org.polyfrost.oneconfig.api.ui.v1.components.onClick
import org.polyfrost.oneconfig.api.ui.v1.components.rememberInteractionSource
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindMetadata
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.oneconfig.api.ui.v1.theme.concentric
import java.util.function.Predicate

const val KEY_GRID_MODEL = "keyGridModel"

@Option(display = KeyGridVisualizer::class)
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class KeyGridOption(
    val title: String = "",
    val description: String = "",
    val category: String = "General",
    val subcategory: String = "General",
    val fullWidth: Boolean = true,
)

private val ContainerPadding = 8.dp
private val ResetColor = Color(0xFFFF5555)

private val PRESET_SECTIONS: List<Pair<String?, List<Pair<KeyPreset, String>>>> = listOf(
    "Movement" to listOf(KeyPreset.FORWARD, KeyPreset.LEFT, KeyPreset.BACK, KeyPreset.RIGHT).map { it to it.title },
    "Mouse" to listOf(KeyPreset.ATTACK, KeyPreset.USE).map { it to it.title },
    "Other" to listOf(KeyPreset.JUMP, KeyPreset.SPRINT, KeyPreset.SNEAK, KeyPreset.EMPTY).map { it to it.title },
    "Custom" to listOf(KeyPreset.CUSTOM to "Custom key"),
)

private val ALIGN_CHOICES = RowAlign.entries.map { it to it.name.lowercase().replaceFirstChar(Char::uppercase) }

private fun GridKey.displayName(): String = label.ifBlank { preset.title }

class KeyGridVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        val model = prop.getMetadata<KeyGridModel>(KEY_GRID_MODEL) ?: return
        (prop.get() as? String)?.let(model::sync)

        val theme = OneConfigTheme.current
        val containerShape = theme.modCardShape
        val innerShape = containerShape.concentric(ContainerPadding)
        val revision = model.revision
        val rows = remember(revision) { model.rows.toList() }
        var expanded by remember(model) { mutableStateOf<Int?>(null) }

        Column(
            modifier = Modifier
                .width(currentOptionWidthOrNull ?: 360.dp)
                .clip(containerShape)
                .background(theme.componentBackground, containerShape)
                .border(1.dp, theme.borderColor, containerShape)
                .padding(ContainerPadding),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            ReorderableColumn(
                items = rows,
                keyOf = { it.uid },
                onMove = { from, to ->
                    model.rows.add(to, model.rows.removeAt(from))
                    model.changed()
                },
            ) { row, handle ->
                RowCard(
                    row = row,
                    index = rows.indexOf(row),
                    model = model,
                    revision = revision,
                    expanded = expanded == row.uid,
                    onToggleExpanded = { expanded = if (expanded == row.uid) null else row.uid },
                    onDuplicate = {
                        val copy = row.copy()
                        model.rows.add(model.rows.indexOf(row) + 1, copy)
                        model.changed()
                        expanded = copy.uid
                    },
                    onDelete = {
                        model.rows.remove(row)
                        model.changed()
                    },
                    dragHandle = handle,
                )
            }

            MenuButton(
                icon = "plus",
                label = "Add row",
                shape = innerShape,
                sections = listOf(null to RowTemplate.entries.map { it to it.title }),
            ) { template ->
                val built = template.build()
                model.rows.addAll(built)
                model.changed()
                expanded = built.firstOrNull()?.uid
            }

            ResetButton(innerShape) { model.replace(KeyGridCodec.defaultRows()) }
        }
    }
}

@Composable
private fun ResetButton(shape: Shape, onReset: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(DELETE_CONFIRM_MS)
            armed = false
        }
    }
    ActionButton(
        icon = "trash",
        label = if (armed) "Confirm reset" else "Reset layout",
        shape = shape,
        highlight = if (armed) ResetColor else null,
    ) {
        if (armed) {
            armed = false
            onReset()
        } else {
            armed = true
        }
    }
}

@Composable
private fun RowCard(
    row: GridRow,
    index: Int,
    model: KeyGridModel,
    revision: Int,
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
            Icon("dots-grid", modifier = dragHandle.size(16.dp).pointerHoverIcon(PointerIcon.Hand), color = contentColor)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "Row ${index + 1}",
                    color = theme.textColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    if (row.keys.isEmpty()) "No keys yet" else row.keys.joinToString(", ") { it.displayName() },
                    color = theme.textColorSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon("up", modifier = Modifier.size(10.dp).rotate(chevronRotation), color = contentColor)
        }

        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            RowBody(row, model, revision, onDuplicate, onDelete)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RowBody(row: GridRow, model: KeyGridModel, revision: Int, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    val innerShape = ControlShape
    var selected by remember(row.uid) { mutableStateOf(row.keys.firstOrNull()?.uid) }
    val selectedKey = row.keys.firstOrNull { it.uid == selected }

    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Segmented(options = ALIGN_CHOICES, selected = row.align, shape = innerShape) {
            row.align = it
            model.changed()
        }

        val rowProps = remember(row.uid) { collectProperties(row, ROW_FIELDS, model) }
        for ((id, prop) in rowProps) {
            if (id == "width" && !row.static) continue
            key(id) { OptionEntry(prop, revision) }
        }

        if (row.keys.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (key in row.keys) {
                    key(key.uid) {
                        Pill(key.displayName(), selected = key.uid == selected) { selected = key.uid }
                    }
                }
            }
        }

        MenuButton(icon = "plus", label = "Key", shape = innerShape, sections = PRESET_SECTIONS) { preset ->
            val added = GridKey.defaultFor(preset)
            row.keys.add(added)
            selected = added.uid
            model.changed()
        }

        if (selectedKey != null) {
            key(selectedKey.uid) {
                KeyEditor(
                    key = selectedKey,
                    row = row,
                    model = model,
                    revision = revision,
                    shape = innerShape,
                    onRemoved = { selected = row.keys.firstOrNull()?.uid },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("copy", "Duplicate row", innerShape, Modifier.weight(1f), onClick = onDuplicate)
            DeleteButton(innerShape, Modifier.weight(1f), onDelete)
        }
    }
}

@Composable
private fun KeyEditor(
    key: GridKey,
    row: GridRow,
    model: KeyGridModel,
    revision: Int,
    shape: Shape,
    onRemoved: () -> Unit,
) {
    val theme = OneConfigTheme.current
    val props = remember(key.uid, key.preset) { keyProperties(key, model) }
    val index = row.keys.indexOf(key)
    val editorShape = shape.concentric(8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.componentBackground, shape)
            .border(1.dp, theme.borderColor, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MenuButton(icon = "plus", label = key.preset.title, shape = editorShape, sections = PRESET_SECTIONS) { preset ->
            key.preset = preset
            model.changed()
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Move left", selected = false, enabled = index > 0) {
                row.keys.add(index - 1, row.keys.removeAt(index))
                model.changed()
            }
            Pill("Move right", selected = false, enabled = index in 0 until row.keys.lastIndex) {
                row.keys.add(index + 1, row.keys.removeAt(index))
                model.changed()
            }
        }

        for ((id, prop) in props) {
            key(id) { OptionEntry(prop, revision) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("copy", "Duplicate", editorShape, Modifier.weight(1f)) {
                val copy = key.copy()
                row.keys.add(index + 1, copy)
                model.changed()
            }
            DeleteButton(editorShape, Modifier.weight(1f)) {
                row.keys.remove(key)
                model.changed()
                onRemoved()
            }
        }
    }
}

/** The options of one key, with the bind only for custom keys as presets follow the game's own, and spacers only sized */
private fun keyProperties(key: GridKey, model: KeyGridModel): Map<String, Property<*>> {
    val ids = when (key.preset) {
        KeyPreset.CUSTOM -> KEY_FIELDS
        KeyPreset.EMPTY -> SPACER_FIELDS
        else -> KEY_FIELDS - "bind"
    }
    return collectProperties(key, ids, model)
}

private fun collectProperties(target: Any, ids: List<String>, model: KeyGridModel): Map<String, Property<*>> {
    val tree = Tree.tree("x")
    OneConfigCollector().handle(tree, target, 0)
    if (target is GridKey) {
        tree.getProp("bind")?.addMetadata(KeybindMetadata.NO_MIRROR, true)
        KeybindManager.unregister(target.bind)
    }
    return ids.mapNotNull { id ->
        val prop = tree.getProp(id) ?: return@mapNotNull null
        Property.recast<Any?>(prop).addCallback(Predicate { model.changed(); false })
        id to prop
    }.toMap()
}

private val KEY_FIELDS = listOf("bind", "label", "width", "height", "fill", "bar", "cps")
private val SPACER_FIELDS = listOf("width", "height", "fill")
private val ROW_FIELDS = listOf("static", "width")

/** Width the number box beside a slider takes, with the gap before it */
private val SliderInputWidth = 87.dp + 16.dp

@Composable
private fun OptionEntry(prop: Property<*>, @Suppress("UNUSED_PARAMETER") revision: Int) {
    val theme = OneConfigTheme.current
    val inline = prop.get() is Boolean
    val slider = prop.get() is Number

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                prop.title ?: prop.id,
                modifier = Modifier.weight(1f),
                color = theme.textColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (inline) PropertyOption(prop)
        }
        if (!inline) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                ProvideOptionWidth(if (slider) maxWidth - SliderInputWidth else maxWidth) {
                    PropertyOption(prop)
                }
            }
        }
    }
}
