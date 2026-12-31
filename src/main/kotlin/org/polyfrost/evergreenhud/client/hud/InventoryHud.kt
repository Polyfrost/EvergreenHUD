@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.mojang.blaze3d.platform.InputConstants
//? if > 1.8.9
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//? if > 1.8.9
import net.minecraft.world.item.component.ItemContainerContents
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.background
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.evergreenhud.client.hooks.EnderChestTracker
//? if > 1.8.9 {
import org.polyfrost.evergreenhud.client.hooks.ShulkerPreview
import org.polyfrost.evergreenhud.client.hooks.heldShulkerBox
import org.polyfrost.evergreenhud.client.hooks.shulkerContents
//?}
import org.polyfrost.evergreenhud.client.hud.item.CONTAINER_ITEM_INSET
import org.polyfrost.evergreenhud.client.hud.item.ITEM_SIZE
import org.polyfrost.evergreenhud.client.hud.item.ItemGrid
import org.polyfrost.evergreenhud.client.hud.item.ItemGridSlot
import org.polyfrost.evergreenhud.client.hud.item.VanillaTextures
import org.polyfrost.evergreenhud.client.hud.item.containerHeight
import org.polyfrost.evergreenhud.client.hud.item.containerTop
import org.polyfrost.evergreenhud.client.hud.item.whenItemsReady
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.mcStyled
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.time.Duration.Companion.milliseconds

private const val PLAYER = 0
private const val ENDER_CHEST = 1
private const val HELD_SHULKER = 2

private const val CUSTOM = 0
private const val VANILLA = 1

private const val COLS = 9
private const val ROWS = 3
private const val SLOT = 18f
private const val SLOT_BOUND_GAP = 2f
private const val SLOT_BOUND_SIZE = SLOT - SLOT_BOUND_GAP
private const val EDGE = 8f
private const val TITLE_Y = 6f
private const val FONT_SIZE = 8f

private const val WIDTH = 176f
private const val GRID_HEIGHT = ROWS * SLOT
private const val GRID_TOP = 6f
private const val GRID_TOP_TITLED = 20f

private const val GRID_BOTTOM = GRID_TOP

private const val MIN_SCALE = 0.25f
private const val MIN_WIDTH = WIDTH * MIN_SCALE
private const val MIN_HEIGHT = (GRID_TOP + GRID_HEIGHT + GRID_BOTTOM) * MIN_SCALE

private const val DEFAULT_HEIGHT = GRID_TOP_TITLED + GRID_HEIGHT + GRID_BOTTOM

class InventoryHud : Hud(
    id = "inventory.json",
    title = "Inventory",
    category = Category.PLAYER,
) {
    private companion object {
        //? if > 1.8.9 {
        private val exampleShulker by lazy {
            ItemStack(Items.SHULKER_BOX).apply {
                set(
                    DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(
                        listOf(
                            ItemStack(Items.DIAMOND, 32),
                            ItemStack(Items.ENCHANTED_BOOK),
                            ItemStack(Items.GOLDEN_APPLE, 8),
                            ItemStack(Items.DIAMOND_PICKAXE),
                        ),
                    ),
                )
            }
        }
        //?}

        private val exampleContents by lazy {
            List(ROWS * COLS) { i ->
                when (i) {
                    0 -> ItemStack(Items.DIAMOND, 32)

                    1 -> ItemStack(Items.ENCHANTED_BOOK)

                    9 -> ItemStack(Items.GOLDEN_APPLE, 8)

                    11 -> ItemStack(Items.DIAMOND_PICKAXE)

                    //~ if = 1.8.9 'ItemStack.EMPTY' -> 'null'
                    else -> ItemStack.EMPTY
                }
            }
        }
    }

    //? if > 1.8.9 {
    @RadioButton(title = "evergreenhud.inventory.type", options = ["evergreenhud.inventory.type.option.player", "evergreenhud.inventory.type.option.ender_chest", "evergreenhud.inventory.type.option.held_shulker"])
    //?} else
    //@RadioButton(title = "Inventory", options = ["Player", "Ender Chest"])
    var type = PLAYER

    @RadioButton(
        title = "evergreenhud.inventory.style",
        description = "evergreenhud.inventory.style.description",
        options = ["evergreenhud.inventory.style.option.custom", "evergreenhud.inventory.style.option.vanilla"],
    )
    var style = CUSTOM

    @Switch(title = "evergreenhud.inventory.show_title")
    var showTitle = true

    @Switch(title = "evergreenhud.inventory.slot_bounds", description = "evergreenhud.inventory.slot_bounds.description")
    var slotBounds = false

    @Color(title = "evergreenhud.inventory.slot_bounds_color")
    var slotBoundsColor = PolyColor(0x60000000)

    @Slider(title = "evergreenhud.inventory.slot_bounds_radius", min = 0F, max = 8F, step = 1F)
    var slotBoundsRadius = 0f

    //? if > 1.8.9 {
    @Keybind(
        title = "evergreenhud.inventory.pin_key",
        description = "evergreenhud.inventory.pin_key.description",
    )
    var pinKey: OneConfigKeybind = KeybindHelper.builder()
        .key(InputConstants.KEY_V)
        .inScreens()
        .action { pressed: Boolean ->
            if (pressed) ShulkerPreview.togglePin()
            true
        }
        .register()
    //?}

    //~ if = 1.8.9 'List<ItemStack>' -> 'List<ItemStack?>'
    private class Grid(val title: String?, val items: List<ItemStack>)

    private var grid = mutableStateOf<Grid?>(null)

    //~ if = 1.8.9 'List<ItemStack>' -> 'List<ItemStack?>'
    private var items: List<ItemStack> = emptyList()

    //? if > 1.8.9 {
    private var shulkerSource: ItemContainerContents? = null
    private var shulkerItems: List<ItemStack>? = null
    //?}

    private var rev = mutableIntStateOf(0)

    private val _staticW = mutableStateOf(WIDTH)
    override var staticW: Float
        get() = _staticW.value
        set(v) { _staticW.value = v.coerceAtLeast(MIN_WIDTH) }

    private val _staticH = mutableStateOf(DEFAULT_HEIGHT)
    override var staticH: Float
        get() = _staticH.value
        set(v) { _staticH.value = v.coerceAtLeast(MIN_HEIGHT) }

    private var sizedForHeight = 0f

    //? if > 1.8.9 {
    private fun shulker(): ItemStack? =
        if (!isReal) exampleShulker else ShulkerPreview.pinnedStack ?: mc.player?.heldShulkerBox()
    //?}

    private val visible: Boolean
        //? if > 1.8.9 {
        get() = type != HELD_SHULKER || HudManager.isEditing || shulker() != null
        //?} else
        //get() = true

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    // the container is the background in the vanilla style, so OneConfig has none to draw or to fuse
    override fun hasBackground(): Boolean = style != VANILLA

    override fun canMergeBackground(): Boolean = true

    override fun minimumSize(): Pair<Float, Float> = MIN_WIDTH to MIN_HEIGHT

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", WIDTH)
        tree?.getProp("staticH")?.addMetadata("default", naturalHeight())
        if (isReal) {
            hideIf("slotBounds") { style == VANILLA }
            hideIf("slotBoundsColor") { style == VANILLA || !slotBounds }
            hideIf("slotBoundsRadius") { style == VANILLA || !slotBounds }
            updateWhenChanged("type")
            updateWhenChanged("showTitle")
            updateWhenChanged("style")
            for (option in listOf("style", "slotBounds", "slotBoundsColor", "slotBoundsRadius")) {
                addCallback(option) { rev.intValue++ }
            }
        }
    }

    override fun updateFrequency(): Long = if (isReal) 50.milliseconds.inWholeNanoseconds else -1L

    override fun update(): Boolean {
        val next = whenItemsReady(null) { if (visible) nextGrid() else null }
        publishSlots(next)
        keepScaleAcrossNaturalHeight()

        if (next === grid.value) return false
        grid.value = next
        return true
    }

    private fun nextGrid(): Grid {
        val title = if (showTitle) titleText() else null
        val changed = syncContents()
        val current = grid.value
        return if (!changed && current != null && current.title == title) current else Grid(title, items)
    }

    //~ if = 1.8.9 'List<ItemStack>' -> 'List<ItemStack?>'
    private fun sync(live: List<ItemStack>): Boolean {
        val old = items
        if (old.size == live.size && sameStacks(live, old)) return false
        //~ if = 1.8.9 'live[i].copy()' -> 'live[i]?.copy()'
        items = List(live.size) { i -> old.getOrNull(i)?.takeIf { ItemStack.matches(live[i], it) } ?: live[i].copy() }
        return true
    }

    //~ if = 1.8.9 'List<ItemStack>' -> 'List<ItemStack?>'
    private fun sameStacks(live: List<ItemStack>, old: List<ItemStack>): Boolean {
        for (i in live.indices) if (!ItemStack.matches(live[i], old[i])) return false
        return true
    }

    private fun syncContents(): Boolean = when (type) {
        //? if > 1.8.9
        HELD_SHULKER -> syncShulker()

        ENDER_CHEST -> sync(if (!isReal) exampleContents else EnderChestTracker.contents().orEmpty())

        else -> if (!isReal) {
            sync(exampleContents)
        } else {
            val inv = mc.player?.inventory
            //~ if = 1.8.9 'else ItemStack.EMPTY' -> 'else null'
            sync(if (inv == null) emptyList() else List(ROWS * COLS) { i -> if (COLS + i < inv.containerSize) inv.getItem(COLS + i) else ItemStack.EMPTY })
        }
    }

    //? if > 1.8.9 {
    private fun syncShulker(): Boolean {
        val shulker = shulker() ?: return sync(emptyList())
        val contents = shulker.get(DataComponents.CONTAINER)
        if (items === shulkerItems && contents == shulkerSource) return false
        shulkerSource = contents
        val changed = sync(shulker.shulkerContents())
        shulkerItems = items
        return changed
    }
    //?}

    private fun publishSlots(next: Grid?) {
        //? if > 1.8.9 {
        if (next == null || type != HELD_SHULKER || !isReal || HudManager.isEditing) {
            ShulkerPreview.clearSlots(this)
            return
        }
        val scale = effectiveScale
        val content = contentScale
        val top = gridTop()
        val originX = offsetX(content)
        val originY = offsetY(content)
        val slots = ArrayList<ShulkerPreview.Slot>(next.items.size)
        for (i in next.items.indices) {
            val item = next.items[i]
            if (item.isEmpty) continue
            slots.add(
                ShulkerPreview.Slot(
                    x + (originX + (EDGE + i % COLS * SLOT) * content) * scale,
                    y + (originY + (top + i / COLS * SLOT) * content) * scale,
                    ITEM_SIZE * content * scale,
                    item,
                ),
            )
        }
        ShulkerPreview.publishSlots(this, slots)
        //?} else
        //return
    }

    private fun gridTop(): Float = when {
        style == VANILLA -> containerTop(showTitle) + CONTAINER_ITEM_INSET
        showTitle -> GRID_TOP_TITLED
        else -> GRID_TOP
    }

    private fun naturalHeight(): Float = if (style == VANILLA) {
        containerHeight(ROWS, showTitle)
    } else {
        gridTop() + GRID_HEIGHT + GRID_BOTTOM
    }

    private val boxW: Float get() = if (staticWidth && staticW > 0f) staticW else WIDTH

    private val boxH: Float get() = if (staticWidth && staticH > 0f) staticH else naturalHeight()

    private val contentScale: Float
        get() {
            val natural = naturalHeight()
            if (natural <= 0f) return 1f
            return minOf(boxW / WIDTH, boxH / natural).coerceAtLeast(MIN_SCALE)
        }

    private fun offsetX(content: Float): Float = ((boxW - WIDTH * content) / 2f).coerceAtLeast(0f)

    private fun offsetY(content: Float): Float = ((boxH - naturalHeight() * content) / 2f).coerceAtLeast(0f)

    private fun keepScaleAcrossNaturalHeight() {
        val natural = naturalHeight()
        if (natural <= 0f) return
        if (sizedForHeight <= 0f || staticH <= 0f) {
            sizedForHeight = natural
            return
        }
        if (natural == sizedForHeight) return
        staticH = staticH / sizedForHeight * natural
        sizedForHeight = natural
    }

    private fun titleText(): String = when (type) {
        PLAYER -> "Inventory"

        ENDER_CHEST -> "Ender Chest"

        //? if > 1.8.9 {
        else -> shulker()?.hoverName?.string ?: "Shulker Box"
        //?} else
        //else -> "Inventory"
    }

    @Composable
    override fun Content() {
        rev.intValue
        val current = grid.value ?: return
        val top = gridTop()
        val content = contentScale
        val originX = offsetX(content)
        val originY = offsetY(content)

        NodeBox(modifier = hudBackground().size(boxW, boxH)) {
            if (style == VANILLA) {
                NodeCanvas(PolyModifier.absoluteAt(0f, 0f).size(boxW, boxH)) { x, y, _, _ ->
                    VanillaTextures.container(type == HELD_SHULKER)
                        ?.drawContainer(this, x + originX, y + originY, ROWS, showTitle, content)
                }
            }

            current.title?.let { Title(it, content, originX, originY) }

            val boundInset = (SLOT_BOUND_SIZE - ITEM_SIZE) / 2f

            if (slotBounds && style != VANILLA) {
                for (row in 0 until ROWS) {
                    for (col in 0 until COLS) {
                        NodeBox(
                            modifier = PolyModifier
                                .absoluteAt(
                                    originX + (EDGE + col * SLOT - boundInset) * content,
                                    originY + (top + row * SLOT - boundInset) * content,
                                )
                                .size(SLOT_BOUND_SIZE * content, SLOT_BOUND_SIZE * content)
                                .background(slotBoundsColor, slotBoundsRadius * content),
                        )
                    }
                }
            }

            val slots = ArrayList<ItemGridSlot>(ROWS * COLS)
            for (row in 0 until ROWS) {
                for (col in 0 until COLS) {
                    val item = current.items.getOrNull(row * COLS + col) ?: continue
                    if (item.isEmpty) continue
                    slots.add(
                        ItemGridSlot(
                            row * COLS + col,
                            originX + (EDGE + col * SLOT) * content,
                            originY + (top + row * SLOT) * content,
                            item,
                        ),
                    )
                }
            }

            ItemGrid(slots, boxW, boxH, size = ITEM_SIZE * content)
        }
    }

    @Composable
    private fun Title(raw: String, content: Float, originX: Float, originY: Float) {
        val title = applyCase(raw)
        val color = textPolyColor
        val modifier = PolyModifier.absoluteAt(originX + EDGE * content, originY + TITLE_Y * content)
        val shadowCol = shadowPolyColor
        val outline = showShadow && fullShadow
        if (font == Font.Minecraft) {
            NodeMcText(mcStyled(title), if (outline) shadowCol else null, color = color, shadow = showShadow && !outline, scale = content, modifier = modifier)
        } else if (outline) {
            val polyFont = PolyFont(getPoppinsFontName(), FONT_SIZE * content)
            val metrics = polyFont.metrics
            NodeCanvas(modifier.size(polyFont.measureTextWidth(title), metrics.descent - metrics.ascent)) { x, y, _, _ ->
                textOutline(title, x, y - metrics.ascent, shadowCol, polyFont, content)
                text(title, x, y - metrics.ascent, color, polyFont)
            }
        } else {
            NodeText(
                title,
                color = color,
                fontSize = FONT_SIZE * content,
                shadow = showShadow,
                shadowColor = shadowCol,
                shadowOffset = shadowOffsetX * content,
                font = getPoppinsFontName(),
                modifier = modifier,
            )
        }
    }

    override fun onCloned() {
        grid = mutableStateOf(null)
        items = emptyList()
        //? if > 1.8.9 {
        shulkerSource = null
        shulkerItems = null
        //?}
        rev = mutableIntStateOf(0)
    }
}
