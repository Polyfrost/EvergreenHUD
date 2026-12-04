@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
//? if > 1.8.9 {
import net.minecraft.util.Mth
//?} else
//import net.minecraft.util.math.MathHelper
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.size
import org.polyfrost.evergreenhud.client.hooks.PlayerPreviewOffscreen
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc

private const val WIDTH = 80f
private const val HEIGHT = 120f

private const val MIN_WIDTH = 24f
private const val MIN_HEIGHT = 36f

private const val DEFAULT_ENTITY_SCALE = 40f

class PlayerPreviewHud : Hud(
    id = "player_preview.json",
    title = "Player Preview",
    category = Category.PLAYER,
) {
    private var _staticW = mutableStateOf(WIDTH)
    override var staticW: Float get() = _staticW.value; set(v) { _staticW.value = v }

    private var _staticH = mutableStateOf(HEIGHT)
    override var staticH: Float get() = _staticH.value; set(v) { _staticH.value = v }

    @Switch(title = "Follow My Head", description = "The model turns its head the same way you do.")
    var paperDoll = false

    @Switch(title = "Nametag", description = "Show the player's name above the model.")
    var nametag = false

    @Slider(title = "Rotation", min = 0F, max = 360F, step = 1F)
    var rotation = 180f

    @Slider(title = "Pitch", min = -90F, max = 90F, step = 1F)
    var pitch = 0f

    @Slider(title = "Model Scale", description = "Size of the player inside the HUD.", min = 10F, max = 80F, step = 1F)
    var modelScale = DEFAULT_ENTITY_SCALE

    @Slider(title = "Vertical Position", description = "Where the player sits inside the HUD. 0 = top, 1 = bottom.", min = 0F, max = 1F, step = 0.05F)
    var verticalAnchor = 0.5f

    @Transient
    private var lastRequest: PlayerPreviewOffscreen.Request? = null

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun canMergeBackground(): Boolean = true

    override fun minimumSize(): Pair<Float, Float> = MIN_WIDTH to MIN_HEIGHT

    //? if > 1.8.9 && < 1.21.11
    //override val alwaysRedraw: Boolean get() = true

    override fun setup() {
        super.setup()
        staticWidth = true
        tree?.getProp("staticW")?.addMetadata("default", WIDTH)
        tree?.getProp("staticH")?.addMetadata("default", HEIGHT)
        if (isReal) {
            hideIf("rotation") { paperDoll }
            hideIf("pitch") { paperDoll }
        }
    }


    override fun update(): Boolean = queue(if (isReal) effectiveScale else 1f)

    private fun queue(scale: Float): Boolean {
        val player = mc.player ?: return false
        val partialTick = HudManager.partialTick
        val boxW = staticW.coerceAtLeast(1f)
        val boxH = staticH.coerceAtLeast(1f)
        val entitySize = modelScale * (boxH / HEIGHT)

        val bodyLag = if (paperDoll) {
            //? if > 1.8.9 {
            Mth.wrapDegrees(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) - player.yRot)
            //?} else {
            /*val bodyRot = player.lastBodyYaw + partialTick * MathHelper.wrapDegrees(player.bodyYaw - player.lastBodyYaw)
            MathHelper.wrapDegrees(bodyRot - player.yRot)
            *///?}
        } else {
            0f
        }

        val bodyRot: Float
        val headRot: Float?
        val headPitch: Float?
        val modelTilt: Float
        if (paperDoll) {
            bodyRot = 180f + bodyLag
            headRot = null
            headPitch = null
            modelTilt = 0f
        } else {
            bodyRot = rotation
            headRot = 0f
            headPitch = -pitch
            modelTilt = pitch
        }

        val screen = Platform.screen()
        val guiWidth = screen.guiWidth()
        val pixelsPerGuiUnit = if (guiWidth > 0) screen.viewportWidth().toFloat() / guiWidth else 1f
        val pixelScale = (scale * pixelsPerGuiUnit).coerceAtLeast(0.0001f)
        val widthPx = (boxW * pixelScale).toInt().coerceAtLeast(1)
        val heightPx = (boxH * pixelScale).toInt().coerceAtLeast(1)
        val sizePx = entitySize * pixelScale
        val last = lastRequest
        val request = if (
            last != null && last.widthPx == widthPx && last.heightPx == heightPx && last.sizePx == sizePx && last.bodyRot == bodyRot &&
            last.headRot == headRot && last.headPitch == headPitch && last.modelTilt == modelTilt && last.partialTick == partialTick &&
            last.verticalAnchor == verticalAnchor && last.nametag == nametag
        ) {
            last
        } else {
            PlayerPreviewOffscreen.Request(
                widthPx = widthPx,
                heightPx = heightPx,
                sizePx = sizePx,
                bodyRot = bodyRot,
                headRot = headRot,
                headPitch = headPitch,
                modelTilt = modelTilt,
                partialTick = partialTick,
                verticalAnchor = verticalAnchor,
                nametag = nametag,
            ).also { lastRequest = it }
        }
        PlayerPreviewOffscreen.submit(this, request)
        return false
    }

    @Composable
    override fun Content() {
        NodeBox(modifier = hudBackground().size(staticW, staticH)) {
            NodeCanvas(PolyModifier.size(staticW, staticH), live = true) { _, _, w, h ->
                PlayerPreviewOffscreen.drawInto(this@PlayerPreviewHud, this, w, h)
            }
        }
    }
}
