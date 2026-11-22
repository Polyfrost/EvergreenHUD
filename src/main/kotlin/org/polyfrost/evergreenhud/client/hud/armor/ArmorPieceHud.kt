@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.armor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
//? if > 1.8.9
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.absoluteAt
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_BORDER
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_ITEM_INSET
import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_THICKNESS
import org.polyfrost.evergreenhud.client.hud.item.HotbarSeams
import org.polyfrost.evergreenhud.client.hud.item.ITEM_SIZE
import org.polyfrost.evergreenhud.client.hud.item.ItemIcon
import org.polyfrost.evergreenhud.client.hud.item.VanillaTextures
import org.polyfrost.evergreenhud.client.hud.item.hotbarStripLength
import org.polyfrost.evergreenhud.client.hud.item.whenItemsReady
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Properties.ktProperty
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudGroups
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val PENDING_LAYOUT = "pendingLayout"
private const val PENDING_GAP = "pendingGap"
private const val MIGRATION_BATCH = "migrationBatch"

private const val TEXT_GAP = 2f
private const val FONT_SIZE = 8f

private const val CUSTOM = 0
internal const val VANILLA = 1

private val HOTBAR_WIDTH = hotbarStripLength(9)

private const val NO_EXTRA_INFO = 0
private const val DURABILITY = 1
private const val DURABILITY_PERCENT = 2
private const val NAME = 3
private const val ITEM_COUNT = 4

internal const val TEXT_LEFT = 0
internal const val TEXT_RIGHT = 1
internal const val TEXT_ABOVE = 2
internal const val TEXT_BELOW = 3

abstract class ArmorPieceHud(val piece: ArmorPiece) : Hud(
    id = "armor-${piece.key}.json",
    title = piece.title,
    category = Category.PLAYER,
) {
    @RadioButton(
        title = "Style",
        description = "Vanilla draws the items in a hotbar, taken from your resource pack.",
        options = ["Custom", "Vanilla"],
    )
    var style = CUSTOM

    @Switch(title = "Item Decorations", description = "Vanilla durability bar and stack count.")
    var showDecorations = true

    @Switch(
        title = "Bow Arrow Count",
        description = "Show the number of arrows you carry on a held bow, where the stack count would be.",
    )
    var showArrowCount = true

    @Switch(
        title = "Held Item Count",
        description = "Show how many of the held item you carry, where the stack count would be.",
    )
    var countHeld = false

    @Dropdown(title = "Extra Info", options = ["None", "Durability", "Durability %", "Item Name", "Item Count"])
    var extraInfo = NO_EXTRA_INFO

    @Dropdown(title = "Text Position", options = ["Left", "Right", "Above", "Below"])
    var textPosition = TEXT_RIGHT

    @Switch(title = "Dynamic Durability Color", description = "Fade the durability text between two colors as the item wears down.")
    var dynamicColor = false

    @Color(title = "Full Durability Color")
    var fullDurabilityColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "Empty Durability Color")
    var emptyDurabilityColor = PolyColor(0xFFFF5555.toInt())

    private var pendingLayout = -1

    private var pendingGap = ArmorLayout.DEFAULT_GAP

    private var migrationBatch = ""

    private class Entry(val stack: ItemStack, val text: String, val textColor: Int, val count: String?)

    private var entry = mutableStateOf<Entry?>(null)

    private var rev = mutableStateOf(0)

    private var updated = false

    private var appliedSeams = HotbarSeams.NONE

    //? if > 1.8.9 {
    private var countCache: Map<Item, Int>? = null
    //?} else
    //private var countCache: Map<Pair<Item, Int>, Int>? = null

    private fun presetPieces(): List<ArmorPieceHud> {
        val current = group ?: return emptyList()
        val preset = HudGroups.presetOf(current) ?: return current.huds.filterIsInstance<ArmorPieceHud>()
        return HudGroups.presetMembers(current, preset).filterIsInstance<ArmorPieceHud>()
    }

    internal fun isVanilla(): Boolean = style == VANILLA

    internal fun nominalSize(vertical: Boolean = chainVertical()): Pair<Float, Float> {
        if (style == VANILLA) {
            val layout = vanillaLayout(infoText(piece.example), labelSide(vertical))
            return layout.width * effectiveScale to layout.height * effectiveScale
        }
        val label = infoText(piece.example)
        val labelWidth = if (label.isEmpty()) 0f else textWidth(label)
        val labelHeight = if (labelWidth > 0f) textHeight() else 0f
        val gap = if (labelWidth > 0f) TEXT_GAP else 0f
        val stacked = textPosition == TEXT_ABOVE || textPosition == TEXT_BELOW
        val width = if (stacked) maxOf(ITEM_SIZE, labelWidth) else ITEM_SIZE + gap + labelWidth
        val height = if (stacked) ITEM_SIZE + gap + labelHeight else maxOf(ITEM_SIZE, labelHeight)
        return (width + padLeft + padRight) * effectiveScale to (height + padTop + padBottom) * effectiveScale
    }

    internal fun rowStart(): Pair<Float, Float> {
        val (width, height) = nominalSize(vertical = false)
        val hotbarLeft = (HudManager.guiScreenWidth - HOTBAR_WIDTH) / 2f
        val x = if (mainHandOnRight()) hotbarLeft + HOTBAR_WIDTH else hotbarLeft - width
        return x to HudManager.guiScreenHeight - height
    }

    override fun defaultPosition(): Pair<Float, Float> {
        val (x, y) = rowStart()
        val offset = nominalSize(vertical = false).first * piece.ordinal
        return (if (mainHandOnRight()) x + offset else x - offset) to y
    }

    //? if > 1.8.9 {
    internal fun mainHandOnRight(): Boolean = mc.options?.mainHand()?.get() != HumanoidArm.LEFT
    //?} else
    //internal fun mainHandOnRight(): Boolean = true

    override fun hasBackground(): Boolean = style != VANILLA

    override fun canMergeBackground(): Boolean = true

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean {
        val schemaMigrated = migrateHudSchema(saved) { from ->
            if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
        }
        return restorePendingLayout(saved) or schemaMigrated
    }

    private fun restorePendingLayout(saved: Tree): Boolean {
        val layout = saved.getProp(PENDING_LAYOUT)?.getAs<Number?>()?.toInt() ?: return false
        if (layout < 0) return false
        val tree = tree ?: return false
        pendingLayout = layout
        pendingGap = saved.getProp(PENDING_GAP)?.getAs<Number?>()?.toFloat() ?: ArmorLayout.DEFAULT_GAP
        migrationBatch = saved.getProp(MIGRATION_BATCH)?.getAs<String?>().orEmpty()
        tree[PENDING_LAYOUT] = ktProperty(::pendingLayout).apply { addDisplayCondition { Property.Display.HIDDEN } }
        tree[PENDING_GAP] = ktProperty(::pendingGap).apply { addDisplayCondition { Property.Display.HIDDEN } }
        tree[MIGRATION_BATCH] = ktProperty(::migrationBatch).apply { addDisplayCondition { Property.Display.HIDDEN } }
        return true
    }

    override fun shouldShow(): Boolean = entry.value != null

    override fun collapsesWhenNotShown(): Boolean = true

    override fun setup() {
        if (isReal) {
            hideIf("fullDurabilityColor") { !dynamicColor }
            hideIf("emptyDurabilityColor") { !dynamicColor }
            hideIf("showArrowCount") { !piece.inHand }
            hideIf("countHeld") { !piece.inHand }
            for (option in listOf("textPosition", "showDecorations")) {
                addCallback(option) { rev.value++ }
            }
            addCallback("style") { directGroupPieces().forEach { it.rev.value++ } }
            hideIf("textPosition") { style == VANILLA }
            for (option in listOf("style", "textPosition", "extraInfo", "showBackground", "mergeBackground")) {
                addCallback(option) { ArmorLayout.rechain(presetPieces()) }
            }
        }
    }

    override fun updateFrequency(): Long = if (isReal) 50.milliseconds.inWholeNanoseconds else -1L

    override fun update(): Boolean {
        if (isReal) applyPendingLayout()
        val changed = refreshEntry()
        updated = true
        return changed
    }

    private fun refreshEntry(): Boolean {
        countCache = null
        val next = buildEntry()
        val current = entry.value
        if (next == null || current == null) {
            if (next === current) return false
        } else if (next.sameAs(current)) {
            return false
        }
        entry.value = next
        return true
    }

    private fun settled(): Boolean =
        hidden || (updated && (!shouldShow() || renderedW > 0f && renderedH > 0f))

    private fun applyPendingLayout() {
        if (pendingLayout < 0) return
        val batch = HudManager.activeInstances.filterIsInstance<ArmorPieceHud>()
            .filter { it.groupPath == groupPath && it.migrationBatch == migrationBatch && it.pendingLayout >= 0 }
            .sortedBy { it.piece.ordinal }
        val visible = batch.filter { !it.hidden }
        if (visible.firstOrNull() !== this || !visible.all { it.settled() } || visible.none { it.shouldShow() }) return

        val root = batch.first()
        val point = if (root.anchorParent != null) root.effectiveSelfAnchorPoint else root.effectiveGrowthAnchor
        val pinX = root.anchorPointX(point)
        val pinY = root.anchorPointY(point)
        val vertical = pendingLayout and ArmorLayout.VERTICAL_BIT != 0
        ArmorLayout.chain(
            batch,
            vertical = vertical,
            reversed = pendingLayout and ArmorLayout.REVERSED_BIT != 0,
            gap = ArmorLayout.gap(batch, vertical, pendingGap),
        )
        val bounds = HudGroups.bounds(batch) ?: return
        ArmorLayout.shift(
            root,
            pinX - (bounds[0] + ArmorLayout.fractionX(point) * bounds[2]),
            pinY - (bounds[1] + ArmorLayout.fractionY(point) * bounds[3]),
        )
        for (hud in batch) {
            hud.pendingLayout = -1
            hud.pendingGap = ArmorLayout.DEFAULT_GAP
            hud.migrationBatch = ""
            hud.tree?.let { tree ->
                tree.remove(PENDING_LAYOUT)
                tree.remove(PENDING_GAP)
                tree.remove(MIGRATION_BATCH)
                ConfigManager.active().save(tree.id)
            }
        }
    }

    private fun Entry.sameAs(other: Entry): Boolean =
        text == other.text && textColor == other.textColor && count == other.count &&
            ItemStack.matches(stack, other.stack)

    private fun buildEntry(): Entry? = whenItemsReady(null) {
        val stack = currentStack() ?: return@whenItemsReady null
        val text = infoText(stack)
        val color = if (dynamicColor && stack.isDamageableItem &&
            (extraInfo == DURABILITY || extraInfo == DURABILITY_PERCENT)
        ) {
            durabilityColor(durabilityPercent(stack))
        } else {
            textColor
        }
        val count = when {
            //~ if = 1.8.9 'Items.BOW || stack.item == Items.CROSSBOW)' -> 'Items.BOW)'
            showArrowCount && (stack.item == Items.BOW || stack.item == Items.CROSSBOW) -> arrowCount().toString()
            //~ if = 1.8.9 'carried(stack.item)' -> 'carried(stack)'
            countHeld && piece.inHand -> carried(stack.item).takeIf { it > 1 }?.toString()
            else -> null
        }
        Entry(stack, text, color, count)
    }

    private fun currentStack(): ItemStack? =
        (if (isReal) piece.equipped() else null) ?: piece.example.takeIf { !isReal || HudManager.isEditing }

    private fun infoText(stack: ItemStack): String = when (extraInfo) {
        DURABILITY -> if (stack.isDamageableItem) (stack.maxDamage - stack.damageValue).toString() else ""
        DURABILITY_PERCENT -> if (stack.isDamageableItem) "${durabilityPercent(stack)}%" else ""
        NAME -> stack.hoverName.string
        //~ if = 1.8.9 'carried(stack.item)' -> 'carried(stack)'
        ITEM_COUNT -> carried(stack.item).toString()
        else -> ""
    }

    private fun durabilityPercent(stack: ItemStack): Int =
        ceil((stack.maxDamage - stack.damageValue).toFloat() / stack.maxDamage.toFloat() * 100f).toInt()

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
        rev.value
        val current = entry.value ?: return
        if (style == VANILLA) {
            VanillaContent(current)
            return
        }
        NodeBox(modifier = hudBackground().padding(padLeft, padTop, padRight, padBottom)) {
            Entry(current, PolyAlign.Center)
        }
    }

    private fun chainVertical(): Boolean {
        val pieces = presetPieces()
        return pieces.size >= 2 && ArmorLayout.isVerticalChain(pieces)
    }

    internal fun labelSide(vertical: Boolean): Int = when {
        style != VANILLA -> textPosition
        vertical -> TEXT_RIGHT
        else -> TEXT_BELOW
    }

    internal fun labelOverflowsStrip(): Boolean =
        vanillaLayout(infoText(piece.example), TEXT_BELOW).width > hotbarStripLength(1)

    private fun drawnStripRect(): FloatArray? {
        if (style != VANILLA || entry.value == null) return null
        val layout = vanillaLayout(entry.value?.text.orEmpty(), labelSide(chainVertical()))
        val applied = if (isDrawn()) appliedSeams else HotbarSeams.NONE
        val strip = floatArrayOf(
            x + layout.stripX * effectiveScale,
            y + layout.stripY * effectiveScale,
            hotbarStripLength(1) * effectiveScale,
            HOTBAR_THICKNESS * effectiveScale,
        )
        return drawnRect(strip, applied, HOTBAR_BORDER * effectiveScale)
    }

    private fun isDrawn(): Boolean = HudManager.isEditing || (!hidden && !isCollapsed)

    private fun directGroupPieces(): List<ArmorPieceHud> =
        group?.directHuds?.filterIsInstance<ArmorPieceHud>() ?: listOf(this)

    private fun nearestDrawnParent(pieces: List<ArmorPieceHud>): ArmorPieceHud? {
        var parent = anchorParent as? ArmorPieceHud
        var steps = pieces.size
        while (parent != null && !parent.isDrawn() && steps-- > 0) parent = parent.anchorParent as? ArmorPieceHud
        return parent?.takeIf { it.isDrawn() }
    }

    private fun vanillaNeighbours(): List<ArmorPieceHud> {
        val pieces = directGroupPieces()
        val parent = nearestDrawnParent(pieces)
        return pieces.filter {
            it !== this && it.isDrawn() && it.style == VANILLA &&
                (it === parent || it.nearestDrawnParent(pieces) === this)
        }
    }

    private class VanillaLayout(
        val width: Float,
        val height: Float,
        val stripX: Float,
        val stripY: Float,
        val labelX: Float,
        val labelY: Float,
    )

    private fun vanillaLayout(text: String, side: Int): VanillaLayout {
        val stripWidth = hotbarStripLength(1)
        val stripHeight = HOTBAR_THICKNESS
        val reservesLabel = extraInfo != NO_EXTRA_INFO
        val labelWidth = if (text.isEmpty()) 0f else textWidth(text)
        val labelHeight = if (reservesLabel) textHeight() else 0f
        val gap = if (reservesLabel) TEXT_GAP else 0f
        val stacked = side == TEXT_ABOVE || side == TEXT_BELOW
        val width = if (stacked) maxOf(stripWidth, labelWidth) else stripWidth + gap + labelWidth
        val height = if (stacked) stripHeight + gap + labelHeight else maxOf(stripHeight, labelHeight)
        return VanillaLayout(
            width = width,
            height = height,
            stripX = when {
                side == TEXT_LEFT -> labelWidth + gap
                stacked -> (width - stripWidth) / 2f
                else -> 0f
            },
            stripY = when {
                side == TEXT_ABOVE -> labelHeight + gap
                stacked -> 0f
                else -> (height - stripHeight) / 2f
            },
            labelX = when (side) {
                TEXT_LEFT -> 0f
                TEXT_RIGHT -> stripWidth + gap
                else -> (width - labelWidth) / 2f
            },
            labelY = when (side) {
                TEXT_ABOVE -> 0f
                TEXT_BELOW -> stripHeight + gap
                else -> (height - labelHeight) / 2f
            },
        )
    }

    @Composable
    private fun VanillaContent(entry: Entry) {
        rev.value
        val strip = drawnStripRect() ?: return
        val edges = seams(strip, vanillaNeighbours().mapNotNull { it.drawnStripRect() }, effectiveScale)
        appliedSeams = edges
        val layout = vanillaLayout(entry.text, labelSide(chainVertical()))
        val cutX = if (edges.cutLeft) HOTBAR_BORDER else 0f
        val cutY = if (edges.cutTop) HOTBAR_BORDER else 0f
        val boxWidth = layout.width - cutX - (if (edges.cutRight) HOTBAR_BORDER else 0f)
        val boxHeight = layout.height - cutY - (if (edges.cutBottom) HOTBAR_BORDER else 0f)
        val stripX = layout.stripX - cutX
        val stripY = layout.stripY - cutY

        NodeBox(modifier = PolyModifier.size(boxWidth, boxHeight)) {
            NodeCanvas(PolyModifier.absoluteAt(stripX, stripY).size(hotbarStripLength(1), HOTBAR_THICKNESS)) { x, y, _, _ ->
                VanillaTextures.hotbar()?.drawHotbarSlot(this, x, y, 1f, edges)
            }
            ItemIcon(
                entry.stack,
                size = ITEM_SIZE,
                decorations = showDecorations,
                countOverride = entry.count,
                modifier = PolyModifier.absoluteAt(
                    stripX + HOTBAR_ITEM_INSET,
                    stripY + HOTBAR_ITEM_INSET,
                ),
            )
            if (entry.text.isNotEmpty()) Info(entry, PolyModifier.absoluteAt(layout.labelX - cutX, layout.labelY - cutY))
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
        rev.value
        val gap = if (entry.text.isEmpty()) 0f else TEXT_GAP
        val modifier = PolyModifier.align(align)
        val textFirst = textPosition == TEXT_LEFT || textPosition == TEXT_ABOVE
        val stacked = textPosition == TEXT_ABOVE || textPosition == TEXT_BELOW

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
        entry = mutableStateOf(null)
        rev = mutableStateOf(0)
    }
}

class ArmorHelmetHud : ArmorPieceHud(ArmorPiece.HELMET)

class ArmorChestplateHud : ArmorPieceHud(ArmorPiece.CHESTPLATE)

class ArmorLeggingsHud : ArmorPieceHud(ArmorPiece.LEGGINGS)

class ArmorBootsHud : ArmorPieceHud(ArmorPiece.BOOTS)

class ArmorMainHandHud : ArmorPieceHud(ArmorPiece.MAIN_HAND)

//? if > 1.8.9
class ArmorOffHandHud : ArmorPieceHud(ArmorPiece.OFF_HAND)
