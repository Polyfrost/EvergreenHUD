package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if < 26.4
//import net.minecraft.client.DeltaTracker;
//? if < 26
//import net.minecraft.client.gui.GuiGraphics;
//? if >= 26
import net.minecraft.client.gui.GuiGraphicsExtractor;
//~ if < 26.2 'gui.Hud' -> 'gui.Gui'
import net.minecraft.client.gui.Hud;
import org.polyfrost.evergreenhud.client.hud.potion.PotionEffectsHud;
import org.spongepowered.asm.mixin.Mixin;

//~ if < 26.2 'Hud' -> 'Gui'
@Mixin(Hud.class)
public class Mixin_Gui_HideVanillaEffects {
    //~ if < 26 'extractEffects' -> 'renderEffects'
    @WrapMethod(method = "extractEffects")
    private void evergreenhud$inline$hideVanillaEffects(
            //? if < 26
            //GuiGraphics graphics,
            //? if >= 26
            GuiGraphicsExtractor graphics,
            //? if < 26.4
            //DeltaTracker deltaTracker,
            Operation<Void> original
    ) {
        if (PotionEffectsHud.shouldHideVanillaEffects()) return;
        //? if < 26.4 {
        /*original.call(graphics, deltaTracker);
        *///?} else
        original.call(graphics);
    }
}
//?}
