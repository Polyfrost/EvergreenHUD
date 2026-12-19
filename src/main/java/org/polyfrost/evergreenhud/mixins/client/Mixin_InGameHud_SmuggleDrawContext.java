package org.polyfrost.evergreenhud.mixins.client;

//? if < 1.21.10 {
/*import net.minecraft.client.gui.Gui;
import org.polyfrost.evergreenhud.client.hooks.PlayerPreviewOffscreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if > 1.8.9 {
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
//?}

@Mixin(Gui.class)
public class Mixin_InGameHud_SmuggleDrawContext {

    //? if > 1.8.9 {
    @Inject(method = "render", at = @At("HEAD"))
    private void evergreenhud$renderPlayerPreview(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        PlayerPreviewOffscreen.render(deltaTracker.getGameTimeDeltaPartialTick(false));
    }
    //?} else {
    /^@Inject(method = "render", at = @At("HEAD"))
    private void evergreenhud$renderPlayerPreview(float partialTick, CallbackInfo ci) {
        PlayerPreviewOffscreen.render(partialTick);
    }
    ^///?}

}
*///?}
