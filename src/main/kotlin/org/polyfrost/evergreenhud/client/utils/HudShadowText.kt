@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.utils

import androidx.compose.runtime.Composable
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi

val Hud.outlineShadow: Boolean get() = showShadow && fullShadow

internal fun Hud.outlineColor(color: PolyColor): PolyColor = shadowPolyColor.multiplyAlpha(color.alpha / 255f)

@Composable
fun Hud.HudMcText(text: String, color: PolyColor, scale: Float, modifier: PolyModifier = PolyModifier) {
    val outline = outlineShadow
    NodeMcText(text, if (outline) outlineColor(color) else null, color = color, shadow = showShadow && !outline, scale = scale, modifier = modifier)
}

@Composable
fun Hud.HudFontText(text: String, color: PolyColor, fontSize: Float, scale: Float, modifier: PolyModifier = PolyModifier) {
    if (!outlineShadow) {
        NodeText(
            text,
            color = color,
            fontSize = fontSize,
            shadow = showShadow,
            shadowColor = shadowPolyColor,
            shadowOffset = shadowOffsetX,
            font = getPoppinsFontName(),
            modifier = modifier,
        )
        return
    }
    val shadowColor = outlineColor(color)
    val font = PolyFont(getPoppinsFontName(), fontSize)
    val metrics = font.metrics
    NodeCanvas(modifier.size(font.measureTextWidth(text), metrics.descent - metrics.ascent), live = color.chroma || shadowColor.chroma) { x, y, _, _ ->
        val baseline = y - metrics.ascent
        textOutline(text, x, baseline, shadowColor, font, scale)
        text(text, x, baseline, color, font)
    }
}
