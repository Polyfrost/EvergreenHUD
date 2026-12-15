@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import net.minecraft.client.Minecraft
//? if > 1.8.9 {
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.Item
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.EnchantmentHelper
//?} else {
/*import net.minecraft.client.resource.language.I18n
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
*///?}
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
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
import org.polyfrost.evergreenhud.client.hud.potion.PotionEffectsHud
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.toTextRuns
import org.polyfrost.oneconfig.api.config.v1.annotations.Checkbox
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.HudText
import org.polyfrost.oneconfig.api.hud.v1.TextRun
import org.polyfrost.oneconfig.api.hud.v1.plainText
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.evergreenhud.client.utils.SpacedTextHud

private val AQUA = PolyColor(0xFF55FFFF.toInt())
private val GRAY = PolyColor(0xFFAAAAAA.toInt())

private const val HELD_ITEM_NAME_OFFSET = 59f
private const val LINE_GAP = 2f
private const val FONT_SIZE = 8f

private const val LEVEL_DEFAULT = 0
private const val LEVEL_ROMAN = 1

private val PLACEHOLDER_LINES = listOf(
    listOf(TextRun("Item Lore HUD", AQUA)),
    listOf(TextRun("Hold an item with lore", GRAY)),
)

class LoreHud : SpacedTextHud(
    id = "lore.json",
    title = "Item Lore",
    category = Category.INFO,
    prefix = "",
) {
    @Switch(title = "Show Item Name")
    var showName = true

    @Switch(title = "Show Enchantments")
    var showEnchantments = false

    @RadioButton(title = "Enchantment Levels", options = ["Default", "Roman", "Arabic"])
    var levelStyle = LEVEL_DEFAULT

    @Checkbox(title = "Remove Empty Lines")
    var removeEmptyLines = true

    @Number(title = "Max Lines", min = 0f, max = 50f)
    var maxLines = 0

    private val ItemStack.isNameShown: Boolean
        //~ if = 1.8.9 'has(DataComponents.CUSTOM_NAME)' -> 'hasCustomHoverName()'
        get() = has(DataComponents.CUSTOM_NAME)

    private var currentLines: List<List<TextRun>> = emptyList()
    private var hasLore = false
    private var linesState: MutableState<List<List<TextRun>>> = mutableStateOf(emptyList())

    private var tickHandler: EventHandler<*>? = null

    override fun defaultPosition(): Pair<Float, Float> =
        (HudManager.guiScreenWidth - scaledWidth) / 2f to
            HudManager.guiScreenHeight - HELD_ITEM_NAME_OFFSET - scaledHeight

    override fun setup() {
        super.setup()
        if (isReal) {
            updateWhenChanged("showName")
            updateWhenChanged("showEnchantments")
            updateWhenChanged("levelStyle")
            updateWhenChanged("removeEmptyLines")
            updateWhenChanged("maxLines")
            for (option in listOf("prefix", "suffix", "brackets")) hideIf(option) { true }
            hideIf("levelStyle") { !showEnchantments }
            tickHandler = eventHandler { _: TickEvent.End ->
                if (!hidden || HudManager.isEditing) theItem = Minecraft.getInstance().player?.mainHandItem
            }
        }
    }

    override fun updateFrequency(): Long = if (isReal) Long.MAX_VALUE else -1L

    override fun remove() {
        tickHandler?.unregister()
        tickHandler = null
    }

    var theItem: ItemStack? = null
        set(value) {
            val old = field
            if (old == null && value == null) return
            if (old != null && value != null && ItemStack.matches(old, value)) return
            field = value?.copy()
            updateAndRecalculate()
        }

    @Composable
    override fun Content() {
        val lines = linesState.value
        if (staticWidth) HudText(lines) else CenteredText(lines)
    }

    @Composable
    private fun CenteredText(lines: List<List<TextRun>>) {
        NodeBox(modifier = hudBackground().padding(padLeft, padTop, padRight, padBottom)) {
            NodeColumn(gap = LINE_GAP * textScale) {
                for (line in lines) {
                    NodeRow(modifier = PolyModifier.align(PolyAlign.Center)) {
                        for (run in line) Run(run)
                    }
                }
            }
        }
    }

    @Composable
    private fun Run(run: TextRun) {
        val color = run.color ?: PolyColor(textColor, textChroma, textChromaSpeed)
        val text = applyCase(run.text)
        if (font == Font.Minecraft) {
            val style = buildString {
                if (run.bold || textBold) append("§l")
                if (run.italic || textItalic) append("§o")
                if (run.underline || textUnderline) append("§n")
            }
            NodeMcText(
                style + text,
                outlineColor = if (showShadow && fullShadow) shadowPolyColor else null,
                color = color,
                shadow = showShadow,
                scale = textScale,
            )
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

    override fun update(): Boolean {
        val lore = loreLines()
        hasLore = lore.isNotEmpty()
        currentLines = lore.ifEmpty { PLACEHOLDER_LINES }

        val result = super.update()
        linesState.value = currentLines
        return result
    }

    override fun getText(): String = currentLines.joinToString("\n") { it.plainText() }

    override fun shouldShow(): Boolean = hasLore

    private fun loreLines(): List<List<TextRun>> {
        val item = theItem ?: return emptyList()
        val out = ArrayList<List<TextRun>>()

        if (showEnchantments) item.forEachEnchantment(out::add)

        if (showName && (item.isNameShown || out.isNotEmpty())) {
            val name = item.hoverName.toTextRuns()
            if (name.plainText().isNotEmpty()) out.add(name)
        }

        var i = 0
        item.forEachLore { line ->
            if (maxLines in 1..i) return@forEachLore
            if (removeEmptyLines && line.plainText().isBlank()) return@forEachLore
            out.add(line)
            i++
        }

        return out
    }

    private inline fun ItemStack.forEachLore(consumer: (List<TextRun>) -> Unit) {
        //? if > 1.8.9 {
        val lore = this.get(DataComponents.LORE) ?: return
        for (line: Component in lore.lines) {
            consumer(line.toTextRuns())
        }
        //?} else {
        /*val display = nbt?.getCompound("display") ?: return
        val lore = display.getList("Lore", 8)
        for (i in 0 until lore.size()) {
            consumer(Component.fromLegacy(lore.getString(i)).toTextRuns())
        }
        *///?}
    }

    private inline fun ItemStack.forEachEnchantment(crossinline consumer: (List<TextRun>) -> Unit) {
        //? if > 1.8.9 {
        val enchantments = EnchantmentHelper.getEnchantmentsForCrafting(this)
        enchantments.addToTooltip(
            Item.TooltipContext.of(Minecraft.getInstance().level),
            { line ->
                val entry = enchantments.entrySet().find { Enchantment.getFullname(it.key, it.intValue) == line }
                val hasLevel = entry != null && (entry.intValue != 1 || entry.key.value().maxLevel != 1)
                val styled = line.copy()
                if (levelStyle != LEVEL_DEFAULT && hasLevel) {
                    styled.siblings[styled.siblings.lastIndex] = Component.literal(levelText(entry.intValue))
                }
                consumer(styled.toTextRuns())
            },
            TooltipFlag.NORMAL,
            //? if > 1.21.1
            this,
        )
        //?} else {
        /*for ((id, level) in EnchantmentHelper.getEnchantments(this)) {
            val enchantment = Enchantment.byId(id) ?: continue
            val name = if (levelStyle == LEVEL_DEFAULT) enchantment.getName(level)
            else "${I18n.translate(enchantment.translationKey)} ${levelText(level)}"
            consumer(listOf(TextRun(name, GRAY)))
        }
        *///?}
    }

    private fun levelText(level: Int): String =
        if (levelStyle == LEVEL_ROMAN) PotionEffectsHud.roman(level) else level.toString()

    override fun onCloned() {
        linesState = mutableStateOf(emptyList())
        tickHandler = null
    }
}
