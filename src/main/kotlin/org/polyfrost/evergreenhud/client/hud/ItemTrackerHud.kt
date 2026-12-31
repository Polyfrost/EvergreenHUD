@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//? if = 1.8.9
//import net.minecraft.world.level.block.Blocks
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.hud.item.ITEM_SIZE
import org.polyfrost.evergreenhud.client.hud.item.ItemIcon
import org.polyfrost.evergreenhud.client.hud.item.whenItemsReady
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.fastRemoveIfReversed
import org.polyfrost.evergreenhud.client.utils.mcStyled
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.math.abs

private const val TEXT_GAP = 2f
private const val FONT_SIZE = 8f

private const val BASE_PADDING = 1f

private const val RIGHT = 1

class ItemTrackerHud : Hud(
    id = "item_tracker.json",
    title = "Item Tracker",
    category = Category.PLAYER,
) {
    private companion object {
        //~ if = 1.8.9 'Items.COBBLESTONE' -> 'Item.byBlock(Blocks.COBBLESTONE)'
        private val EXAMPLE = listOf(Items.DIAMOND to 3, Items.COBBLESTONE to 64, Items.ARROW to -1)
    }

    @Slider(title = "evergreenhud.item_tracker.display_time", description = "evergreenhud.item_tracker.display_time.description", min = 1F, max = 30F, step = 1F)
    var displayTime = 5f

    @Slider(title = "evergreenhud.item_tracker.max_entries", min = 1F, max = 10F, step = 1F)
    var maxEntries = 5

    @Switch(title = "evergreenhud.item_tracker.show_icon")
    var showIcon = true

    @Switch(title = "evergreenhud.item_tracker.show_name")
    var showName = true

    @Switch(title = "evergreenhud.item_tracker.newest_first", description = "evergreenhud.item_tracker.newest_first.description")
    var newestFirst = true

    @Switch(
        title = "evergreenhud.item_tracker.combine",
        description = "evergreenhud.item_tracker.combine.description",
    )
    var combine = true

    @Switch(
        title = "evergreenhud.item_tracker.track_containers",
        description = "evergreenhud.item_tracker.track_containers.description",
    )
    var trackContainers = false

    @Slider(title = "evergreenhud.item_tracker.spacing", min = 0F, max = 10F, step = 1F)
    var spacing = 1f

    @RadioButton(title = "evergreenhud.item_tracker.text_position", options = ["evergreenhud.item_tracker.text_position.option.left", "evergreenhud.item_tracker.text_position.option.right"])
    var textPosition = RIGHT

    @Color(title = "evergreenhud.item_tracker.gained_color")
    var gainedColor = PolyColor(0xFF55FF55.toInt())

    @Color(title = "evergreenhud.item_tracker.lost_color")
    var lostColor = PolyColor(0xFFFF5555.toInt())

    private data class Key(val item: Item, val meta: Int = 0) {
        //? if > 1.8.9 {
        fun stack() = ItemStack(item)
        //?} else
        //fun stack() = ItemStack(item, 1, meta)
    }

    private class Change(val key: Key, val stack: ItemStack, var amount: Int, var time: Long)

    private class Entry(val stack: ItemStack, val amount: String, val name: String, val color: Int)

    private var changes = ArrayList<Change>()
    private var counts: HashMap<Key, Int>? = null
    private var trackedPlayer: LocalPlayer? = null

    private var entries = mutableStateOf<List<Entry>>(emptyList())

    private var rev = mutableIntStateOf(0)

    private var tickHandler: EventHandler<*>? = null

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
        if (!isReal) return
        tickHandler = eventHandler { _: TickEvent.End ->
            track()
            if (!hidden || HudManager.isEditing) updateAndRecalculate()
        }
        for (option in listOf("spacing", "textPosition", "showIcon")) {
            addCallback(option) { rev.intValue++ }
        }
    }

    override fun updateFrequency(): Long = if (isReal) Long.MAX_VALUE else -1L

    override fun remove() {
        tickHandler?.unregister()
        tickHandler = null
    }

    private fun track() {
        val player = mc.player
        if (player == null) {
            counts = null
            trackedPlayer = null
            if (changes.isNotEmpty()) changes.clear()
            return
        }

        prune()

        if (player !== trackedPlayer) {
            trackedPlayer = player
            counts = snapshot(player)
            return
        }

        val next = snapshot(player)
        val previous = counts
        counts = next
        if (previous == null) return
        if (!trackContainers && player.containerMenu !== player.inventoryMenu) return

        for ((key, count) in next) {
            val delta = count - (previous[key] ?: 0)
            if (delta != 0) record(key, delta)
        }
        for ((key, count) in previous) {
            if (key !in next) record(key, -count)
        }
    }

    private fun snapshot(player: LocalPlayer): HashMap<Key, Int> {
        val counts = HashMap<Key, Int>()
        val inventory = player.inventory
        for (slot in 0 until inventory.containerSize) {
            val stack = inventory.getItem(slot)
            //~ if = 1.8.9 'stack.isEmpty' -> 'stack == null || stack.isEmpty'
            if (stack.isEmpty) continue
            //? if > 1.8.9 {
            val key = Key(stack.item)
            //?} else
            //val key = Key(stack.item, if (stack.item.hasCustomData()) stack.metadata else 0)
            counts[key] = (counts[key] ?: 0) + stack.count
        }
        return counts
    }

    private fun record(key: Key, delta: Int) {
        val now = System.nanoTime()
        if (combine) {
            val existing = changes.lastOrNull { it.key == key }
            if (existing != null) {
                existing.amount += delta
                existing.time = now
                if (existing.amount == 0) changes.remove(existing)
                return
            }
        }
        changes.add(Change(key, key.stack(), delta, now))
        trim()
    }

    private fun prune() {
        if (changes.isEmpty()) return
        val now = System.nanoTime()
        val lifetime = (displayTime.coerceAtLeast(0f) * 1_000_000_000L).toLong()
        changes.fastRemoveIfReversed { now - it.time > lifetime }
        trim()
    }

    private fun trim() {
        val limit = maxEntries.coerceAtLeast(1)
        while (changes.size > limit) changes.removeAt(0)
    }

    override fun update(): Boolean {
        prune()
        val next = whenItemsReady(emptyList()) { buildEntries() }
        val current = entries.value
        if (next.size == current.size && next.zip(current).all { (a, b) -> a.sameAs(b) }) return false
        entries.value = next
        return true
    }

    private fun Entry.sameAs(other: Entry): Boolean =
        amount == other.amount && name == other.name && color == other.color &&
            ItemStack.matches(stack, other.stack)

    private fun buildEntries(): List<Entry> {
        val list = if (!isReal || (HudManager.isEditing && changes.isEmpty())) {
            EXAMPLE.take(maxEntries.coerceAtLeast(1)).map { (item, amount) -> entry(ItemStack(item), amount) }
        } else {
            changes.map { entry(it.stack, it.amount) }
        }
        return if (newestFirst) list.asReversed() else list
    }

    private fun entry(stack: ItemStack, amount: Int): Entry {
        val text = (if (amount > 0) "+" else "-") + abs(amount)
        val name = if (showName) stack.hoverName.string else ""
        return Entry(stack, text, name, if (amount > 0) gainedColor.argb else lostColor.argb)
    }

    @Composable
    override fun Content() {
        rev.intValue
        val list = entries.value
        if (list.isEmpty()) return
        val textSidePadding = if (showIcon) TEXT_GAP else BASE_PADDING
        val leftPadding = if (showIcon && textPosition == RIGHT) BASE_PADDING else textSidePadding
        val rightPadding = if (showIcon && textPosition != RIGHT) BASE_PADDING else textSidePadding
        val modifier = hudBackground().padding(
            padLeft + leftPadding,
            padTop + BASE_PADDING,
            padRight + rightPadding,
            padBottom + BASE_PADDING,
        )
        val rowAlign = if (textPosition == RIGHT) PolyAlign.Left else PolyAlign.Right

        NodeBox(modifier = modifier) {
            NodeColumn(gap = spacing) {
                for (entry in list) Entry(entry, rowAlign)
            }
        }
    }

    @Composable
    private fun Entry(entry: Entry, align: PolyAlign) {
        rev.intValue
        NodeRow(gap = if (showIcon) TEXT_GAP else 0f, modifier = PolyModifier.align(align)) {
            if (textPosition != RIGHT) Text(entry)
            if (showIcon) {
                ItemIcon(
                    entry.stack,
                    size = ITEM_SIZE,
                    decorations = false,
                    modifier = PolyModifier.align(PolyAlign.Center),
                )
            }
            if (textPosition == RIGHT) Text(entry)
        }
    }

    @Composable
    private fun Text(entry: Entry) {
        NodeRow(
            gap = if (entry.name.isEmpty()) 0f else TEXT_GAP * textScale,
            modifier = PolyModifier.align(PolyAlign.Center),
        ) {
            Label(entry.amount, entry.color)
            if (entry.name.isNotEmpty()) Label(entry.name, textColor)
        }
    }

    @Composable
    private fun Label(raw: String, argb: Int) {
        val text = applyCase(raw)
        val color = PolyColor(argb, textChroma, textChromaSpeed)
        val modifier = PolyModifier.align(PolyAlign.Center)
        if (font == Font.Minecraft) {
            NodeMcText(mcStyled(text), color = color, shadow = showShadow, scale = textScale, modifier = modifier)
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
        changes = ArrayList()
        counts = null
        trackedPlayer = null
        tickHandler = null
        entries = mutableStateOf(emptyList())
        rev = mutableIntStateOf(0)
    }
}
