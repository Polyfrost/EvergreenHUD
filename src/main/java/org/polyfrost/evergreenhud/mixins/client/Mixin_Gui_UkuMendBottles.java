package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 && < 26.3 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
//~ if < 26.2 'gui.Hud' -> 'gui.Gui'
import net.minecraft.client.gui.Hud;
//~ if < 26 'GuiGraphicsExtractor' -> 'GuiGraphics'
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.polyfrost.evergreenhud.client.utils.MendBottles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/^*
 * Draws the XP Bottles to Mend count in Uku's Armor HUD, which merges its drawArmorHud method into this class.
 * Priority has to be above the default 1000 to target a method merged by another mixin, and nothing is
 * required because the method only exists when that mod is installed.
 ^/
//~ if < 26.2 'Hud.class' -> 'Gui.class'
@Mixin(value = Hud.class, priority = 1500)
public class Mixin_Gui_UkuMendBottles {
    @WrapOperation(
        method = "drawArmorHud",
        at = @At(
            value = "INVOKE",
            //~ if < 26.2 'gui/Hud;' -> 'gui/Gui;'
            //~ if < 26 'extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;' -> 'renderSlot(Lnet/minecraft/client/gui/GuiGraphics;'
            target = "Lnet/minecraft/client/gui/Hud;extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/client/DeltaTracker;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;I)V",
            remap = true
        ),
        remap = false,
        require = 0
    )
    private void evergreenhud$drawMendBottles(
        //~ if < 26.2 'Hud' -> 'Gui'
        Hud instance,
        //~ if < 26 'GuiGraphicsExtractor' -> 'GuiGraphics'
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        DeltaTracker deltaTracker,
        Player player,
        ItemStack stack,
        int seed,
        Operation<Void> original
    ) {
        original.call(instance, graphics, x, y, deltaTracker, player, stack, seed);
        MendBottles.drawOnUkuSlot(graphics, stack, x, y);
    }
}
*///?} else {
import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public class Mixin_Gui_UkuMendBottles {}
//?}
