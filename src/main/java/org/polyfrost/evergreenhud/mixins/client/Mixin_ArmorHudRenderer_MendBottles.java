package org.polyfrost.evergreenhud.mixins.client;

//? if >= 26.3 {
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.polyfrost.evergreenhud.client.utils.MendBottles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the XP Bottles to Mend count in Uku's Armor HUD. Before 26.3 that mod draws from a method merged into
 * the vanilla HUD, which {@link Mixin_Gui_UkuMendBottles} covers.
 */
@Pseudo
@Mixin(targets = "ru.berdinskiybear.armorhud.ArmorHudRenderer", remap = false)
public class Mixin_ArmorHudRenderer_MendBottles {
    // the target has no descriptor because 26.3 passes an extra DeltaTracker
    @Inject(
        method = "drawArmorHud",
        at = @At(
            value = "INVOKE",
            target = "Lru/berdinskiybear/armorhud/mixin/HudAccessor;armorhud$extractSlot",
            shift = At.Shift.AFTER
        )
    )
    private static void evergreenhud$drawMendBottles(
        CallbackInfo ci,
        @Local(argsOnly = true) GuiGraphicsExtractor graphics,
        @Local ItemStack stack,
        // the ints in scope are textureWidth, color, i, x, y: x and y are the slot's corner
        @Local(ordinal = 3) int x,
        @Local(ordinal = 4) int y
    ) {
        // the item is inset 3 pixels into the slot
        MendBottles.drawOnUkuSlot(graphics, stack, x + 3, y + 3);
    }
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public class Mixin_ArmorHudRenderer_MendBottles {}
*///?}
