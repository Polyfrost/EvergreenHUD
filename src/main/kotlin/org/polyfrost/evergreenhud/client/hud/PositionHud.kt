@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import net.minecraft.world.level.Level
import org.polyfrost.evergreenhud.client.utils.Facing
import org.polyfrost.evergreenhud.client.utils.GenericNumberHud
import org.polyfrost.evergreenhud.client.utils.cameraYaw
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.annotations.Checkbox
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.HudCellText
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.TextRun
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc

private const val NO_SIGN = ' '
private const val PREVIEW_X = 128.5
private const val PREVIEW_Y = 64.0
private const val PREVIEW_Z = -256.5
private const val PREVIEW_YAW = -135.0
private const val PREVIEW_PITCH = 12.5

class PositionHud : GenericNumberHud(
    title = "Position",
    category = Category.INFO,
    prefix = ""
) {
    init {
        textAlign = 0
    }

    override val searchTags: List<String>
        get() = listOf("coords", "coordinates", "xyz", "location")

    @RadioButton(
        title = "evergreenhud.position.display_mode",
        options = ["evergreenhud.position.display_mode.option.vertical", "evergreenhud.position.display_mode.option.horizontal"]
    )
    var displayMode = 0

    @RadioButton(
        title = "evergreenhud.position.dimension_mode",
        options = ["evergreenhud.position.dimension_mode.option.overworld", "evergreenhud.position.dimension_mode.option.nether", "evergreenhud.position.dimension_mode.option.current"]
    )
    var dimensionMode = 2

    @Switch(title = "evergreenhud.position.show_axis")
    var showAxis = true

    @Switch(title = "evergreenhud.position.show_direction")
    var showDirection = false

    @Switch(title = "evergreenhud.position.align_direction")
    var alignDirection = true

    @Checkbox(title = "evergreenhud.position.show_x")
    var showX = true

    @Checkbox(title = "evergreenhud.position.show_y")
    var showY = true

    @Checkbox(title = "evergreenhud.position.show_z")
    var showZ = true

    @Checkbox(title = "evergreenhud.position.show_yaw")
    var showYaw = false

    @Checkbox(title = "evergreenhud.position.show_pitch")
    var showPitch = false

    @Switch(title = "evergreenhud.position.per_axis_colors", description = "evergreenhud.position.per_axis_colors.description", subcategory = "evergreenhud.category.colors")
    var perAxisColors = false

    @Color(title = "evergreenhud.position.x_color", subcategory = "evergreenhud.category.colors")
    var xColor = PolyColor(0xFFFF5555.toInt())

    @Color(title = "evergreenhud.position.y_color", subcategory = "evergreenhud.category.colors")
    var yColor = PolyColor(0xFF55FF55.toInt())

    @Color(title = "evergreenhud.position.z_color", subcategory = "evergreenhud.category.colors")
    var zColor = PolyColor(0xFF5555FF.toInt())

    @Color(title = "evergreenhud.position.yaw_color", subcategory = "evergreenhud.category.colors")
    var yawColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "evergreenhud.position.pitch_color", subcategory = "evergreenhud.category.colors")
    var pitchColor = PolyColor(0xFFFFFFFF.toInt())

    // previews show behind the config menu, so real coordinates there would leak on stream
    private val showsPreview get() = !isReal || HudManager.isEditing
    private val facing get() = Facing.parseExact(if (showsPreview) yaw.toFloat() else cameraYaw ?: 0f)
    private var px = 0.0
    private var py = 0.0
    private var pz = 0.0
    private var yaw = 0.0
    private var pitch = 0.0

    private var linesState: MutableState<List<List<List<TextRun>>>> = mutableStateOf(emptyList())
    private var alignState: MutableState<Boolean> = mutableStateOf(false)

    private var tickHandler: EventHandler<*>? = null

    private var tickPending = false

    override fun setup() {
        super.setup()
        if (isReal) {
            updateWhenChanged("showDirection")
            updateWhenChanged("alignDirection")
            updateWhenChanged("showX")
            updateWhenChanged("showY")
            updateWhenChanged("showZ")
            updateWhenChanged("showYaw")
            updateWhenChanged("showPitch")
            updateWhenChanged("showAxis")
            updateWhenChanged("displayMode")
            updateWhenChanged("dimensionMode")
            updateWhenChanged("perAxisColors")
            tickHandler = eventHandler { _: TickEvent.End -> tickPending = true }

            hideIf("alignDirection") { !showDirection || displayMode != 0 }
            hideIf("perAxisColors") { !showAxis }
            hideIf("xColor") { !perAxisColors || !showAxis || !showX }
            hideIf("yColor") { !perAxisColors || !showAxis || !showY }
            hideIf("zColor") { !perAxisColors || !showAxis || !showZ }
            hideIf("yawColor") { !perAxisColors || !showAxis || !showYaw }
            hideIf("pitchColor") { !perAxisColors || !showAxis || !showPitch }
        }
    }

    // once per tick, and only while OneConfig needs this HUD or its background
    override fun updateFrequency(): Long = if (isReal && !tickPending) Long.MAX_VALUE else -1L

    override fun remove() {
        tickHandler?.unregister()
        tickHandler = null
    }

    @Composable
    override fun Content() = HudCellText(linesState.value, alignColumns = alignState.value)

    override fun update(): Boolean {
        tickPending = false
        val player = if (isReal) mc.player else null
        if (showsPreview) {
            px = PREVIEW_X
            py = PREVIEW_Y
            pz = PREVIEW_Z
            yaw = PREVIEW_YAW
            pitch = PREVIEW_PITCH
        } else if (player != null) {
            val camera = mc.cameraEntity ?: player
            val scale = dimensionScale()
            this.px = player.x * scale
            this.py = player.y
            this.pz = player.z * scale
            this.yaw = Facing.wrapDegrees(camera.yRot).toDouble()
            this.pitch = camera.xRot.toDouble()
        }

        val entries = createEntries()
        currentText = entries.joinToString(separator) { it.plain }
        val result = super.update()
        if (!showsPreview && player == null) return result

        val aligned = alignDirection && showDirection && displayMode == 0
        linesState.value = buildLines(entries)
        alignState.value = aligned
        return result
    }

    private fun dimensionScale(): Double {
        val level = mc.level ?: return 1.0
        //? if > 1.8.9 {
        val nether = level.dimension() == Level.NETHER
        val overworld = level.dimension() == Level.OVERWORLD
        //?} else {
        /*val nether = level.dimension.id == -1
        val overworld = level.dimension.id == 0
        *///?}
        return when {
            dimensionMode == 0 && nether -> 8.0
            dimensionMode == 1 && overworld -> 0.125
            else -> 1.0
        }
    }

    private val separator get() = if (displayMode == 0) "\n" else ", "

    private class Entry(val label: String, val value: String, val direction: String?, val color: PolyColor?) {
        val plain get() = label + value + (direction ?: "")
    }

    private fun run(text: String, color: PolyColor? = null) = TextRun(text, color)

    private fun cells(entry: Entry): List<MutableList<TextRun>> {
        val main = mutableListOf(run(""), run(entry.label, entry.color.takeIf { entry.label.isNotEmpty() }), run(entry.value))
        return if (entry.direction != null) listOf(main, mutableListOf(run(entry.direction)))
        else listOf(main)
    }

    private fun buildLines(entries: List<Entry>): List<List<List<TextRun>>> {
        val lines: MutableList<MutableList<MutableList<TextRun>>> = when {
            entries.isEmpty() -> mutableListOf(mutableListOf(mutableListOf(run(""))))

            displayMode == 0 -> entries.mapTo(ArrayList()) { cells(it).toMutableList() }

            else -> {
                val line = ArrayList<MutableList<TextRun>>(entries.size * 2)
                for ((i, entry) in entries.withIndex()) {
                    if (i > 0) line.add(mutableListOf(run(", ")))
                    line.addAll(cells(entry))
                }
                mutableListOf(line)
            }
        }

        if (prefix.isNotEmpty()) lines.first().first().prepend("$prefix$concatString")
        if (suffix.isNotEmpty()) lines.last().last().append("$concatString$suffix")

        if (brackets) {
            for (line in lines) {
                if (line.all { cell -> cell.all { it.text.isEmpty() } }) continue
                line.first().prepend("[")
                line.last().append("]")
            }
        }
        return lines
    }

    private fun MutableList<TextRun>.prepend(text: String) {
        this[0] = this[0].let { it.copy(text = text + it.text) }
    }

    private fun MutableList<TextRun>.append(text: String) {
        this[lastIndex] = this[lastIndex].let { it.copy(text = it.text + text) }
    }

    private fun entry(axis: Char, value: Double, sign: Char, color: PolyColor): Entry = Entry(
        label = if (showAxis) "$axis: " else "",
        value = format(value),
        direction = if (showDirection && sign != NO_SIGN) "  ($sign)" else null,
        color = color.takeIf { perAxisColors },
    )

    private fun angleEntry(label: String, value: Double, color: PolyColor): Entry = Entry(
        label = if (showAxis) "$label: " else "",
        value = format(value),
        direction = null,
        color = color.takeIf { perAxisColors },
    )

    private fun createEntries(): List<Entry> {
        val facing = this.facing
        val entries = ArrayList<Entry>(5)

        if (showX) {
            entries.add(entry('X', px, if (facing.isEast) '+' else if (facing.isWest) '-' else NO_SIGN, xColor))
        }

        if (showY) {
            entries.add(entry('Y', py, NO_SIGN, yColor))
        }

        if (showZ) {
            entries.add(entry('Z', pz, if (facing.isSouth) '+' else if (facing.isNorth) '-' else NO_SIGN, zColor))
        }

        if (showYaw) {
            entries.add(angleEntry("Yaw", yaw, yawColor))
        }

        if (showPitch) {
            entries.add(angleEntry("Pitch", pitch, pitchColor))
        }

        return entries
    }

    override fun onCloned() {
        super.onCloned()
        linesState = mutableStateOf(emptyList())
        alignState = mutableStateOf(false)
        tickHandler = null
    }

    override fun defaultPosition(): Pair<Float, Float> = 10f to 30f
}
