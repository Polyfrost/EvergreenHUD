@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
//? if > 1.8.9 {
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
//?}
//? if < 1.21.11
//import net.minecraft.resources.ResourceLocation
//? if >= 1.21.11
import net.minecraft.resources.Identifier as ResourceLocation
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.margin
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.ImageLoader
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.hooks.EnderChestTracker
//? if > 1.8.9 {
import org.polyfrost.evergreenhud.client.hooks.isShulkerBox
//?}
import org.polyfrost.evergreenhud.client.hud.item.ANY_POTION
import org.polyfrost.evergreenhud.client.hud.item.ANY_POTION_LABEL
import org.polyfrost.evergreenhud.client.hud.item.ITEM_SIZE
import org.polyfrost.evergreenhud.client.hud.item.ItemIcon
import org.polyfrost.evergreenhud.client.hud.item.VanillaTextures
import org.polyfrost.evergreenhud.client.hud.item.hasPotionContents
import org.polyfrost.evergreenhud.client.hud.item.potionIdOf
import org.polyfrost.evergreenhud.client.hud.item.potionStack
import org.polyfrost.evergreenhud.client.hud.item.potionVariant
import org.polyfrost.evergreenhud.client.hud.item.potionVariants
import org.polyfrost.evergreenhud.client.hud.item.whenItemsReady
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.capHeight
import org.polyfrost.evergreenhud.client.utils.mcStyled
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Button
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.ItemList
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.utils.v1.dsl.mc

private const val TEXT_GAP = 2f
private const val FONT_SIZE = 8f

private const val MC_INK_HEIGHT = 7f

private const val BASE_PADDING = 1f
private const val ICON_SIDE_PADDING = 3f

private const val EMPTY_HAND_ICON = "assets/evergreenhud/textures/empty_hand.png"
private val EMPTY_HAND_TINT = PolyColor.WHITE.withAlpha(176)

//? if > 1.8.9 {
private val VANILLA_EMPTY_HAND_TINT = PolyColor.WHITE.withAlpha(176)
//?} else
//private val VANILLA_EMPTY_HAND_TINT = PolyColor(0x55000000)

class ItemCounterHud : Hud(
    id = "item_counter.json",
    title = "Item Counter",
    category = Category.PLAYER,
) {
    private companion object {
        private const val TOTAL = 0

        private const val DURABILITY_OFF = 0
        private const val DURABILITY_PERCENT = 2

        private const val EMPTY_HAND_VANILLA = 1

        private const val EXAMPLE_COUNT = 137
    }

    @ItemList(
        title = "evergreenhud.item_counter.item",
        description = "evergreenhud.item_counter.item.description",
        maxEntries = 1,
        reorderable = false,
        addText = "evergreenhud.item_counter.item.add_text",
    )
    var item = arrayOf("minecraft:diamond")

    @Switch(
        title = "evergreenhud.item_counter.count_held",
        description = "evergreenhud.item_counter.count_held.description",
    )
    var countHeld = false

    @Dropdown(title = "evergreenhud.item_counter.potion", description = "evergreenhud.item_counter.potion.description", options = [ANY_POTION_LABEL])
    var potion = ANY_POTION

    @Switch(title = "evergreenhud.item_counter.show_icon")
    var showIcon = true

    @Switch(title = "evergreenhud.item_counter.show_name")
    var showName = false

    @Dropdown(title = "evergreenhud.item_counter.format", options = ["evergreenhud.item_counter.format.option.total", "evergreenhud.item_counter.format.option.stacks_plus_remainder"])
    var format = TOTAL

    @Dropdown(
        title = "evergreenhud.item_counter.durability_display",
        description = "evergreenhud.item_counter.durability_display.description",
        options = ["evergreenhud.item_counter.durability_display.option.off", "evergreenhud.item_counter.durability_display.option.number", "evergreenhud.item_counter.durability_display.option.percent"],
    )
    var durabilityDisplay = DURABILITY_OFF

    @Switch(title = "evergreenhud.item_counter.count_shulkers", description = "evergreenhud.item_counter.count_shulkers.description")
    var countShulkers = false

    @Switch(
        title = "evergreenhud.item_counter.count_ender_chest",
        description = "evergreenhud.item_counter.count_ender_chest.description",
    )
    var countEnderChest = false

    @Switch(title = "evergreenhud.item_counter.hide_when_empty", description = "evergreenhud.item_counter.hide_when_empty.description")
    var hideWhenEmpty = false

    @Dropdown(
        title = "evergreenhud.item_counter.empty_hand_icon",
        description = "evergreenhud.item_counter.empty_hand_icon.description",
        options = ["evergreenhud.item_counter.empty_hand_icon.option.smooth", "evergreenhud.item_counter.empty_hand_icon.option.vanilla"],
    )
    var emptyHandIcon = 0

    private var resolvedQuery: String? = null
    private var resolved: Item? = null
    private var heldPotion: String? = null
    //? if = 1.8.9
    //private var heldMeta: Int? = null

    private class Display(val stack: ItemStack?, val text: String, val showIcon: Boolean, val emptyHandIcon: Int = 0)

    private var cachedItem: Item? = null
    private var cachedPotion: String? = null
    private var cachedStack: ItemStack? = null
    //? if = 1.8.9
    //private var cachedMeta: Int? = null

    private var display = mutableStateOf<Display?>(null)

    private var tickHandler: EventHandler<*>? = null

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    @Button(title = "evergreenhud.item_counter.use_held_item", description = "evergreenhud.item_counter.use_held_item.description")
    fun useHeldItem() {
        val held = mc.player?.mainHandItem?.takeIf { !it.isEmpty } ?: return
        //~ if = 1.8.9 'BuiltInRegistries.ITEM' -> 'Item.REGISTRY'
        item = arrayOf(BuiltInRegistries.ITEM.getKey(held.item).toString())
        potion = potionIdOf(held)?.takeIf { potionVariant(it) != null } ?: ANY_POTION
    }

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

        applyPotionOptions()
        updateWhenChanged("item")
        updateWhenChanged("potion")
        updateWhenChanged("showIcon")
        updateWhenChanged("emptyHandIcon")
        hideIf("emptyHandIcon") { !countHeld }
        hideIf("durabilityDisplay") { !countHeld }
        updateWhenChanged("countHeld")
        updateWhenChanged("durabilityDisplay")
        hideIf("item") { countHeld }
        hideIf("useHeldItem") { countHeld }
        hideIf("potion") { countHeld || currentItem()?.hasPotionContents != true }
        tickHandler = eventHandler { _: TickEvent.End -> if (!hidden || HudManager.isEditing) updateAndRecalculate() }
    }

    override fun updateFrequency(): Long = if (isReal) Long.MAX_VALUE else -1L

    override fun remove() {
        tickHandler?.unregister()
        tickHandler = null
    }

    private fun applyPotionOptions() {
        val variants = potionVariants()
        if (variants.isEmpty()) return
        val property = tree?.getProp("potion") ?: return
        property.addMetadata("options", listOf(ANY_POTION_LABEL) + variants.map { it.label })
        property.addMetadata("optionValues", listOf(ANY_POTION) + variants.map { it.id })
        property.removeMetadata("optionsKey")
    }

    override fun update(): Boolean {
        val next = whenItemsReady(null) { recompute() }
        val current = display.value
        if (next == null && current == null) return false
        if (next != null && current != null &&
            next.text == current.text && next.showIcon == current.showIcon && next.emptyHandIcon == current.emptyHandIcon &&
            sameStack(next.stack, current.stack)
        ) return false
        display.value = next
        return true
    }

    private fun sameStack(a: ItemStack?, b: ItemStack?): Boolean =
        if (a == null || b == null) a === b else ItemStack.matches(a, b)

    private fun currentItem(): Item? {
        val query = item.firstOrNull()
        if (query != resolvedQuery) {
            resolvedQuery = query
            resolved = query?.let(::resolve)
        }
        return resolved
    }

    private fun heldItem(): Item? {
        val held = mc.player?.mainHandItem?.takeIf { !it.isEmpty }
        heldPotion = held?.let(::potionIdOf)?.takeIf { potionVariant(it) != null }
        //? if = 1.8.9
        //heldMeta = held?.takeIf { it.item.hasCustomData() && !it.item.hasPotionContents }?.metadata
        return held?.item
    }

    private fun resolve(query: String): Item? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        //? if > 1.8.9 {
        val id = ResourceLocation.tryParse(
            if (trimmed.contains(':')) trimmed.lowercase() else "minecraft:${trimmed.lowercase().replace(' ', '_')}"
        ) ?: return null
        return BuiltInRegistries.ITEM.getOptional(id).orElse(null)?.takeIf { it != Items.AIR }
        //?} else {
        /*val id = ResourceLocation(
            if (trimmed.contains(':')) trimmed.lowercase() else "minecraft:${trimmed.lowercase().replace(' ', '_')}"
        )
        return Item.REGISTRY[id]
        *///?}
    }

    private fun count(target: Item): Int {
        if (!isReal) return EXAMPLE_COUNT
        val inventory = mc.player?.inventory ?: return 0
        var count = 0
        for (i in 0 until inventory.containerSize) count += countIn(inventory.getItem(i), target)
        if (countEnderChest) EnderChestTracker.contents()?.forEach { count += countIn(it, target) }
        return count
    }

    //~ if = 1.8.9 'slot: ItemStack' -> 'slot: ItemStack?'
    private fun countIn(slot: ItemStack, target: Item): Int {
        //~ if = 1.8.9 'slot.isEmpty' -> 'slot == null || slot.isEmpty'
        if (slot.isEmpty) return 0
        // only modern versions add shulker box contents
        //~ if = 1.8.9 'var count' -> 'val count'
        var count = if (matches(slot, target)) slot.count else 0
        //? if > 1.8.9 {
        if (countShulkers && slot.isShulkerBox) {
            val inner = slot.get(DataComponents.CONTAINER)?.nonEmptyItems() ?: return count
            //? if >= 26 {
            val anyPotion = potionFilter(target) == null
            for (template in inner) {
                if (template.item().value() == target && (anyPotion || matches(template.create(), target))) count += template.count()
            }
            //?} else {
            /*for (stack in inner) {
                if (matches(stack, target)) count += stack.count
            }
            *///?}
        }
        //?}
        return count
    }

    private fun matches(stack: ItemStack, target: Item): Boolean {
        if (stack.item != target) return false
        //? if = 1.8.9
        //heldMetaFilter()?.let { if (stack.metadata != it) return false }
        val wanted = potionFilter(target) ?: return true
        return potionIdOf(stack) == wanted
    }

    private fun potionFilter(target: Item): String? =
        (if (countHeld) heldPotion else potion).takeIf { it != null && target.hasPotionContents && potionVariant(it) != null }

    private fun countText(count: Int, stack: ItemStack): String {
        if (format == TOTAL) return count.toString()
        val stackSize = stack.maxStackSize
        if (stackSize <= 1 || count < stackSize) return count.toString()
        val stacks = count / stackSize
        val remainder = count % stackSize
        return if (remainder == 0) "${stacks}x$stackSize" else "${stacks}x$stackSize + $remainder"
    }

    private fun durabilityText(target: Item): String? {
        if (durabilityDisplay == DURABILITY_OFF || !countHeld || !isReal) return null
        val player = mc.player ?: return null
        val inventory = player.inventory
        val held: ItemStack? = player.mainHandItem
        val stack = (sequenceOf(held) + (0 until inventory.containerSize).asSequence().map { inventory.getItem(it) })
            .firstOrNull { it != null && !it.isEmpty && matches(it, target) } ?: return null
        if (!stack.isDamageableItem) return null
        val remaining = stack.maxDamage - stack.damageValue
        return if (durabilityDisplay == DURABILITY_PERCENT) {
            "${(remaining * 100L + stack.maxDamage - 1) / stack.maxDamage}%"
        } else {
            remaining.toString()
        }
    }

    private fun recompute(): Display? {
        val editing = !isReal || HudManager.isEditing
        val target = if (countHeld && isReal) {
            heldItem() ?: return if (hideWhenEmpty && !editing) null else Display(null, if (showIcon) "" else "0", showIcon, emptyHandIcon)
        } else {
            currentItem() ?: Items.DIAMOND.takeIf { editing } ?: return null
        }

        val count = count(target)
        if (!editing && hideWhenEmpty && count <= 0) return null

        val variant = potionFilter(target)?.let(::potionVariant)
        val stack = displayStack(target, variant?.id)
        val text = buildString {
            if (showName) append(stack.hoverName.string).append(variant?.suffix.orEmpty()).append(": ")
            append(durabilityText(target) ?: countText(count, stack))
        }
        return Display(stack, text, showIcon)
    }

    //? if = 1.8.9
    //private fun heldMetaFilter(): Int? = heldMeta.takeIf { countHeld && isReal }

    private fun displayStack(target: Item, potionId: String?): ItemStack {
        //? if > 1.8.9 {
        cachedStack?.let { if (target == cachedItem && potionId == cachedPotion) return it }
        val next = if (potionId == null) ItemStack(target) else potionStack(target, potionId)
        //?} else {
        /*val meta = heldMetaFilter()
        cachedStack?.let { if (target == cachedItem && potionId == cachedPotion && meta == cachedMeta) return it }
        val next = if (potionId != null) potionStack(target, potionId) else if (meta != null) ItemStack(target, 1, meta) else ItemStack(target)
        cachedMeta = meta
        *///?}
        cachedItem = target
        cachedPotion = potionId
        cachedStack = next
        return next
    }

    @Composable
    override fun Content() {
        val current = display.value ?: return
        val hasText = current.text.isNotEmpty()
        val basePaddingLeft = if (current.showIcon) ICON_SIDE_PADDING else BASE_PADDING
        val basePaddingRight = when {
            current.showIcon && hasText -> TEXT_GAP
            current.showIcon -> ICON_SIDE_PADDING
            else -> BASE_PADDING
        }
        val basePaddingY = if (current.showIcon) 0f else BASE_PADDING
        val modifier = hudBackground().padding(
            padLeft + basePaddingLeft,
            padTop + basePaddingY,
            padRight + basePaddingRight,
            padBottom + basePaddingY,
        )

        val iconSize = if (current.showIcon) ITEM_SIZE else 0f

        NodeBox(modifier = modifier) {
            NodeRow(gap = if (current.showIcon && hasText) TEXT_GAP else 0f) {
                if (current.showIcon) {
                    val stack = current.stack
                    if (stack == null) {
                        EmptyHandIcon(iconSize, current.emptyHandIcon == EMPTY_HAND_VANILLA)
                    } else {
                        ItemIcon(
                            stack,
                            size = iconSize,
                            modifier = PolyModifier.align(PolyAlign.Center),
                        )
                    }
                }
                if (hasText) Label(current.text, iconSize)
            }
        }
    }

    @Composable
    private fun EmptyHandIcon(size: Float, vanilla: Boolean) {
        NodeCanvas(PolyModifier.align(PolyAlign.Center).size(size, size)) { x, y, w, h ->
            if (vanilla) {
                val icon = VanillaTextures.emptyHand() ?: return@NodeCanvas
                image(icon, x, y, w, h, 0f, 0f, 1f, 1f, VANILLA_EMPTY_HAND_TINT, FilterQuality.None)
            } else {
                val icon = ImageLoader.fromResource(EMPTY_HAND_ICON, ItemCounterHud::class.java.classLoader) ?: return@NodeCanvas
                image(icon, x, y, w, h, 0f, 0f, 1f, 1f, EMPTY_HAND_TINT, FilterQuality.High)
            }
        }
    }

    @Composable
    private fun Label(raw: String, iconSize: Float) {
        val text = applyCase(raw)
        val color = textPolyColor
        if (font == Font.Minecraft) {
            val modifier = topAlign(inkOffset(iconSize, 0f, MC_INK_HEIGHT * textScale))
            NodeMcText(mcStyled(text), color = color, shadow = showShadow, scale = textScale, modifier = modifier)
        } else {
            val polyFont = PolyFont(getPoppinsFontName(), FONT_SIZE * textScale)
            val inkTop = -polyFont.metrics.ascent - polyFont.capHeight
            val modifier = topAlign(inkOffset(iconSize, inkTop, polyFont.capHeight))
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
        ((rowHeight - inkHeight) / 2f - inkTop).coerceAtLeast(0f)

    override fun onCloned() {
        display = mutableStateOf(null)
        tickHandler = null
        cachedStack = null
    }
}
