@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
//? if > 1.8.9 {
//? if < 1.21.11
//import net.minecraft.resources.ResourceLocation
//? if >= 1.21.11
import net.minecraft.resources.Identifier as ResourceLocation
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.repository.BuiltInPackSource
import net.minecraft.server.packs.repository.Pack
//?} else {
/*import net.ornithemc.osl.core.api.util.NamespacedIdentifiers
import net.ornithemc.osl.resource.loader.api.resource.ResourceType
import net.ornithemc.osl.resource.loader.api.resource.manager.ResourceManager
import net.ornithemc.osl.resource.loader.api.resource.pack.ResourcePack
import net.ornithemc.osl.resource.loader.api.resource.repository.ClientPackSource
import net.ornithemc.osl.resource.loader.api.resource.repository.ResourcePackRepository
import net.ornithemc.osl.resource.loader.api.resource.repository.ResourcePackSummary as Pack
*///?}
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.compose.render.ImageLoader
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.mcStyled
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.seconds

private const val ICON = 32f
private const val GAP = 4f
private const val TITLE_GAP = 1f
private const val DESCRIPTION_WIDTH = 140f
private const val FONT_SIZE = 8f

class ResourcePackHud : Hud(
    id = "resource_pack.json",
    title = "Resource Pack",
    category = Category.INFO,
) {
    private companion object {
        private val LOGGER = LoggerFactory.getLogger("EvergreenHUD/Resource Pack")

        private const val DEFAULT_TITLE = "Default"
        private const val PREVIEW_PACK_ID = "evergreenhud:preview"
        private const val DEFAULT_DESCRIPTION = "The classic Minecraft experience."

        private const val FABRIC_SOURCE_KEY = "pack.source.fabricmod"

        //? if > 1.8.9 {
        private val DEFAULT_ICON = ResourceLocation.withDefaultNamespace("textures/misc/unknown_pack.png")
        //?} else
        //private val DEFAULT_ICON = NamespacedIdentifiers.from("minecraft", "textures/misc/unknown_pack.png")

        private val iconCache = HashMap<String, PolyBitmap>()
        private val texturedCache = HashMap<String, Boolean>()
        private var cachedIds: List<String>? = null
        private var defaultIcon: PolyBitmap? = null
        private var defaultIconLoaded = false

        // stackless and shared, so ending a resource scan early costs no allocation
        private class FoundTexture : RuntimeException(null, null, false, false)

        private val foundTexture = FoundTexture()

        fun syncCaches(ids: List<String>) {
            if (ids == cachedIds) return
            cachedIds = ids
            iconCache.clear()
            texturedCache.clear()
        }

        //? if > 1.8.9 {
        fun isModProvided(pack: Pack): Boolean =
            mentionsKey(pack.packSource.decorate(Component.empty()), FABRIC_SOURCE_KEY)

        private fun mentionsKey(component: Component, key: String): Boolean {
            val contents = component.contents
            if (contents is TranslatableContents) {
                if (contents.key == key) return true
                if (contents.args.any { it is Component && mentionsKey(it, key) }) return true
            }
            return component.siblings.any { mentionsKey(it, key) }
        }
        //?} else
        //fun isModProvided(pack: Pack): Boolean = pack.isRequired && !pack.isFixedPosition && pack.id != ClientPackSource.DEFAULT_PACK_ID

        //? if > 1.8.9 {
        private fun openResources(pack: Pack) =
            //? if >= 26.3 {
            pack.open().toList()
            //? } else {
            /*listOf(pack.open())
            *///? }

        private fun openMetadata(pack: Pack) =
            //? if >= 26.3 {
            pack.openMetadata()
            //? } else {
            /*pack.open()
            *///? }
        //?}

        fun hasTextures(pack: Pack): Boolean = texturedCache.getOrPut(pack.id) {
            try {
                //? if > 1.8.9 {
                for (layer in openResources(pack)) layer.use { resources ->
                    for (namespace in resources.getNamespaces(PackType.CLIENT_RESOURCES)) {
                        try {
                            resources.listResources(PackType.CLIENT_RESOURCES, namespace, "textures") { _, _ -> throw foundTexture }
                        } catch (_: FoundTexture) {
                            return@getOrPut true
                        }
                    }
                }
                //?} else {
                /*val resources = pack.open()
                for (namespace in resources.getNamespaces(ResourceType.CLIENT_ASSETS)) {
                    try {
                        resources.findResources(ResourceType.CLIENT_ASSETS, namespace, "textures") { _, _ ->
                            throw foundTexture
                        }
                    } catch (_: FoundTexture) {
                        return@getOrPut true
                    }
                }
                *///?}
                false
            } catch (e: Exception) {
                LOGGER.warn("Failed to inspect pack {} for textures, assuming it has some", pack.id, e)
                true
            }
        }

        fun iconFor(id: String?): PolyBitmap? {
            if (id == null) return defaultIcon()
            iconCache[id]?.let { return it }
            val icon = loadIcon(id) ?: defaultIcon() ?: return null
            iconCache[id] = icon
            return icon
        }

        private fun defaultIcon(): PolyBitmap? {
            if (defaultIconLoaded) return defaultIcon
            defaultIconLoaded = true
            defaultIcon = try {
                //~ if = 1.8.9 'mc.resourceManager' -> 'ResourceManager.client()'
                mc.resourceManager.getResource(DEFAULT_ICON).orElse(null)
                    ?.open()?.use { ImageLoader.fromBytes(it.readAllBytes()) }
            } catch (e: Exception) {
                LOGGER.warn("Failed to load the fallback pack icon", e)
                null
            }
            return defaultIcon
        }

        private fun loadIcon(id: String): PolyBitmap? {
            //~ if = 1.8.9 'mc.resourcePackRepository' -> 'ResourcePackRepository.client()'
            val pack = mc.resourcePackRepository.getPack(id) ?: return null
            return try {
                //? if > 1.8.9 {
                openMetadata(pack).use { resources ->
                    val supplier = resources.getRootResource("pack.png") ?: return null
                    supplier.get().use { ImageLoader.fromBytes(it.readAllBytes()) }
                }
                //?} else
                //pack.open().getResource(ResourcePack.ICON_FILE).use { ImageLoader.fromBytes(it.readAllBytes()) }
            } catch (e: Exception) {
                LOGGER.warn("Failed to load icon from pack {}", id, e)
                null
            }
        }

        fun wrap(text: String, maxWidth: Float, measure: (String) -> Float): List<String> {
            val lines = ArrayList<String>()
            for (paragraph in text.split('\n')) {
                var line = StringBuilder()
                for (word in paragraph.split(' ')) {
                    if (line.isEmpty()) {
                        line.append(word)
                        continue
                    }
                    val candidate = "$line $word"
                    if (measure(candidate) <= maxWidth) {
                        line = StringBuilder(candidate)
                    } else {
                        lines.add(line.toString())
                        line = StringBuilder(word)
                    }
                }
                lines.add(line.toString())
            }
            return lines
        }
    }

    @Switch(title = "evergreenhud.resource_pack.ignore_overlay", description = "evergreenhud.resource_pack.ignore_overlay.description")
    var ignoreOverlay = true

    private var lastPackId: String? = null
    private var lastIgnoreOverlay: Boolean? = null

    private var packTitle = mutableStateOf(DEFAULT_TITLE)
    private var packDescription = mutableStateOf(DEFAULT_DESCRIPTION)
    private var packIcon = mutableStateOf<PolyBitmap?>(null)

    init {
        padLeft = 4f
        padRight = 4f
        padTop = 4f
        padBottom = 4f
    }

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun updateFrequency(): Long = 1.seconds.inWholeNanoseconds

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    override fun setup() {
        super.setup()
        if (isReal) updateWhenChanged("ignoreOverlay")
        update()
    }

    override fun update(): Boolean {
        if (!isReal) {
            if (lastPackId == PREVIEW_PACK_ID) return false
            lastPackId = PREVIEW_PACK_ID
            packIcon.value = iconFor(null)
            return true
        }
        //~ if = 1.8.9 'mc.resourcePackRepository' -> 'ResourcePackRepository.client()'
        val selected = mc.resourcePackRepository.selectedPacks.toList()
        syncCaches(selected.map { it.id })

        // hasTextures opens the pack, so stop at the first match
        val shown: (Pack) -> Boolean = {
            //~ if = 1.8.9 'BuiltInPackSource.VANILLA_ID' -> 'ClientPackSource.DEFAULT_PACK_ID'
            it.id != BuiltInPackSource.VANILLA_ID && !isModProvided(it) && hasTextures(it)
        }
        //? if > 1.8.9 {
        val pack = (if (ignoreOverlay) selected.firstOrNull(shown) else selected.lastOrNull(shown))
            ?: mc.resourcePackRepository.getPack(BuiltInPackSource.VANILLA_ID)
        //?} else {
        /*val pack = (if (ignoreOverlay) selected.firstOrNull(shown) else selected.lastOrNull(shown))
            ?: ResourcePackRepository.client().getPack(ClientPackSource.DEFAULT_PACK_ID)
        *///?}
        if (pack?.id == lastPackId && ignoreOverlay == lastIgnoreOverlay) return false
        lastPackId = pack?.id
        lastIgnoreOverlay = ignoreOverlay

        //~ if = 1.8.9 '?.string' -> '?.buildString()' {
        packTitle.value = pack?.title?.string ?: DEFAULT_TITLE
        packDescription.value = pack?.description?.string ?: DEFAULT_DESCRIPTION
        //~}
        packIcon.value = iconFor(pack?.id)
        return true
    }

    @Composable
    override fun Content() {
        val polyFont = if (font == Font.Poppins) PolyFont(getPoppinsFontName(), FONT_SIZE * textScale) else null
        val measure: (String) -> Float =
            if (polyFont != null) polyFont::measureTextWidth
            else { text -> McFontQueue.measureTextWidth(mcStyled(text), textScale) }

        val lines = wrap(applyCase(packDescription.value), DESCRIPTION_WIDTH * textScale, measure)

        val modifier = hudBackground().padding(padLeft, padTop, padRight, padBottom)

        NodeBox(modifier = modifier) {
            NodeRow(gap = GAP) {
                Icon(ICON, if (showBackground) bgRadius else 0f)
                NodeColumn(gap = TITLE_GAP * textScale) {
                    Line(applyCase(packTitle.value))
                    for (line in lines) Line(line)
                }
            }
        }
    }

    @Composable
    private fun Icon(size: Float, radius: Float) {
        val icon = packIcon.value ?: return
        NodeCanvas(PolyModifier.size(size, size)) { x, y, w, h ->
            val corner = radius.coerceIn(0f, minOf(w, h) / 2f)
            if (corner <= 0f) {
                image(icon, x, y, w, h)
                return@NodeCanvas
            }
            save()
            clipRRect(x, y, w, h, corner)
            image(icon, x, y, w, h)
            restore()
        }
    }

    @Composable
    private fun Line(text: String) {
        val color = textPolyColor
        if (font == Font.Minecraft) {
            NodeMcText(mcStyled(text), color = color, shadow = showShadow, scale = textScale)
        } else {
            NodeText(
                text,
                color = color,
                fontSize = FONT_SIZE * textScale,
                shadow = showShadow,
                shadowColor = shadowPolyColor,
                shadowOffset = shadowOffsetX,
                font = getPoppinsFontName(),
            )
        }
    }

    override fun onCloned() {
        packTitle = mutableStateOf(DEFAULT_TITLE)
        packDescription = mutableStateOf(DEFAULT_DESCRIPTION)
        packIcon = mutableStateOf(null)
        lastPackId = null
        lastIgnoreOverlay = null
    }
}
