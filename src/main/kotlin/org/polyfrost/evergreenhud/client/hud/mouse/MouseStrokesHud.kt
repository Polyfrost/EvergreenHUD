@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.mouse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.clip
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.PolyRenderer
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.evergreenhud.client.hud.shape.oval
import org.polyfrost.evergreenhud.client.utils.Facing
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STATIC_CONTENT_SIZE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateStaticContentSize
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PlayerTurnEvent
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.sqrt

private const val DECAY_RATE = 6f

private const val SETTLED = 0.001f

private const val MAX_FRAME_SECONDS = 0.1f

private const val SAMPLE_NANOS = 1_000_000_000L / 60L

private const val SAMPLE_TOLERANCE_NANOS = 2_000_000L

private const val MAX_TRAIL_POINTS = 512

private const val MIN_POINT_DISTANCE = 0.35f

private const val FADE_STEPS = 16

private const val MAX_SPLINE_SEGMENTS = 8

private const val SPLINE_CHORD = 1.5f

private const val PREVIEW_X = 0.45f

private const val PREVIEW_Y = -0.3f

private const val DEFAULT_SIDE = 48f

class MouseStrokesHud : Hud(
    id = "mousestrokes.json",
    title = "Mouse Strokes",
    category = Category.INFO,
) {
    @Switch(title = "evergreenhud.mouse_strokes.draw_middle_dot", description = "evergreenhud.mouse_strokes.draw_middle_dot.description")
    var drawMiddleDot = true

    @Dropdown(
        title = "evergreenhud.mouse_strokes.dot_type",
        description = "evergreenhud.mouse_strokes.dot_type.description",
        options = ["evergreenhud.mouse_strokes.dot_type.option.dot", "evergreenhud.mouse_strokes.dot_type.option.snake"],
    )
    var dotType = DOT

    @Switch(
        title = "evergreenhud.mouse_strokes.raw_input",
        description = "evergreenhud.mouse_strokes.raw_input.description",
    )
    var rawInput = false

    @Slider(title = "evergreenhud.mouse_strokes.sensitivity", description = "evergreenhud.mouse_strokes.sensitivity.description", min = 0.1F, max = 5F, step = 0.1F)
    var sensitivity = 1f

    @Slider(
        title = "evergreenhud.mouse_strokes.scale",
        description = "evergreenhud.mouse_strokes.scale.description",
        min = 10F, max = 200F, step = 5F,
    )
    var scale = 60f

    @Slider(
        title = "evergreenhud.mouse_strokes.snake_ms",
        description = "evergreenhud.mouse_strokes.snake_ms.description",
        min = 100F, max = 3000F, step = 50F,
    )
    var snakeMs = 750f

    @Slider(
        title = "evergreenhud.mouse_strokes.dot_radius",
        description = "evergreenhud.mouse_strokes.dot_radius.description",
        min = 1F, max = 30F, step = 0.5F,
    )
    var dotRadius = 9f

    @Slider(
        title = "evergreenhud.mouse_strokes.middle_dot_radius",
        description = "evergreenhud.mouse_strokes.middle_dot_radius.description",
        min = 1F, max = 30F, step = 0.5F,
    )
    var middleDotRadius = 5f

    @Slider(
        title = "evergreenhud.mouse_strokes.snake_thickness",
        description = "evergreenhud.mouse_strokes.snake_thickness.description",
        min = 1F, max = 30F, step = 0.5F,
    )
    var snakeThickness = 5f

    @Switch(title = "evergreenhud.mouse_strokes.draw_snake_head", description = "evergreenhud.mouse_strokes.draw_snake_head.description")
    var drawSnakeHead = true

    @Slider(
        title = "evergreenhud.mouse_strokes.snake_head_radius",
        description = "evergreenhud.mouse_strokes.snake_head_radius.description",
        min = 1F, max = 30F, step = 0.5F,
    )
    var snakeHeadRadius = 4.5f

    @Color(title = "evergreenhud.mouse_strokes.dot_color", description = "evergreenhud.mouse_strokes.dot_color.description")
    var dotColor = PolyColor(0xFFFF5555.toInt())

    @Color(title = "evergreenhud.mouse_strokes.snake_head_color", description = "evergreenhud.mouse_strokes.snake_head_color.description")
    var snakeHeadColor = PolyColor(0xFF55FFFF.toInt())

    @Transient
    private var trail = ArrayDeque<TrailPoint>()

    @Transient
    private var lastYaw = Float.NaN

    @Transient
    private var lastPitch = Float.NaN

    @Transient
    private var pendingYaw = 0f

    @Transient
    private var lastRawYaw = Double.NaN

    @Transient
    private var lastRawPitch = Double.NaN

    @Transient
    private var lastFrameMs = 0L

    @Transient
    private var lastMovedMs = 0L

    @Transient
    private var nextSampleNs = Long.MIN_VALUE

    @Transient
    private var polyline = FloatArray(0)

    @Transient
    private var xs = FloatArray(0)

    @Transient
    private var ys = FloatArray(0)

    @Transient
    private var ages = FloatArray(0)

    private val _staticW = mutableStateOf(DEFAULT_SIDE)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private val _staticH = mutableStateOf(DEFAULT_SIDE)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", DEFAULT_SIDE)
        tree?.getProp("staticH")?.addMetadata("default", DEFAULT_SIDE)

        if (isReal) {
            hideIf("snakeMs") { dotType != SNAKE }
            hideIf("snakeThickness") { dotType != SNAKE }
            hideIf("dotRadius") { dotType != DOT }
            hideIf("middleDotRadius") { !drawMiddleDot }
            hideIf("drawSnakeHead") { dotType != SNAKE }
            hideIf("snakeHeadRadius") { dotType != SNAKE || !drawSnakeHead }
            hideIf("snakeHeadColor") { dotType != SNAKE || !drawSnakeHead }
        }
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_STATIC_CONTENT_SIZE) migrateStaticContentSize()
    }

    override fun minimumSize(): Pair<Float, Float> = 16f to 16f

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun update(): Boolean = false

    override fun remove() {
        trail.clear()
        lastYaw = Float.NaN
        lastPitch = Float.NaN
        pendingYaw = 0f
        lastRawYaw = Double.NaN
    }

    override fun onCloned() {
        trail = ArrayDeque()
    }

    @Composable
    override fun Content() {
        val frame = remember { mutableLongStateOf(0L) }
        if (isReal) {
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameNanos {
                        val nowNs = KeyframeSync.nanoTime()
                        trackYaw()
                        if (clockRewound(nextSampleNs, nowNs)) resetTimeline()
                        if (isSampleDue(nextSampleNs, nowNs)) {
                            nextSampleNs = nextSampleAfter(nextSampleNs, nowNs)
                            val nowMs = nowNs / 1_000_000L
                            step(nowMs)
                            if (nowMs - lastMovedMs <= repaintWindow()) frame.longValue = nowMs
                        }
                    }
                }
            }
        }

        val modifier = hudBackground(PolyModifier.size(staticW, staticH))
        NodeBox(modifier = modifier.clip(if (showBackground) bgRadius else 0f)) {
            NodeCanvas(PolyModifier.size(staticW, staticH)) { x, y, w, h ->
                frame.longValue
                draw(x, y, w, h)
            }
        }
    }

    private fun resetTimeline() {
        trail.clear()
        lastFrameMs = 0L
        lastMovedMs = 0L
        nextSampleNs = Long.MIN_VALUE
    }

    private fun repaintWindow(): Float = if (dotType == SNAKE) snakeMs else 0f

    private fun trackYaw() {
        if (rawInput && !KeyframeSync.replaying) return
        val player = mc.player
        val yaw = player?.yRot ?: 0f
        if (player == null || lastYaw.isNaN()) {
            lastYaw = yaw
            pendingYaw = 0f
        }
        pendingYaw = accumulatedYaw(pendingYaw, lastYaw, yaw)
        lastYaw = yaw
    }

    private fun step(nowMs: Long) {
        val deltaSeconds = if (lastFrameMs == 0L) 0f else ((nowMs - lastFrameMs) / 1000f).coerceIn(0f, MAX_FRAME_SECONDS)
        lastFrameMs = nowMs

        val deltaYaw: Float
        val deltaPitch: Float
        if (rawInput && !KeyframeSync.replaying) {
            val yaw = MouseTurnTracker.yaw
            val pitch = MouseTurnTracker.pitch
            if (lastRawYaw.isNaN()) {
                lastRawYaw = yaw
                lastRawPitch = pitch
            }
            deltaYaw = (yaw - lastRawYaw).toFloat()
            deltaPitch = (pitch - lastRawPitch).toFloat()
            lastRawYaw = yaw
            lastRawPitch = pitch
            lastYaw = Float.NaN
            lastPitch = Float.NaN
        } else {
            val player = mc.player
            val pitch = player?.xRot ?: 0f
            if (player == null || lastPitch.isNaN()) lastPitch = pitch
            deltaYaw = pendingYaw
            pendingYaw = 0f
            deltaPitch = pitch - lastPitch
            lastPitch = pitch
            lastRawYaw = Double.NaN
        }

        val decay = exp(-DECAY_RATE * deltaSeconds)
        val last = trail.lastOrNull()
        val x = settle(((last?.x ?: 0f) * scale * decay + deltaYaw * sensitivity).coerceIn(-scale, scale) / scale)
        val y = settle(((last?.y ?: 0f) * scale * decay + deltaPitch * sensitivity).coerceIn(-scale, scale) / scale)
        if (x != (last?.x ?: 0f) || y != (last?.y ?: 0f)) lastMovedMs = nowMs
        else if (x == 0f && y == 0f && nowMs - lastMovedMs > snakeMs) return

        trail.addLast(TrailPoint(x, y, nowMs))
        val oldest = nowMs - snakeMs.toLong()
        while (trail.size > 1 && (trail.first().timeMs < oldest || trail.size > MAX_TRAIL_POINTS)) {
            trail.removeFirst()
        }
    }

    private fun settle(value: Float): Float = if (abs(value) < SETTLED) 0f else value

    private fun RenderContext.draw(x: Float, y: Float, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return

        val side = minOf(w, h)
        val snake = dotType == SNAKE && isReal
        val radius = side * (if (snake) snakeThickness / 2f else dotRadius) / 100f
        val centreX = x + w / 2f
        val centreY = y + h / 2f
        val usableX = (w / 2f - radius).coerceAtLeast(0f)
        val usableY = (h / 2f - radius).coerceAtLeast(0f)
        val fg = textPolyColor
        val head = trail.lastOrNull()
        val dotX = if (isReal) head?.x ?: 0f else PREVIEW_X
        val dotY = if (isReal) head?.y ?: 0f else PREVIEW_Y

        if (snake) {
            snake(centreX, centreY, usableX, usableY, radius * 2f, fg)
            if (drawSnakeHead) {
                dot(
                    centreX + dotX * usableX,
                    centreY + dotY * usableY,
                    side * snakeHeadRadius / 100f,
                    snakeHeadColor,
                )
            }
        } else {
            dot(centreX + dotX * usableX, centreY + dotY * usableY, radius, fg)
        }

        if (drawMiddleDot) {
            dot(centreX, centreY, side * middleDotRadius / 100f, dotColor)
        }
    }

    private fun RenderContext.snake(
        centreX: Float,
        centreY: Float,
        usableX: Float,
        usableY: Float,
        width: Float,
        color: PolyColor,
    ) {
        if (trail.size < 2 || width <= 0f) return

        val oldest = trail.first().timeMs
        val span = (trail.last().timeMs - oldest).toFloat()
        if (xs.size < trail.size) {
            xs = FloatArray(trail.size)
            ys = FloatArray(trail.size)
            ages = FloatArray(trail.size)
        }
        val xs = xs
        val ys = ys
        val ages = ages
        var count = 0

        for (point in trail) {
            val px = centreX + point.x * usableX
            val py = centreY + point.y * usableY
            val age = if (span <= 0f) 1f else (point.timeMs - oldest) / span
            if (count > 0 &&
                abs(px - xs[count - 1]) < MIN_POINT_DISTANCE &&
                abs(py - ys[count - 1]) < MIN_POINT_DISTANCE
            ) {
                ages[count - 1] = age
                continue
            }
            xs[count] = px
            ys[count] = py
            ages[count] = age
            count++
        }

        if (count < 2) {
            dot(xs[0], ys[0], width / 2f, color)
            return
        }

        val capacity = (count * MAX_SPLINE_SEGMENTS + 1) * 2
        if (polyline.size < capacity) polyline = FloatArray(capacity)
        var start = 0
        while (start < count - 1) {
            val step = fadeStep(ages[start + 1])
            var end = start + 1
            while (end < count - 1 && fadeStep(ages[end + 1]) == step) end++

            polyline[0] = xs[start]
            polyline[1] = ys[start]
            var size = 2
            for (i in start until end) size = appendSpline(polyline, size, xs, ys, i, count)
            val segmentColor = color.withAlphaScaled((step + 1).toFloat() / FADE_STEPS)
            // strokePolyline has no length parameter and reads points.size, so it needs an exact-size array.
            renderer.strokePolyline(polyline.copyOf(size), false, segmentColor.argb, width, PolyRenderer.CAP_ROUND, PolyRenderer.JOIN_ROUND)

            start = end
        }
    }

    private fun fadeStep(age: Float): Int =
        (age * FADE_STEPS).toInt().coerceIn(0, FADE_STEPS - 1)

    private fun RenderContext.dot(centreX: Float, centreY: Float, radius: Float, color: PolyColor) {
        oval(centreX - radius, centreY - radius, radius * 2f, radius * 2f, color)
    }

    private fun PolyColor.withAlphaScaled(factor: Float): PolyColor {
        val alpha = (((rawArgb ushr 24) and 0xFF) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return PolyColor((rawArgb and 0x00FFFFFF) or (alpha shl 24), chroma, chromaSpeed)
    }

    private data class TrailPoint(val x: Float, val y: Float, val timeMs: Long)

    companion object {
        private const val DOT = 0
        private const val SNAKE = 1
    }
}

object MouseTurnTracker {
    @JvmStatic
    var yaw = 0.0
        private set

    @JvmStatic
    var pitch = 0.0
        private set

    fun initialize() {
        eventHandler { event: PlayerTurnEvent ->
            yaw += event.yawDelta
            pitch += event.pitchDelta
        }
    }
}

internal fun nextSampleAfter(deadlineNs: Long, nowNs: Long): Long {
    val next = deadlineNs + SAMPLE_NANOS
    return if (next > nowNs) next else nowNs + SAMPLE_NANOS
}

internal fun isSampleDue(deadlineNs: Long, nowNs: Long): Boolean =
    nowNs + SAMPLE_TOLERANCE_NANOS >= deadlineNs

internal fun clockRewound(deadlineNs: Long, nowNs: Long): Boolean =
    nowNs + SAMPLE_NANOS + SAMPLE_TOLERANCE_NANOS < deadlineNs

internal fun accumulatedYaw(pending: Float, lastYaw: Float, yaw: Float): Float =
    pending + Facing.wrapDegrees(yaw - lastYaw)

internal fun appendSpline(out: FloatArray, end: Int, xs: FloatArray, ys: FloatArray, i: Int, count: Int): Int {
    val previous = (i - 1).coerceAtLeast(0)
    val next = (i + 2).coerceAtMost(count - 1)
    val x0 = xs[i]
    val y0 = ys[i]
    val x1 = xs[i] + (xs[i + 1] - xs[previous]) / 6f
    val y1 = ys[i] + (ys[i + 1] - ys[previous]) / 6f
    val x2 = xs[i + 1] - (xs[next] - xs[i]) / 6f
    val y2 = ys[i + 1] - (ys[next] - ys[i]) / 6f
    val x3 = xs[i + 1]
    val y3 = ys[i + 1]
    val length = sqrt((x3 - x0) * (x3 - x0) + (y3 - y0) * (y3 - y0))
    val segments = ceil(length / SPLINE_CHORD).toInt().coerceIn(1, MAX_SPLINE_SEGMENTS)
    var at = end
    for (s in 1..segments) {
        val t = s.toFloat() / segments
        val u = 1f - t
        out[at++] = u * u * u * x0 + 3f * u * u * t * x1 + 3f * u * t * t * x2 + t * t * t * x3
        out[at++] = u * u * u * y0 + 3f * u * u * t * y1 + 3f * u * t * t * y2 + t * t * t * y3
    }
    return at
}
