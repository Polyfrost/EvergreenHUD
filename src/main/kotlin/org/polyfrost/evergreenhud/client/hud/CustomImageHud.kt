@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STATIC_CONTENT_SIZE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.evergreenhud.client.utils.migrateStaticContentSize
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.File
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.fromFile
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import kotlin.math.min
import java.io.File as JFile

private const val DEFAULT_SIDE = 48f

private const val MAX_FILE_BYTES = 16L * 1024L * 1024L

private const val FILE_CHECK_MS = 1000L

private val PLACEHOLDER_COLOR = PolyColor(0x40FFFFFF)
private val PLACEHOLDER_OUTLINE = PolyColor(0x80FFFFFF.toInt())

class CustomImageHud : Hud(
    id = "custom_image.json",
    title = "Custom Image",
    category = Category.INFO,
) {
    @File(
        title = "evergreenhud.custom_image.image_path",
        description = "evergreenhud.custom_image.image_path.description",
        types = ["png", "jpg", "jpeg", "bmp", "webp"],
        filterName = "evergreenhud.custom_image.image_path.filter_name",
    )
    var imagePath = ""

    @Switch(title = "evergreenhud.custom_image.keep_aspect", description = "evergreenhud.custom_image.keep_aspect.description")
    var keepAspect = true

    @Switch(title = "evergreenhud.custom_image.smooth", description = "evergreenhud.custom_image.smooth.description")
    var smooth = true

    @Slider(title = "evergreenhud.custom_image.opacity", min = 0F, max = 100F, step = 1F)
    var opacity = 100f

    @Slider(title = "evergreenhud.custom_image.corner_radius", min = 0F, max = 20F, step = 1F)
    var cornerRadius = 0f

    private val _staticW = mutableStateOf(DEFAULT_SIDE)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private val _staticH = mutableStateOf(DEFAULT_SIDE)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    private val revision = mutableIntStateOf(0)

    @Transient
    private var cachedImage: PolyBitmap? = null

    @Transient
    private var cachedPath: String? = null

    @Transient
    private var cachedStamp = 0L

    @Transient
    private var nextFileCheckMs = 0L

    init {
        showBackground = false
    }

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", DEFAULT_SIDE)
        tree?.getProp("staticH")?.addMetadata("default", DEFAULT_SIDE)
        if (isReal) {
            for (option in listOf("imagePath", "keepAspect", "smooth", "opacity", "cornerRadius")) {
                addCallback(option) { revision.intValue++ }
            }
        }
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_STATIC_CONTENT_SIZE) migrateStaticContentSize()
    }

    override fun minimumSize(): Pair<Float, Float> = 2f to 2f

    override fun hasBackground(): Boolean = false

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun update(): Boolean = false

    override fun remove() {
        releaseImage()
    }

    override fun onCloned() {
        cachedImage = null
        cachedPath = null
        cachedStamp = 0L
    }

    @Composable
    override fun Content() {
        val sizeModifier = PolyModifier.size(staticW, staticH)
        NodeCanvas(sizeModifier) { x, y, w, h ->
            revision.intValue
            draw(x, y, w, h)
        }
    }

    private fun RenderContext.draw(x: Float, y: Float, width: Float, height: Float) {
        val image = image()
        if (image == null) {
            drawPlaceholder(x, y, width, height)
            return
        }

        val srcW = image.width.toFloat()
        val srcH = image.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return

        var dstX = x
        var dstY = y
        var dstW = width
        var dstH = height
        if (keepAspect) {
            val scale = min(width / srcW, height / srcH)
            dstW = srcW * scale
            dstH = srcH * scale
            dstX = x + (width - dstW) / 2f
            dstY = y + (height - dstH) / 2f
        }

        val alpha = (opacity / 100f * 255f).toInt().coerceIn(0, 255)
        val sampling = if (smooth) FilterQuality.Low else FilterQuality.None

        val radius = cornerRadius
        val rounded = radius > 0f
        if (rounded) {
            save()
            clipRRect(dstX, dstY, dstW, dstH, radius)
        }
        this.image(image, dstX, dstY, dstW, dstH, 0f, 0f, 1f, 1f, PolyColor.WHITE.withAlpha(alpha), sampling)
        if (rounded) restore()
    }

    private fun RenderContext.drawPlaceholder(x: Float, y: Float, width: Float, height: Float) {
        if (isReal && !HudManager.isEditing) return
        rect(x, y, width, height, PLACEHOLDER_COLOR, cornerRadius)
        rectStroke(x, y, width, height, PLACEHOLDER_OUTLINE, 1f, cornerRadius)
    }

    // design-ui marks its image loader experimental
    @OptIn(ExperimentalDesignUiApi::class)
    private fun image(): PolyBitmap? {
        val path = imagePath.trim()
        if (path.isEmpty()) {
            releaseImage()
            cachedPath = null
            return null
        }

        val now = System.currentTimeMillis()
        if (path == cachedPath && now < nextFileCheckMs) return cachedImage
        nextFileCheckMs = now + FILE_CHECK_MS

        val file = JFile(path)
        val stamp = if (file.isFile) file.lastModified() else -1L
        if (path == cachedPath && stamp == cachedStamp) return cachedImage

        releaseImage()
        cachedPath = path
        cachedStamp = stamp
        if (stamp < 0L) return null

        cachedImage = PolyBitmap.fromFile(file.toPath(), MAX_FILE_BYTES)
        return cachedImage
    }

    private fun releaseImage() {
        cachedImage = null
    }
}
