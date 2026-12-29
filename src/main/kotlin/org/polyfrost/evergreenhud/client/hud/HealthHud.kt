package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.utils.GenericNumberHud
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.time.Duration.Companion.milliseconds

class HealthHud : GenericNumberHud(
    title = "Health",
    category = Category.INFO,
    defaultValue = 20f,
) {
    override fun updateFrequency(): Long = 50.milliseconds.inWholeNanoseconds

    override fun getText(): String {
        if (isReal) value = mc.player?.health ?: 0f
        return format(value)
    }
}
