package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >= 1.21.11 {
@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimationState")
//?} else
//@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$Ticker")
public interface Accessor_SpriteContents_AnimationState {
    @Accessor("frame")
    int evergreenhud$frame();

    @Accessor("subFrame")
    int evergreenhud$subFrame();
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public interface Accessor_SpriteContents_AnimationState {}
*///?}
