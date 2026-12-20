@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.direction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import net.minecraft.world.item.ItemStack
import org.polyfrost.compose.composables.ImageState
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.clip
import org.polyfrost.compose.composables.rememberImage
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.minecraft.mc.NodeMcItemIcon
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.utils.Facing
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STATIC_CONTENT_SIZE
import org.polyfrost.evergreenhud.client.utils.Waypoints
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.cameraEntity
import org.polyfrost.evergreenhud.client.utils.cameraYaw
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateStaticContentSize
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.platform.v1.Platform
import java.net.URI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private const val FONT = 8f

private const val LINE = 10f

private const val LABEL = 24f

private const val TICK_INTERVAL = 15

private const val TICK_STRIP = 0.3f

private const val MINOR_TICK = 0.5f

private const val FADE_START = 0.55f

private const val PREVIEW_BEARING = 22.5f

private const val BEARING_STEP_PIXELS = 0.5f

private const val MARKER_RADIUS = 2f

private const val DEFAULT_WIDTH = 140f

private const val DEFAULT_HEIGHT = 24f

class DirectionHud : Hud(
    id = "direction.json",
    title = "Direction",
    category = Category.PLAYER,
) {
    @Slider(
        title = "Field of View",
        description = "How many degrees of the compass are visible at once. Lower values scroll faster.",
        min = 45F, max = 270F, step = 5F
    )
    var span = 120f

    @Switch(title = "Show Intercardinals", description = "Show NE, SE, SW and NW alongside N, E, S and W.")
    var showIntercardinals = true

    @Switch(title = "Show Ticks")
    var showTicks = true

    @Switch(title = "Show Heading", description = "Show the exact bearing in degrees above the compass.")
    var showHeading = false

    @Switch(title = "Fade Edges", description = "Fade labels out as they reach the edge of the compass.")
    var fadeEdges = true

    @Switch(title = "Show Waypoints", description = "Show your visible wWaypoints waypoints on the compass.")
    var showWaypoints = true

    @Color(title = "Marker Color")
    var markerColor = PolyColor(0xFFFF5555.toInt())

    @Color(title = "Tick Color")
    var tickColor = PolyColor(0xFFAAAAAA.toInt())

    private data class View(
        val bearing: Float,
        val heading: Int,
        val span: Float,
        val showIntercardinals: Boolean,
        val showTicks: Boolean,
        val showHeading: Boolean,
        val fadeEdges: Boolean,
        val waypoints: List<WaypointMarker> = emptyList(),
    )

    private data class WaypointMarker(
        val id: String,
        val bearing: Float,
        val rgb: Int,
        val alpha: Int,
        val initial: String,
        val item: ItemStack?,
        val image: URI?,
    )

    private var view = mutableStateOf(viewOf(PREVIEW_BEARING, PREVIEW_BEARING))

    private var _staticW = mutableStateOf(DEFAULT_WIDTH)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private var _staticH = mutableStateOf(DEFAULT_HEIGHT)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", DEFAULT_WIDTH)
        tree?.getProp("staticH")?.addMetadata("default", DEFAULT_HEIGHT)
        if (isReal) hideIf("showWaypoints") { !Waypoints.isSupported }
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_STATIC_CONTENT_SIZE) migrateStaticContentSize()
    }

    private val compassWidth: Float get() = if (staticWidth) staticW else DEFAULT_WIDTH

    private val compassHeight: Float get() = if (staticWidth) staticH else DEFAULT_HEIGHT

    override fun minimumSize(): Pair<Float, Float> = 32f to 12f

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun update(): Boolean {
        val current = view.value
        val yaw = if (isReal) cameraYaw else null
        val exact = if (yaw != null) Facing.bearingOf(yaw) else current.bearing
        val bearing = if (yaw != null) snapBearing(exact) else current.bearing
        val heading = if (showHeading) exact.roundToInt() % 360 else 0
        val waypoints = waypointMarkers(bearing)
        if (
            bearing.compareTo(current.bearing) == 0 && heading == current.heading && span.compareTo(current.span) == 0 &&
            showIntercardinals == current.showIntercardinals && showTicks == current.showTicks &&
            showHeading == current.showHeading && fadeEdges == current.fadeEdges &&
            waypoints == current.waypoints
        ) return false
        view.value = View(bearing, heading, span, showIntercardinals, showTicks, showHeading, fadeEdges, waypoints)
        return true
    }

    private fun viewOf(bearing: Float, exactBearing: Float): View = View(
        bearing,
        if (showHeading) exactBearing.roundToInt() % 360 else 0,
        span,
        showIntercardinals,
        showTicks,
        showHeading,
        fadeEdges,
    )

    private fun snapBearing(bearing: Float): Float {
        val screenWidth = (compassWidth * effectiveScale * Platform.compatibility().options().guiScale).coerceAtLeast(1f)
        val step = BEARING_STEP_PIXELS * span / screenWidth
        return (bearing / step).roundToInt() * step
    }

    private fun waypointMarkers(bearing: Float): List<WaypointMarker> {
        if (!isReal || !showWaypoints || !Waypoints.isSupported) return emptyList()
        val camera = cameraEntity ?: return emptyList()
        return Waypoints.visible().mapNotNull {
            val waypointBearing = snapBearing(Waypoints.bearingTo(it.x - camera.x, it.z - camera.z))
            if (abs(Facing.wrapDegrees(waypointBearing - bearing)) > span / 2f) return@mapNotNull null
            WaypointMarker(it.id, waypointBearing, it.rgb, (it.alpha * 255f).roundToInt(), it.initial, it.item, it.image)
        }
    }

    @Composable
    override fun Content() {
        val modifier = hudBackground(PolyModifier.size(compassWidth, compassHeight))
        NodeBox(modifier = modifier.clip(if (showBackground) bgRadius else 0f)) {
            Compass(view.value)
        }
    }

    @Composable
    private fun Compass(view: View) {
        val bearing = view.bearing
        val width = compassWidth
        val fg = textPolyColor

        val headingHeight = if (view.showHeading) LINE * textScale else 0f
        val ribbonHeight = compassHeight - headingHeight
        val tickStrip = if (view.showTicks) ribbonHeight * TICK_STRIP else 0f

        if (view.showHeading) {
            Label("${view.heading}°", fg, width, headingHeight, 0f, 0f)
        }

        Ticks(view, width, ribbonHeight, headingHeight, tickStrip)

        val centreX = width / 2f
        val pixelsPerDegree = width / view.span
        val halfSpan = view.span / 2f
        val labelWidth = LABEL * textScale

        for (facing in Facing.entries) {
            if (!view.showIntercardinals && !facing.isCardinal) continue

            val delta = Facing.wrapDegrees(facing.bearing - bearing)
            if (abs(delta) > halfSpan) continue

            Label(
                text = applyCase(facing.abbreviated),
                color = fg.faded(delta, halfSpan, view.fadeEdges),
                width = labelWidth,
                height = ribbonHeight - tickStrip,
                x = centreX + delta * pixelsPerDegree - labelWidth / 2f,
                y = headingHeight,
            )
        }

        val rowHeight = ribbonHeight - tickStrip
        val markerSize = min(LINE * textScale, rowHeight)
        if (markerSize <= 0f) return
        // Nearest is first, so draw backwards to keep it on top.
        for (waypoint in view.waypoints.asReversed()) {
            val delta = Facing.wrapDegrees(waypoint.bearing - bearing)
            val alpha = PolyColor.WHITE.withAlpha(waypoint.alpha).faded(delta, halfSpan, view.fadeEdges).alpha
            key(waypoint.id) {
                Waypoint(
                    waypoint,
                    alpha,
                    markerSize,
                    x = centreX + delta * pixelsPerDegree - markerSize / 2f,
                    y = headingHeight + (rowHeight - markerSize) / 2f,
                )
            }
        }
    }

    @Composable
    private fun Waypoint(waypoint: WaypointMarker, alpha: Int, size: Float, x: Float, y: Float) {
        val modifier = PolyModifier.absoluteAt(x, y)
        if (waypoint.item != null) {
            NodeMcItemIcon(waypoint.item, size, modifier, decorations = false, alpha = alpha / 255f)
            return
        }

        val state = waypoint.image?.let { rememberImage(Waypoints.imageSource(it)) }
        if (state == ImageState.Loading) return
        if (state is ImageState.Loaded) {
            val image = state.bitmap
            NodeCanvas(modifier.size(size, size)) { left, top, w, h ->
                val scale = min(w / image.width, h / image.height)
                val imageW = image.width * scale
                val imageH = image.height * scale
                image(
                    image, left + (w - imageW) / 2f, top + (h - imageH) / 2f, imageW, imageH,
                    0f, 0f, 1f, 1f, PolyColor.WHITE.withAlpha(alpha), FilterQuality.Low,
                )
            }
            return
        }

        val color = PolyColor(waypoint.rgb or (0xFF shl 24)).withAlpha(alpha)
        NodeCanvas(modifier.size(size, size)) { left, top, w, h -> rect(left, top, w, h, color, MARKER_RADIUS) }
        Label(waypoint.initial, contrasting(waypoint.rgb).withAlpha(alpha), size, size, x, y, scale = size / LINE)
    }

    private fun contrasting(rgb: Int): PolyColor {
        val luma = ((rgb shr 16 and 0xFF) * 299 + (rgb shr 8 and 0xFF) * 587 + (rgb and 0xFF) * 114) / 1000
        return if (luma > 140) PolyColor.BLACK else PolyColor.WHITE
    }

    @Composable
    private fun Ticks(view: View, width: Float, height: Float, top: Float, tickStrip: Float) {
        NodeCanvas(PolyModifier.size(width, height).absoluteAt(0f, top)) { x, y, w, h ->
            val centreX = x + w / 2f
            val bottom = y + h
            val halfSpan = view.span / 2f
            val pixelsPerDegree = w / view.span

            if (view.showTicks) {
                var heading = 0
                while (heading < 360) {
                    val delta = Facing.wrapDegrees(heading - view.bearing)
                    if (abs(delta) <= halfSpan) {
                        val tickHeight = if (heading % 45 == 0) tickStrip else tickStrip * MINOR_TICK
                        val tickX = centreX + delta * pixelsPerDegree
                        line(tickX, bottom - tickHeight, tickX, bottom, tickColor.faded(delta, halfSpan, view.fadeEdges), 1f)
                    }
                    heading += TICK_INTERVAL
                }
            }

            line(centreX, y, centreX, bottom, markerColor, 1f)
        }
    }

    @Composable
    private fun Label(
        text: String,
        color: PolyColor,
        width: Float,
        height: Float,
        x: Float,
        y: Float,
        scale: Float = textScale,
    ) {
        NodeBox(modifier = PolyModifier.size(width, height).absoluteAt(x, y)) {
            if (font == Font.Minecraft) {
                NodeMcText(
                    text,
                    color = color,
                    shadow = showShadow,
                    scale = scale,
                    modifier = PolyModifier.align(PolyAlign.Center),
                )
            } else {
                NodeText(
                    text,
                    color = color,
                    fontSize = FONT * scale,
                    font = getPoppinsFontName(),
                    shadow = showShadow,
                    shadowColor = shadowPolyColor,
                    shadowOffset = shadowOffsetX,
                    modifier = PolyModifier.align(PolyAlign.Center),
                )
            }
        }
    }

    private fun PolyColor.faded(delta: Float, halfSpan: Float, fadeEdges: Boolean): PolyColor {
        if (!fadeEdges || halfSpan <= 0f) return this
        val distance = abs(delta) / halfSpan
        if (distance <= FADE_START) return this

        val factor = 1f - (distance - FADE_START) / (1f - FADE_START)
        val alpha = (((rawArgb ushr 24) and 0xFF) * factor).roundToInt().coerceIn(0, 255)
        return PolyColor((rawArgb and 0x00FFFFFF) or (alpha shl 24), chroma, chromaSpeed)
    }
}
