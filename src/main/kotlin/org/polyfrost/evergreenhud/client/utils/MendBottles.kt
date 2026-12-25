package org.polyfrost.evergreenhud.client.utils

//? if > 1.8.9 {
//~ if < 26 'GuiGraphicsExtractor' -> 'GuiGraphics'
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents
import net.minecraft.world.item.enchantment.EnchantmentHelper
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import ru.berdinskiybear.armorhud.ArmorHudMod
import java.util.IdentityHashMap

/** The XP Bottles to Mend switch that a mixin adds to the config of Uku's Armor HUD. */
interface UkuMendBottles {
    fun `evergreenhud$getXpBottlesToMend`(): Boolean

    fun `evergreenhud$setXpBottlesToMend`(value: Boolean)
}
//?}

/**
 * Splits the XP bottles a player carries across their Mending armor so the pieces even out
 * instead of one breaking early. Meant for mending one piece at a time, with the others taken off.
 */
object MendBottles {
    // a bottle drops 7 XP on average, and Mending repairs 2 durability per XP point
    private const val REPAIR_PER_BOTTLE = 14

    // pieces this close count as tied, and the earlier one gets the bottle
    private const val TIE = 3

    /**
     * Gives each bottle in turn to the piece with the least durability [remaining], never past its [max].
     * Returns how many bottles each piece gets, in the same order.
     */
    fun plan(remaining: IntArray, max: IntArray, bottles: Int): IntArray {
        val left = remaining.copyOf()
        val counts = IntArray(left.size)
        repeat(bottles) {
            var lowest = -1
            for (i in left.indices) if (left[i] < max[i] && (lowest == -1 || left[i] < left[lowest])) lowest = i
            if (lowest == -1) return counts
            val target = left.indices.first { i -> left[i] < max[i] && left[i] - left[lowest] <= TIE }
            left[target] = minOf(max[target], left[target] + REPAIR_PER_BOTTLE)
            counts[target]++
        }
        return counts
    }

    //? if > 1.8.9 {
    // boots win ties: Feather Falling and Depth Strider get the most use
    private val ORDER = arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)

    /**
     * Bottles to throw on each armor piece, keyed by the stack itself. Pieces taken off to mend another
     * one still count, or every bottle would go to the piece left on.
     */
    fun forPlayer(player: Player): Map<ItemStack, Int> {
        val inventory = player.inventory
        val bottles = inventory.countItem(Items.EXPERIENCE_BOTTLE)
        if (bottles == 0) return emptyMap()
        val pieces = ORDER.mapNotNull { slot ->
            player.getItemBySlot(slot).takeUnless { it.isEmpty }
                ?: (0 until inventory.containerSize).asSequence().map(inventory::getItem)
                    .firstOrNull { needsMending(it) && player.getEquipmentSlotForItem(it) == slot }
        }.filter(::needsMending)
        if (pieces.isEmpty()) return emptyMap()
        val counts = plan(
            IntArray(pieces.size) { pieces[it].maxDamage - pieces[it].damageValue },
            IntArray(pieces.size) { pieces[it].maxDamage },
            bottles,
        )
        val result = IdentityHashMap<ItemStack, Int>()
        for ((i, stack) in pieces.withIndex()) if (counts[i] > 0) result[stack] = counts[i]
        return result
    }

    private fun needsMending(stack: ItemStack) =
        stack.isDamaged && EnchantmentHelper.has(stack, EnchantmentEffectComponents.REPAIR_WITH_XP)

    /** Draws the bottle count for [stack] over an item at [x], [y] in Uku's Armor HUD, where a stack count would go. */
    @JvmStatic
    //~ if < 26 'GuiGraphicsExtractor' -> 'GuiGraphics'
    fun drawOnUkuSlot(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int) {
        if (!(ArmorHudMod.getManager().config as UkuMendBottles).`evergreenhud$getXpBottlesToMend`()) return
        val label = forPlayer(mc.player ?: return)[stack]?.toString() ?: return
        val font = mc.font
        // items have depth here, so the text has to be lifted over them like vanilla's stack count
        //? if < 1.21.6 {
        /*graphics.pose().pushPose()
        graphics.pose().translate(0f, 0f, 200f)
        *///?}
        //~ if < 26 'graphics.text' -> 'graphics.drawString'
        graphics.text(font, label, x + 17 - font.width(label), y + 9, -1, true)
        //? if < 1.21.6
        //graphics.pose().popPose()
    }
    //?}
}
