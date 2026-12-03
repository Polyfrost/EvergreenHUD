package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture")
public interface Accessor_SpriteContents_AnimatedTexture {
    @Accessor("frames")
    List<?> evergreenhud$frames();

    @Accessor("frameRowSize")
    int evergreenhud$frameRowSize();

    @Accessor("interpolateFrames")
    boolean evergreenhud$interpolateFrames();
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public interface Accessor_SpriteContents_AnimatedTexture {}
*///?}
