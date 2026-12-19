package org.polyfrost.evergreenhud.mixins.client;

//? if < 26.2
//import net.minecraft.client.renderer.LevelRenderer;
//? if > 1.8.9 {
import net.minecraft.client.multiplayer.ClientLevel;
//? if >= 26.2
import net.minecraft.client.renderer.extract.LevelExtractor;
//?} else {
/*import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
*///?}
import org.polyfrost.evergreenhud.client.EntityCounterEvent;
import org.polyfrost.oneconfig.api.event.v1.EventManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 1.21.10 && < 26
//import net.minecraft.client.renderer.state.LevelRenderState;
//? if >= 26
import net.minecraft.client.renderer.state.level.LevelRenderState;

//? if < 26.2
//@Mixin(LevelRenderer.class)
//? if >= 26.2
@Mixin(LevelExtractor.class)
public abstract class Mixin_RenderGlobal_EntityCounterEvent {

    //? if > 1.8.9 {
    @Shadow
    private ClientLevel level;
    //?} else
    //@Shadow private int entityCount;

    //? if = 1.8.9 {
    /*@Shadow private int renderedEntityCount;
    *///?} else if < 1.21.2 {
    /*@Shadow private int renderedEntities;
    *///?} else
    @Shadow @Final private LevelRenderState levelRenderState;

    //? if > 1.8.9 {
    @Inject(
            //? if < 1.21.2 {
            /*method = "renderLevel",
            *///?} else
            method = "extractVisibleEntities",
            at = @At("TAIL")
    )
    private void evergreenhud$readEntityRenderCount(CallbackInfo ci) {
        EntityCounterEvent.setRendered(
                //? if < 1.21.2 {
                /*this.renderedEntities
                *///?} else
                this.levelRenderState.entityRenderStates.size()
        );
        EntityCounterEvent.setTotal(this.level.getEntityCount());
        EventManager.INSTANCE.post(EntityCounterEvent.INSTANCE);
    }
    //?} else {
    /*@Inject(method = "renderEntities", at = @At("TAIL"))
    private void evergreenhud$readEntityRenderCount(Entity entity, Frustum frustum, float tickDelta, CallbackInfo ci) {
        EntityCounterEvent.setRendered(this.renderedEntityCount);
        EntityCounterEvent.setTotal(this.entityCount);
        EventManager.INSTANCE.post(EntityCounterEvent.INSTANCE);
    }
    *///?}
}
