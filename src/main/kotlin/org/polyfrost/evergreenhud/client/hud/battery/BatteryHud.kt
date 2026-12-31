@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.battery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.height
import org.polyfrost.compose.composables.margin
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.capHeight
import org.polyfrost.evergreenhud.client.utils.battery.Battery
import org.polyfrost.evergreenhud.client.utils.mcStyled
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import kotlin.time.Duration.Companion.seconds

private const val TEXT_GAP = 3f
private const val FONT_SIZE = 8f
private const val MC_INK_HEIGHT = 7f
private const val MC_TRAILING_SPACE = 1f
private const val BASE_PADDING = 1f
private const val OUTLINE_ALPHA = 0.5f

private val EXAMPLE = Battery.ManualBattery(
    percentage = 72,
    isCharging = false,
    lifetimeRemaining = 2 * 3600 + 14 * 60,
    isBatterySaverEnabled = false,
)

class BatteryHud : Hud(
    id = "battery.json",
    title = "Battery",
    category = Category.INFO,
) {
    @Switch(title = "evergreenhud.battery.show_percentage")
    var showPercentage = true

    @Switch(title = "evergreenhud.battery.show_time_remaining", description = "evergreenhud.battery.show_time_remaining.description")
    var showTimeRemaining = false

    @Switch(title = "evergreenhud.battery.hide_while_charging")
    var hideWhileCharging = false

    @Slider(title = "evergreenhud.battery.low_threshold", min = 5f, max = 50f, step = 5f)
    var lowThreshold = 20

    @Color(title = "evergreenhud.battery.charging_color")
    var chargingColor = PolyColor(0xFF34C759.toInt())

    @Color(title = "evergreenhud.battery.saver_color")
    var saverColor = PolyColor(0xFFFFCC00.toInt())

    @Color(title = "evergreenhud.battery.low_color")
    var lowColor = PolyColor(0xFFFF453A.toInt())

    private data class Display(
        val percent: Int,
        val charging: Boolean,
        val fill: PolyColor?,
        val text: String,
    )

    private var display = mutableStateOf<Display?>(null)

    private var acquired = false

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    override fun setup() {
        super.setup()
        if (!isReal) return
        KeyframeSync.channel(this, "battery")?.let { id -> KeyframeSync.register(this, id) { encodeBattery(Battery.latest ?: Battery.UnknownBattery) } }
        for (option in listOf("showPercentage", "showTimeRemaining", "hideWhileCharging", "lowThreshold", "chargingColor", "saverColor", "lowColor")) {
            updateWhenChanged(option)
        }
        if (acquired) return
        acquired = true
        Battery.acquire()
    }

    override fun remove() {
        if (acquired) Battery.release()
        acquired = false
    }

    override fun update(): Boolean {
        if (isReal && Battery.latest == null) return false
        val next = read()
        if (next == display.value) return false
        display.value = next
        return true
    }

    override fun updateFrequency(): Long = if (isReal && Battery.latest == null) -1L else 1.seconds.inWholeNanoseconds

    override fun shouldShow(): Boolean = display.value != null

    private fun read(): Display? {
        val replayed = KeyframeSync.replayed(this, "battery")
        val live = when {
            !isReal -> EXAMPLE
            replayed != null -> decodeBattery(replayed)
            else -> Battery.latest ?: Battery.UnknownBattery
        }
        val battery = when {
            live !is Battery.UnknownBattery -> live
            HudManager.isEditing -> EXAMPLE
            else -> return null
        }
        if (hideWhileCharging && battery.isCharging && !HudManager.isEditing) return null

        val percent = battery.percentage.coerceIn(0, 100)
        val fill = when {
            battery.isCharging -> chargingColor
            percent <= lowThreshold -> lowColor
            battery.isBatterySaverEnabled -> saverColor
            else -> null
        }
        val text = buildString {
            if (showPercentage) append(percent).append('%')
            val remaining = battery.lifetimeRemaining
            if (showTimeRemaining && !battery.isCharging && remaining > 0) {
                if (isNotEmpty()) append(' ')
                append(formatRemaining(remaining))
            }
        }
        return Display(percent, battery.isCharging, fill, text)
    }

    private fun formatRemaining(seconds: Int): String {
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    @Composable
    override fun Content() {
        val current = display.value ?: return
        val hasText = current.text.isNotEmpty()
        val isStatic = staticWidth && staticW > 0f && staticH > 0f
        val background = if (isStatic) hudBackground().size(staticW, staticH) else hudBackground()
        val modifier = background.padding(
            padLeft + BASE_PADDING,
            padTop + BASE_PADDING,
            padRight + (if (hasText && font == Font.Minecraft) BASE_PADDING - MC_TRAILING_SPACE * textScale else BASE_PADDING),
            padBottom + BASE_PADDING,
        )
        val color = textPolyColor
        val poppins = if (font == Font.Minecraft) null else PolyFont(getPoppinsFontName(), FONT_SIZE * textScale)
        val inkHeight = when {
            !hasText -> 0f
            poppins == null -> MC_INK_HEIGHT * textScale
            else -> poppins.capHeight
        }
        val rowHeight = maxOf(CELL_HEIGHT, inkHeight)
        val rowModifier = PolyModifier.height(rowHeight).align(if (isStatic) alignment else PolyAlign.Center)

        NodeBox(modifier = modifier) {
            NodeRow(gap = if (hasText) TEXT_GAP else 0f, modifier = rowModifier) {
                BatteryCell(
                    percent = current.percent,
                    fill = current.fill ?: color,
                    outline = color.multiplyAlpha(OUTLINE_ALPHA),
                    bolt = if (current.charging) color else null,
                    modifier = topAlign((rowHeight - CELL_HEIGHT) / 2f).size(CELL_WIDTH, CELL_HEIGHT),
                )
                if (hasText) Label(current.text, color, poppins, rowHeight)
            }
        }
    }

    @Composable
    private fun Label(raw: String, color: PolyColor, poppins: PolyFont?, rowHeight: Float) {
        val text = applyCase(raw)
        if (poppins == null) {
            val modifier = topAlign(inkOffset(rowHeight, 0f, MC_INK_HEIGHT * textScale))
            NodeMcText(mcStyled(text), color = color, shadow = showShadow, scale = textScale, modifier = modifier)
        } else {
            val inkTop = -poppins.metrics.ascent - poppins.capHeight
            val modifier = topAlign(inkOffset(rowHeight, inkTop, poppins.capHeight))
            NodeText(
                text,
                color = color,
                fontSize = FONT_SIZE * textScale,
                shadow = showShadow,
                shadowColor = shadowPolyColor,
                shadowOffset = shadowOffsetX,
                font = getPoppinsFontName(),
                modifier = modifier,
            )
        }
    }

    private fun topAlign(offset: Float): PolyModifier =
        PolyModifier.align(PolyAlign.Top).margin(top = offset)

    private fun inkOffset(rowHeight: Float, inkTop: Float, inkHeight: Float): Float =
        ((rowHeight - inkHeight) / 2f - inkTop).coerceAtLeast(minOf(0f, rowHeight - inkTop - inkHeight))

    override fun onCloned() {
        display = mutableStateOf(null)
        acquired = false
    }
}

private fun encodeBattery(battery: Battery): String =
    if (battery is Battery.UnknownBattery) "" else "${battery.percentage},${battery.isCharging},${battery.lifetimeRemaining},${battery.isBatterySaverEnabled}"

private fun decodeBattery(value: String): Battery {
    val parts = value.split(',')
    if (parts.size != 4) return Battery.UnknownBattery
    return Battery.ManualBattery(parts[0].toIntOrNull() ?: return Battery.UnknownBattery, parts[1].toBoolean(), parts[2].toIntOrNull() ?: -1, parts[3].toBoolean())
}
