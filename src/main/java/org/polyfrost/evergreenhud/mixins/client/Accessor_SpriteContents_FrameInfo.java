package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$FrameInfo")
public interface Accessor_SpriteContents_FrameInfo {
    @Accessor("index")
    int evergreenhud$index();

    @Accessor("time")
    int evergreenhud$time();
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public interface Accessor_SpriteContents_FrameInfo {}
*///?}
