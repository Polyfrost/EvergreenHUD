@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.clip
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.evergreenhud.client.utils.FrameTimeHelper
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import kotlin.math.PI
import kotlin.math.sin

class FrameTimeGraphHud : Hud(
    id = "frametime_graph.json",
    title = "Frame Time Graph",
    category = Category.INFO,
) {
    @Dropdown(title = "Style", options = ["Line", "Bars"])
    var style = 0

    @Slider(title = "Line Width", min = 0.5F, max = 4F, step = 0.5F)
    var lineWidth = 1f

    @Slider(title = "Frames Shown", min = 30F, max = 500F, step = 10F)
    var framesShown = 180

    @Slider(title = "Graph Scale (ms)", description = "Frame time at the top of the graph. 0 scales to the slowest frame shown.", min = 0F, max = 100F, step = 1F)
    var maxMillis = 0f

    @Slider(title = "Refresh Rate", description = "Times per second the graph redraws.", min = 1F, max = 60F, step = 1F)
    var refreshRate = 30

    @Color(title = "Graph Color")
    var graphColor = PolyColor(0xFF55FF55.toInt())

    @Switch(title = "Highlight Spikes", description = "Colours frames that took over twice the average.")
    var highlightSpikes = true

    @Color(title = "Spike Color")
    var spikeColor = PolyColor(0xFFFF5555.toInt())

    @Switch(title = "Target Line")
    var targetLine = true

    @Slider(title = "Target FPS", min = 10F, max = 500F, step = 1F)
    var targetFps = 60

    @Color(title = "Target Line Color")
    var targetLineColor = PolyColor(0x80FFFFFF.toInt())

    private var _staticW = mutableStateOf(DEFAULT_WIDTH)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private var _staticH = mutableStateOf(DEFAULT_HEIGHT)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    private var written = mutableLongStateOf(0L)

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", DEFAULT_WIDTH)
        tree?.getProp("staticH")?.addMetadata("default", DEFAULT_HEIGHT)

        if (isReal) {
            hideIf("lineWidth") { style != STYLE_LINE }
            hideIf("spikeColor") { !highlightSpikes }
            hideIf("targetFps") { !targetLine }
            hideIf("targetLineColor") { !targetLine }
        }
    }

    override fun minimumSize(): Pair<Float, Float> = 16f to 8f

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun updateFrequency(): Long = if (isReal) 1_000_000_000L / refreshRate.coerceAtLeast(1) else -1L

    override fun update(): Boolean {
        if (isReal) written.longValue = FrameTimeHelper.historyWritten
        return false
    }

    override fun onCloned() {
        written = mutableLongStateOf(0L)
    }

    @Composable
    override fun Content() {
        val sizeModifier = PolyModifier.size(staticW, staticH)
        NodeBox(modifier = hudBackground(sizeModifier).clip(if (showBackground) bgRadius else 0f)) {
            NodeCanvas(sizeModifier) { x, y, w, h ->
                written.longValue
                draw(x, y, w, h)
            }
        }
    }

    private fun sample(ago: Int): Float =
        if (isReal) FrameTimeHelper.frameTimeMillis(ago) else previewSample(ago)

    private fun RenderContext.draw(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val count = if (isReal) minOf(framesShown.toLong(), FrameTimeHelper.historyWritten).toInt() else framesShown
        if (count <= 0) return

        var sum = 0f
        var slowest = 0f
        for (i in 0 until count) {
            val ms = sample(i)
            sum += ms
            if (ms > slowest) slowest = ms
        }
        val spike = sum / count * SPIKE_RATIO
        val targetMs = 1000f / targetFps.coerceAtLeast(1)
        val top = if (maxMillis > 0f) maxMillis else slowest * AUTO_HEADROOM
        if (top <= 0f) return

        if (style == STYLE_LINE) drawLine(x, y, width, height, count, top, spike) else drawBars(x, y, width, height, count, top, spike)

        if (targetLine && targetMs < top) {
            val inset = if (style == STYLE_LINE) lineWidth / 2f else 0f
            val usable = (height - 2f * inset).coerceAtLeast(0f)
            val lineY = y + height - inset - targetMs / top * usable
            line(x, lineY, x + width, lineY, targetLineColor, 1f)
        }
    }

    private fun RenderContext.drawBars(x: Float, y: Float, width: Float, height: Float, count: Int, top: Float, spike: Float) {
        val barWidth = width / framesShown
        for (i in 0 until count) {
            val ms = sample(i)
            val barHeight = (ms / top).coerceAtMost(1f) * height
            if (barHeight <= 0f) continue
            val left = x + width - (i + 1) * barWidth
            val color = if (highlightSpikes && ms > spike) spikeColor else graphColor
            rect(left, y + height - barHeight, barWidth, barHeight, color)
        }
    }

    private fun RenderContext.drawLine(x: Float, y: Float, width: Float, height: Float, count: Int, top: Float, spike: Float) {
        if (count < 2) return
        val inset = lineWidth / 2f
        val usable = (height - lineWidth).coerceAtLeast(0f)
        val step = width / (framesShown - 1).coerceAtLeast(1)
        var prevMs = sample(0)
        var prevX = x + width
        var prevY = y + height - inset - (prevMs / top).coerceAtMost(1f) * usable
        for (i in 1 until count) {
            val ms = sample(i)
            val px = x + width - i * step
            val py = y + height - inset - (ms / top).coerceAtMost(1f) * usable
            val color = if (highlightSpikes && (ms > spike || prevMs > spike)) spikeColor else graphColor
            line(prevX, prevY, px, py, color, lineWidth)
            prevMs = ms
            prevX = px
            prevY = py
        }
    }

    private fun previewSample(ago: Int): Float {
        val wave = PREVIEW_BASE_MS + PREVIEW_WAVE_MS * sin(ago * 2.0 * PI / PREVIEW_PERIOD).toFloat()
        return if (ago % PREVIEW_SPIKE_EVERY == PREVIEW_SPIKE_OFFSET) wave * PREVIEW_SPIKE_SCALE else wave
    }

    companion object {
        private const val STYLE_LINE = 0
        private const val DEFAULT_WIDTH = 120f
        private const val DEFAULT_HEIGHT = 40f
        private const val SPIKE_RATIO = 2f
        private const val AUTO_HEADROOM = 1.15f

        private const val PREVIEW_BASE_MS = 7f
        private const val PREVIEW_WAVE_MS = 1.2f
        private const val PREVIEW_PERIOD = 37
        private const val PREVIEW_SPIKE_EVERY = 61
        private const val PREVIEW_SPIKE_OFFSET = 23
        private const val PREVIEW_SPIKE_SCALE = 2.8f
    }
}
