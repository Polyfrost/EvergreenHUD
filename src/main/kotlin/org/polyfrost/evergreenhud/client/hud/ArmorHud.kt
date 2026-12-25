@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
//? if > 1.8.9 {
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.HumanoidArm
//?}
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_ITEM_INSET
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_SLOT
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_THICKNESS
import org.polyfrost.evergreenhud.client.hud.item.ITEM_SIZE
import org.polyfrost.evergreenhud.client.hud.item.ItemIcon
import org.polyfrost.evergreenhud.client.hud.item.VanillaTextures
import org.polyfrost.evergreenhud.client.hud.item.hotbarStripLength
import org.polyfrost.evergreenhud.client.hud.item.whenItemsReady
//? if > 1.8.9
import org.polyfrost.evergreenhud.client.utils.MendBottles
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val TEXT_GAP = 2f
private const val FONT_SIZE = 8f

private const val HORIZONTAL = 0

private const val CUSTOM = 0
private const val VANILLA = 1

private val HOTBAR_WIDTH = hotbarStripLength(9)

private const val DURABILITY = 1
private const val DURABILITY_PERCENT = 2
private const val NAME = 3
private const val ITEM_COUNT = 4

private const val LEFT = 0
private const val RIGHT = 1
private const val ABOVE = 2
private const val BELOW = 3

private const val HANDS_DEFAULT = 0
private const val HANDS_AFTER = 1

class ArmorHud : Hud(
    id = "armor.json",
    title = "Armor Status",
    category = Category.PLAYER,
) {
    private companion object {
        private val exampleHelmet by lazy { ItemStack(Items.DIAMOND_HELMET) }
        private val exampleChestplate by lazy { ItemStack(Items.DIAMOND_CHESTPLATE) }
        private val exampleLeggings by lazy { ItemStack(Items.DIAMOND_LEGGINGS) }
        private val exampleBoots by lazy { ItemStack(Items.DIAMOND_BOOTS) }
        private val exampleMainHand by lazy { ItemStack(Items.DIAMOND_SWORD) }

        //? if > 1.8.9
        private val exampleOffhand by lazy { ItemStack(Items.SHIELD) }
    }

    @RadioButton(
        title = "Style",
        description = "Vanilla draws the items in a hotbar, taken from your resource pack.",
        options = ["Custom", "Vanilla"],
    )
    var style = CUSTOM

    @Switch(title = "Helmet")
    var showHelmet = true

    @Switch(title = "Chestplate")
    var showChestplate = true

    @Switch(title = "Leggings")
    var showLeggings = true

    @Switch(title = "Boots")
    var showBoots = true

    @Switch(title = "Main Hand")
    var showMainHand = true

    //? if > 1.8.9 {
    @Switch(title = "Off Hand")
    var showOffhand = true
    //?}

    @Slider(title = "Padding", min = 0F, max = 20F, step = 1F)
    var padding = 5f

    @RadioButton(title = "Direction", options = ["Horizontal", "Vertical"])
    var direction = HORIZONTAL

    @Switch(title = "Reversed")
    var reversed = false

    @RadioButton(
        title = "Hand Items Position",
        description = "Where the held items go. Put them on the side away from the HUD's anchor so the armor stays still when a hand is empty.",
        options = ["Default", "After Armor", "Before Armor"],
    )
    var handsPosition = HANDS_DEFAULT

    @Switch(title = "Item Decorations", description = "Vanilla durability bar and stack count.")
    var showDecorations = true

    @Switch(title = "Bow Arrow Count", description = "Show the number of arrows you carry on a held bow, where the stack count would be.")
    var showArrowCount = true

    @Switch(
        title = "Held Item Count",
        description = "Show how many of the held item you carry, where the stack count would be.",
    )
    var countHeld = false

    //? if > 1.8.9 {
    @Switch(
        title = "XP Bottles to Mend",
        description = "Show a number on each damaged Mending armor piece: how many of your XP bottles to use on it, " +
            "so all pieces end up at about the same durability. " +
            "To mend a piece, wear only that one, hold no other damaged Mending items, and throw that many bottles.",
    )
    var xpBottlesToMend = false
    //?}

    @Dropdown(title = "Extra Info", options = ["None", "Durability", "Durability %", "Item Name", "Item Count"])
    var extraInfo = 0

    @Dropdown(title = "Text Position", options = ["Left", "Right", "Above", "Below"])
    var textPosition = RIGHT

    @Switch(title = "Dynamic Durability Color", description = "Fade the durability text between two colors as the item wears down.")
    var dynamicColor = false

    @Color(title = "Full Durability Color")
    var fullDurabilityColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "Empty Durability Color")
    var emptyDurabilityColor = PolyColor(0xFFFF5555.toInt())

    private class Slot(val stack: ItemStack, val inHand: Boolean)

    private class Entry(val stack: ItemStack, val text: String, val textColor: Int, val count: String?)

    private var entries = mutableStateOf<List<Entry>>(emptyList())

    private var rev = mutableIntStateOf(0)

    //? if > 1.8.9 {
    private var countCache: Map<Item, Int>? = null
    //?} else
    //private var countCache: Map<Pair<Item, Int>, Int>? = null

    override fun defaultPosition(): Pair<Float, Float> {
        val (width, height) = defaultSize()
        val hotbarLeft = (HudManager.guiScreenWidth - HOTBAR_WIDTH) / 2f
        val x = if (mainHandOnRight()) hotbarLeft + HOTBAR_WIDTH else hotbarLeft - width
        return x to HudManager.guiScreenHeight - height
    }

    //? if > 1.8.9 {
    private fun mainHandOnRight(): Boolean = mc.options?.mainHand()?.get() != HumanoidArm.LEFT
    //?} else
    //private fun mainHandOnRight(): Boolean = true

    private fun defaultSize(): Pair<Float, Float> {
        val slots = enabledSlots()
        val (along, across) = if (style == VANILLA) {
            hotbarStripLength(slots) to HOTBAR_THICKNESS
        } else {
            (slots * ITEM_SIZE + (slots - 1).coerceAtLeast(0) * padding) to ITEM_SIZE
        }
        val (width, height) = if (direction == HORIZONTAL) along to across else across to along
        return (width + padLeft + padRight) * effectiveScale to
            (height + padTop + padBottom) * effectiveScale
    }

    private fun enabledSlots(): Int =
        //~ if = 1.8.9 'showMainHand, showOffhand)' -> 'showMainHand)'
        listOf(showHelmet, showChestplate, showLeggings, showBoots, showMainHand, showOffhand).count { it }

    override fun hasBackground(): Boolean = style != VANILLA

    override fun canMergeBackground(): Boolean = true

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    override fun setup() {
        if (isReal) {
            hideIf("fullDurabilityColor") { !dynamicColor }
            hideIf("emptyDurabilityColor") { !dynamicColor }
            //? if > 1.8.9
            addDependency("xpBottlesToMend", "showDecorations")
            // the hotbar spaces its own slots
            hideIf("padding") { style == VANILLA }
            for (option in listOf("style", "padding", "direction", "textPosition", "showDecorations")) {
                addCallback(option) { rev.intValue++ }
            }
        }
    }

    override fun updateFrequency(): Long = if (isReal) 50.milliseconds.inWholeNanoseconds else -1L

    override fun update(): Boolean {
        countCache = null
        val next = buildEntries()
        val current = entries.value
        if (next.size == current.size && sameEntries(next, current)) return false
        entries.value = next
        return true
    }

    private fun sameEntries(next: List<Entry>, current: List<Entry>): Boolean {
        for (i in next.indices) if (!next[i].sameAs(current[i])) return false
        return true
    }

    private fun Entry.sameAs(other: Entry): Boolean =
        text == other.text && textColor == other.textColor && count == other.count &&
            ItemStack.matches(stack, other.stack)

    private fun buildEntries(): List<Entry> {
        val mend: Map<ItemStack, Int> =
            //? if > 1.8.9 {
            mc.player?.takeIf { xpBottlesToMend && isReal }?.let(MendBottles::forPlayer).orEmpty()
            //?} else
            //emptyMap()
        return whenItemsReady(emptyList()) { currentItems() }.map { buildEntry(it, mend) }
    }

    private fun buildEntry(slot: Slot, mend: Map<ItemStack, Int>): Entry {
        val stack = slot.stack
        val text = infoText(stack)
        val color = if (dynamicColor && stack.isDamageableItem &&
            (extraInfo == DURABILITY || extraInfo == DURABILITY_PERCENT)
        ) {
            durabilityColor(durabilityPercent(stack))
        } else {
            textColor
        }
        val count = when {
            stack in mend -> mend[stack].toString()

            //~ if = 1.8.9 'Items.BOW || stack.item == Items.CROSSBOW)' -> 'Items.BOW)'
            showArrowCount && (stack.item == Items.BOW || stack.item == Items.CROSSBOW) -> arrowCount().toString()

            //~ if = 1.8.9 'carried(stack.item)' -> 'carried(stack)'
            countHeld && slot.inHand -> carried(stack.item).takeIf { it > 1 }?.toString()

            else -> null
        }
        return Entry(stack, text, color, count)
    }

    private fun currentItems(): List<Slot> {
        var list = if (isReal) equippedItems() else exampleItems()
        if (list.isEmpty() && HudManager.isEditing) list = exampleItems()
        if (reversed) list.reverse()
        if (handsPosition != HANDS_DEFAULT) list.sortBy { it.inHand == (handsPosition == HANDS_AFTER) }
        return list
    }

    private fun exampleItems(): ArrayList<Slot> {
        val list = ArrayList<Slot>(6)
        if (showHelmet) list.add(Slot(exampleHelmet, false))
        if (showChestplate) list.add(Slot(exampleChestplate, false))
        if (showLeggings) list.add(Slot(exampleLeggings, false))
        if (showBoots) list.add(Slot(exampleBoots, false))
        if (showMainHand) list.add(Slot(exampleMainHand, true))
        //? if > 1.8.9
        if (showOffhand) list.add(Slot(exampleOffhand, true))
        return list
    }

    private fun equippedItems(): ArrayList<Slot> {
        val list = ArrayList<Slot>(6)
        val player = mc.player ?: return list

        //? if > 1.8.9 {
        fun add(slot: EquipmentSlot, inHand: Boolean = false) =
            player.getItemBySlot(slot).let { if (!it.isEmpty) list.add(Slot(it, inHand)) }
        if (showHelmet) add(EquipmentSlot.HEAD)
        if (showChestplate) add(EquipmentSlot.CHEST)
        if (showLeggings) add(EquipmentSlot.LEGS)
        if (showBoots) add(EquipmentSlot.FEET)
        if (showMainHand) add(EquipmentSlot.MAINHAND, inHand = true)
        if (showOffhand) add(EquipmentSlot.OFFHAND, inHand = true)
        //?} else {
        /*fun add(stack: ItemStack?, inHand: Boolean = false) = stack?.let { list.add(Slot(it, inHand)) }
        if (showHelmet) add(player.getArmor(3))
        if (showChestplate) add(player.getArmor(2))
        if (showLeggings) add(player.getArmor(1))
        if (showBoots) add(player.getArmor(0))
        if (showMainHand) add(player.mainHandItem, inHand = true)
        *///?}
        return list
    }

    private fun infoText(stack: ItemStack): String = when (extraInfo) {
        DURABILITY -> if (stack.isDamageableItem) (stack.maxDamage - stack.damageValue).toString() else ""

        DURABILITY_PERCENT -> if (stack.isDamageableItem) "${durabilityPercent(stack)}%" else ""

        NAME -> stack.hoverName.string

        //~ if = 1.8.9 'carried(stack.item)' -> 'carried(stack)'
        ITEM_COUNT -> carried(stack.item).toString()

        else -> ""
    }

    private fun durabilityPercent(stack: ItemStack): Int =
        (((stack.maxDamage - stack.damageValue) * 100L + stack.maxDamage - 1) / stack.maxDamage).toInt()

    private fun arrowCount(): Int {
        if (!isReal) return 64
        //? if > 1.8.9 {
        return carried(Items.ARROW) + carried(Items.SPECTRAL_ARROW) + carried(Items.TIPPED_ARROW)
        //?} else
        //return mc.player?.let { carriedCounts()[Items.ARROW to 0] } ?: 0
    }

    //~ if = 1.8.9 'item: Item' -> 'stack: ItemStack'
    private fun carried(item: Item): Int {
        if (!isReal) return 64
        if (mc.player == null) return 0
        //? if > 1.8.9 {
        return carriedCounts()[item] ?: 0
        //?} else
        //return carriedCounts()[stack.item to if (stack.item.hasCustomData()) stack.metadata else 0] ?: 0
    }

    //? if > 1.8.9 {
    private fun carriedCounts(): Map<Item, Int> = countCache ?: HashMap<Item, Int>().also { counts ->
        val inv = mc.player?.inventory
        if (inv != null) for (i in 0 until inv.containerSize) {
            val s = inv.getItem(i)
            if (!s.isEmpty) counts.merge(s.item, s.count, Int::plus)
        }
        countCache = counts
    }
    //?} else {
    /*private fun carriedCounts(): Map<Pair<Item, Int>, Int> = countCache ?: HashMap<Pair<Item, Int>, Int>().also { counts ->
        val inv = mc.player?.inventory
        if (inv != null) for (i in 0 until inv.containerSize) {
            val s = inv.getItem(i) ?: continue
            counts.merge(s.item to if (s.item.hasCustomData()) s.metadata else 0, s.count, Int::plus)
        }
        countCache = counts
    }
    *///?}

    private fun durabilityColor(percent: Int): Int {
        val p = percent.coerceIn(0, 100) / 100f
        val empty = emptyDurabilityColor.argb
        val full = fullDurabilityColor.argb
        fun lerp(shift: Int): Int {
            val from = (empty shr shift) and 0xFF
            val to = (full shr shift) and 0xFF
            return (from + (to - from) * p).roundToInt().coerceIn(0, 255) shl shift
        }
        return lerp(24) or lerp(16) or lerp(8) or lerp(0)
    }

    @Composable
    override fun Content() {
        rev.intValue
        val list = entries.value
        if (list.isEmpty()) return
        if (style == VANILLA) {
            VanillaContent(list)
            return
        }
        val modifier = hudBackground().padding(padLeft, padTop, padRight, padBottom)

        NodeBox(modifier = modifier) {
            if (direction == HORIZONTAL) {
                NodeRow(gap = padding) {
                    for (entry in list) Entry(entry, PolyAlign.Center)
                }
            } else {
                val rowAlign = when (textPosition) {
                    RIGHT -> PolyAlign.Left
                    LEFT -> PolyAlign.Right
                    else -> PolyAlign.Center
                }
                NodeColumn(gap = padding) {
                    for (entry in list) Entry(entry, rowAlign)
                }
            }
        }
    }

    /**
     * The items laid out as a vanilla hotbar. Extra info would break the strip in half if it sat
     * between two slots, so it goes outside it instead: above or below a hotbar running across, and
     * beside one running down.
     */
    @Composable
    private fun VanillaContent(list: List<Entry>) {
        rev.intValue
        val horizontal = direction == HORIZONTAL
        val length = hotbarStripLength(list.size)
        val thickness = HOTBAR_THICKNESS
        val stripWidth = if (horizontal) length else thickness
        val stripHeight = if (horizontal) thickness else length

        val labels = list.map { if (it.text.isEmpty()) 0f else textWidth(it.text) }
        val labelled = labels.any { it > 0f }
        val labelWidth = labels.max()
        val labelHeight = if (labelled) textHeight() else 0f
        val textFirst = textPosition == LEFT || textPosition == ABOVE
        val gap = if (labelled) TEXT_GAP else 0f

        fun slotCenter(index: Int) = HOTBAR_ITEM_INSET + ITEM_SIZE / 2f + index * HOTBAR_SLOT

        // how far centred labels stick out past either end of the strip
        val before = if (!horizontal) 0f else labels.indices.maxOf { if (labels[it] > 0f) maxOf(0f, labels[it] / 2f - slotCenter(it)) else 0f }
        val after = if (!horizontal) 0f else labels.indices.maxOf { if (labels[it] > 0f) maxOf(0f, slotCenter(it) + labels[it] / 2f - stripWidth) else 0f }

        val stripX = when {
            horizontal -> before
            textFirst -> labelWidth + gap
            else -> 0f
        }
        val stripY = if (horizontal && textFirst) labelHeight + gap else 0f
        val width = if (horizontal) before + stripWidth + after else stripWidth + gap + labelWidth
        val height = if (horizontal) stripHeight + gap + labelHeight else stripHeight

        NodeBox(modifier = PolyModifier.size(width, height)) {
            NodeCanvas(PolyModifier.absoluteAt(stripX, stripY).size(stripWidth, stripHeight)) { x, y, _, _ ->
                VanillaTextures.hotbar()?.drawHotbar(this, x, y, list.size, !horizontal, 1f)
            }

            for ((index, entry) in list.withIndex()) {
                val along = HOTBAR_ITEM_INSET + index * HOTBAR_SLOT
                val across = HOTBAR_ITEM_INSET
                ItemIcon(
                    entry.stack,
                    size = ITEM_SIZE,
                    decorations = showDecorations,
                    countOverride = entry.count,
                    modifier = PolyModifier.absoluteAt(
                        stripX + if (horizontal) along else across,
                        stripY + if (horizontal) across else along,
                    ),
                )

                val label = labels[index]
                if (label <= 0f) continue
                val infoX = when {
                    horizontal -> stripX + slotCenter(index) - label / 2f
                    textFirst -> labelWidth - label
                    else -> stripX + stripWidth + gap
                }
                val infoY = when {
                    !horizontal -> stripY + slotCenter(index) - labelHeight / 2f
                    textFirst -> 0f
                    else -> stripY + stripHeight + gap
                }
                Info(entry, PolyModifier.absoluteAt(infoX, infoY))
            }
        }
    }

    private fun textWidth(text: String): Float = if (font == Font.Minecraft) {
        McFontQueue.measureTextWidth(applyCase(text), textScale)
    } else {
        PolyFont(getPoppinsFontName(), FONT_SIZE * textScale).measureTextWidth(applyCase(text))
    }

    private fun textHeight(): Float = if (font == Font.Minecraft) {
        McFontQueue.measureTextHeight(textScale)
    } else {
        PolyFont(getPoppinsFontName(), FONT_SIZE * textScale).metrics.let { it.descent - it.ascent }
    }

    @Composable
    private fun Entry(entry: Entry, align: PolyAlign) {
        rev.intValue
        val gap = if (entry.text.isEmpty()) 0f else TEXT_GAP
        val modifier = PolyModifier.align(align)
        val textFirst = textPosition == LEFT || textPosition == ABOVE
        val stacked = textPosition == ABOVE || textPosition == BELOW

        val body: @Composable () -> Unit = {
            if (textFirst && entry.text.isNotEmpty()) Info(entry)
            ItemIcon(
                entry.stack,
                size = ITEM_SIZE,
                decorations = showDecorations,
                countOverride = entry.count,
                modifier = PolyModifier.align(PolyAlign.Center),
            )
            if (!textFirst && entry.text.isNotEmpty()) Info(entry)
        }

        if (stacked) {
            NodeColumn(gap = gap, modifier = modifier, content = body)
        } else {
            NodeRow(gap = gap, modifier = modifier, content = body)
        }
    }

    @Composable
    private fun Info(entry: Entry, modifier: PolyModifier = PolyModifier.align(PolyAlign.Center)) {
        val color = PolyColor(entry.textColor, textChroma, textChromaSpeed)
        val text = applyCase(entry.text)
        if (font == Font.Minecraft) {
            NodeMcText(text, color = color, shadow = showShadow, scale = textScale, modifier = modifier)
        } else {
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

    override fun onCloned() {
        entries = mutableStateOf(emptyList())
        rev = mutableIntStateOf(0)
    }
}
