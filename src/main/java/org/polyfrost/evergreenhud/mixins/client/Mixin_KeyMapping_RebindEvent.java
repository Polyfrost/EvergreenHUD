package org.polyfrost.evergreenhud.mixins.client;

import net.minecraft.client.KeyMapping;
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeyMappingRevision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public class Mixin_KeyMapping_RebindEvent {
    @Inject(method = "resetMapping", at = @At("TAIL"))
    private static void evergreenhud$onResetMapping(CallbackInfo ci) {
        KeyMappingRevision.bump();
    }
}
