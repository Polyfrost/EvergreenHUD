package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import net.minecraft.client.renderer.texture.SpriteContents;
import org.polyfrost.evergreenhud.client.hooks.AnimatedSpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpriteContents.class)
public abstract class Mixin_SpriteContents_KeepAnimation implements AnimatedSpriteContents {
    @Unique
    private Object evergreenhud$animation;

    @Unique
    private Object evergreenhud$animationState;

    @Inject(method = "createAnimatedTexture", at = @At("RETURN"))
    private void evergreenhud$keepAnimation(CallbackInfoReturnable<?> cir) {
        this.evergreenhud$animation = cir.getReturnValue();
    }

    //? if >= 1.21.11 {
    @Inject(method = "createAnimationState", at = @At("RETURN"))
    //?} else
    //@Inject(method = "createTicker", at = @At("RETURN"))
    private void evergreenhud$keepAnimationState(CallbackInfoReturnable<?> cir) {
        this.evergreenhud$animationState = cir.getReturnValue();
    }

    @Override
    public Object evergreenhud$animation() {
        return this.evergreenhud$animation;
    }

    @Override
    public Object evergreenhud$animationState() {
        return this.evergreenhud$animationState;
    }
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public abstract class Mixin_SpriteContents_KeepAnimation {}
*///?}
