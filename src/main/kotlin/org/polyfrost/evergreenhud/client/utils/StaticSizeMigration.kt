package org.polyfrost.evergreenhud.client.utils

import org.polyfrost.oneconfig.api.hud.v1.Hud

/** Grows [Hud.staticW]/[Hud.staticH] to the old double-scaled size, restoring the top-left corner position */
fun Hud.migrateStaticContentSize() {
    val factor = effectiveScale
    if (factor <= 0f || factor == 1f) return
    val left = x
    val top = y
    staticW *= factor
    staticH *= factor
    x = left
    y = top
}
