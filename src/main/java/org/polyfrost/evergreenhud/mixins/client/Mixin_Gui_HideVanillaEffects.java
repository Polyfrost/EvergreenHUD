package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
//~ if < 26.2 'gui.Hud' -> 'gui.Gui'
import net.minecraft.client.gui.Hud;
import org.polyfrost.evergreenhud.client.hud.potion.PotionEffectsHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//~ if < 26.2 'Hud' -> 'Gui'
@Mixin(Hud.class)
public class Mixin_Gui_HideVanillaEffects {
    //~ if < 26 'extractEffects' -> 'renderEffects'
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void evergreenhud$hideVanillaEffects(CallbackInfo ci) {
        if (PotionEffectsHud.shouldHideVanillaEffects()) ci.cancel();
    }
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public class Mixin_Gui_HideVanillaEffects {}
*///?}
