package org.polyfrost.evergreenhud.client.hud.potion

//? if > 1.8.9 {
import net.minecraft.client.renderer.texture.SpriteContents
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.core.Holder
import net.minecraft.world.effect.MobEffect
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.ImageLoader
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.evergreenhud.client.hooks.AnimatedSpriteContents
import org.polyfrost.evergreenhud.mixins.client.Accessor_SpriteContents_AnimatedTexture
import org.polyfrost.evergreenhud.mixins.client.Accessor_SpriteContents_AnimationState
import org.polyfrost.evergreenhud.mixins.client.Accessor_SpriteContents_FrameInfo
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.ResourceFinishedLoading
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import org.slf4j.LoggerFactory
import java.util.IdentityHashMap
//? if >= 1.21.11
import net.minecraft.data.AtlasIds
//? if >= 26.2 {
import net.minecraft.client.gui.Hud
//?} elif >= 1.21.11
//import net.minecraft.client.gui.Gui

class EffectIcon private constructor(private val contents: SpriteContents, private val bitmap: PolyBitmap) {
    val width: Int get() = contents.width()

    private val animation: Accessor_SpriteContents_AnimatedTexture?
        get() = (contents as AnimatedSpriteContents).`evergreenhud$animation`() as Accessor_SpriteContents_AnimatedTexture?

    private val state: Accessor_SpriteContents_AnimationState?
        get() = (contents as AnimatedSpriteContents).`evergreenhud$animationState`() as Accessor_SpriteContents_AnimationState?

    val animated: Boolean get() = animation != null && state != null

    fun frameKey(): Int {
        val animation = animation ?: return 0
        val state = state ?: return 0
        val sub = if (animation.`evergreenhud$interpolateFrames`()) state.`evergreenhud$subFrame`() else 0
        return state.`evergreenhud$frame`() * 65536 + sub
    }

    fun draw(ctx: RenderContext, x: Float, y: Float, w: Float, h: Float, tint: PolyColor, filter: FilterQuality) {
        val frameU = contents.width().toFloat() / bitmap.width
        val frameV = contents.height().toFloat() / bitmap.height
        val animation = animation
        val state = state
        if (animation == null || state == null) {
            ctx.image(bitmap, x, y, w, h, 0f, 0f, frameU, frameV, tint, filter)
            return
        }
        val frames = animation.`evergreenhud$frames`()
        val row = animation.`evergreenhud$frameRowSize`()
        val current = state.`evergreenhud$frame`()
        val frame = frames[current] as Accessor_SpriteContents_FrameInfo
        val index = frame.`evergreenhud$index`()
        drawFrame(ctx, index, row, frameU, frameV, x, y, w, h, tint, filter)

        val sub = state.`evergreenhud$subFrame`()
        if (!animation.`evergreenhud$interpolateFrames`() || sub == 0) return
        val next = (frames[(current + 1) % frames.size] as Accessor_SpriteContents_FrameInfo).`evergreenhud$index`()
        val alpha = tint.alpha * sub / frame.`evergreenhud$time`()
        if (next == index || alpha == 0) return
        drawFrame(ctx, next, row, frameU, frameV, x, y, w, h, tint.withAlpha(alpha), filter)
    }

    private fun drawFrame(
        ctx: RenderContext,
        index: Int,
        row: Int,
        frameU: Float,
        frameV: Float,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        tint: PolyColor,
        filter: FilterQuality,
    ) {
        val u = index % row * frameU
        val v = index / row * frameV
        ctx.image(bitmap, x, y, w, h, u, v, u + frameU, v + frameV, tint, filter)
    }

    companion object {
        private val LOGGER = LoggerFactory.getLogger("EvergreenHUD/Potion Effects")
        private val cache = IdentityHashMap<SpriteContents, EffectIcon?>()
        private var listening = false

        fun of(effect: Holder<MobEffect>): EffectIcon? {
            if (!listening) {
                listening = true
                eventHandler { _: ResourceFinishedLoading -> cache.clear() }
            }
            val contents = spriteOf(effect).contents()
            if (cache.containsKey(contents)) return cache[contents]
            return load(contents).also { cache[contents] = it }
        }

        private fun spriteOf(effect: Holder<MobEffect>): TextureAtlasSprite =
            //? if >= 26.2 {
            mc.atlasManager.getAtlasOrThrow(AtlasIds.GUI).getSprite(Hud.getMobEffectSprite(effect))
            //?} elif >= 1.21.11 {
            /*mc.atlasManager.getAtlasOrThrow(AtlasIds.GUI).getSprite(Gui.getMobEffectSprite(effect))
            *///?} else
            //mc.mobEffectTextures.get(effect)

        private fun load(contents: SpriteContents): EffectIcon? {
            val name = contents.name()
            val path = name.withPath("textures/mob_effect/${name.path.removePrefix("mob_effect/")}.png")
            return try {
                mc.resourceManager.getResource(path).orElse(null)
                    ?.open()?.use { ImageLoader.fromBytes(it.readAllBytes()) }
                    ?.let { EffectIcon(contents, it) }
            } catch (e: Exception) {
                LOGGER.warn("Failed to load the icon for effect sprite {}", name, e)
                null
            }
        }
    }
}
//?}
