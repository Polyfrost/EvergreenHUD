@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.clock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameMillis
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STATIC_CONTENT_SIZE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateStaticContentSize
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.MultiSelectDropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

private const val DEFAULT_SIDE = 64f

private const val SMOOTH_STEP_MS = 33L

private const val DETAIL_FIVE_MINUTE_MARKS = 0
private const val DETAIL_MINUTE_MARKS = 1
private const val DETAIL_NUMBERS = 2

private const val PREVIEW_MILLIS = (10L * 3600L + 9L * 60L + 30L) * 1000L

private fun millisOfDay(zone: ZoneId): Long {
    val time = if (KeyframeSync.replaying) Instant.ofEpochMilli(KeyframeSync.wallMillis()).atZone(KeyframeSync.replayedWallOffset() ?: zone).toLocalTime() else LocalTime.now(zone)
    return time.toNanoOfDay() / 1_000_000L
}

class ClockHud : Hud(
    id = "clock.json",
    title = "Clock",
    category = Category.INFO,
) {

    @Slider(title = "evergreenhud.clock.hand_width", min = 1F, max = 10F, step = 1F)
    var handWidth = 2f

    @Switch(title = "evergreenhud.clock.ticking")
    var ticking = false

    @MultiSelectDropdown(title = "evergreenhud.clock.details", options = ["evergreenhud.clock.details.option.5_minute_marks", "evergreenhud.clock.details.option.minute_marks", "evergreenhud.clock.details.option.numbers"])
    var details = booleanArrayOf(false, false, false)

    @Color(title = "evergreenhud.clock.hour_hand_color")
    var hourHandColor = PolyColor(0xFF78B4FF.toInt())

    @Color(title = "evergreenhud.clock.minute_hand_color")
    var minuteHandColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "evergreenhud.clock.second_hand_color")
    var secondHandColor = PolyColor(0xFFAAAAAA.toInt())

    private var rev = mutableIntStateOf(0)

    private val _staticW = mutableStateOf(DEFAULT_SIDE)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private val _staticH = mutableStateOf(DEFAULT_SIDE)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun onCloned() {
        rev = mutableIntStateOf(0)
    }

    override fun setup() {
        super.setup()
        if (isReal) {
            for (option in listOf("details", "handWidth", "ticking", "hourHandColor", "minuteHandColor", "secondHandColor")) {
                addCallback(option) { rev.intValue++ }
            }
        }
        staticWidth = true
        // the numbers are always drawn in Poppins, so the editor should offer its weights
        font = Font.Poppins
        tree?.getProp("font")?.addMetadata("default", Font.Poppins)
        tree?.getProp("staticW")?.addMetadata("default", DEFAULT_SIDE)
        tree?.getProp("staticH")?.addMetadata("default", DEFAULT_SIDE)
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_STATIC_CONTENT_SIZE) migrateStaticContentSize()
    }

    override fun minimumSize(): Pair<Float, Float> = 16f to 16f

    override fun canMergeBackground(): Boolean = true

    @Composable
    override fun Content() {
        rev.intValue
        // the editor can still pick the Minecraft font, which the numbers are never drawn in
        if (font == Font.Minecraft) SideEffect { font = Font.Poppins }
        val sizeModifier = PolyModifier.size(staticW, staticH)
        val zone = remember { ZoneId.systemDefault() }
        val timeState = remember { mutableLongStateOf(if (isReal) millisOfDay(zone) else PREVIEW_MILLIS) }
        LaunchedEffect(zone) {
            while (isReal) {
                withFrameMillis {
                    val millis = millisOfDay(zone)
                    timeState.longValue = millis - millis % (if (ticking) 1000L else SMOOTH_STEP_MS)
                }
            }
        }
        val timeMillis = { timeState.longValue }
        val fiveMinuteMarks = detailEnabled(DETAIL_FIVE_MINUTE_MARKS)
        val minuteMarks = detailEnabled(DETAIL_MINUTE_MARKS)
        val numbers = detailEnabled(DETAIL_NUMBERS)
        val detailColor = textPolyColor
        val fontName = getPoppinsFontName()
        if (showBackground) {
            NodeBox(modifier = hudBackground(sizeModifier)) {
                Clock(timeMillis, sizeModifier, handWidth, ticking, fiveMinuteMarks, minuteMarks, numbers, hourHandColor, minuteHandColor, secondHandColor, detailColor, fontName, bgRadius)
            }
        } else {
            Clock(timeMillis, sizeModifier, handWidth, ticking, fiveMinuteMarks, minuteMarks, numbers, hourHandColor, minuteHandColor, secondHandColor, detailColor, fontName, null)
        }
    }

    private fun detailEnabled(index: Int): Boolean = details.getOrElse(index) { false }

    override fun update(): Boolean {
        return false
    }
}
