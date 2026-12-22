package org.polyfrost.evergreenhud.client.hud.keystrokes

internal const val CPS_SCALE = 0.5f
internal const val MAX_CPS_SCALE = 0.65f
internal const val LINE_GAP = 1f

internal fun cpsTextScale(textScale: Float, cpsScale: Float, keyW: Float, radius: Float, unitTextW: Float): Float {
    val default = textScale * CPS_SCALE
    val wanted = textScale * cpsScale.coerceAtMost(MAX_CPS_SCALE)
    if (wanted <= default) return wanted
    return minOf(wanted, (keyW - radius) / unitTextW).coerceAtLeast(default)
}

internal fun cpsLineGap(textScale: Float, subScale: Float, unitLineH: Float): Float =
    LINE_GAP * textScale - unitLineH * (subScale - textScale * CPS_SCALE).coerceAtLeast(0f)
