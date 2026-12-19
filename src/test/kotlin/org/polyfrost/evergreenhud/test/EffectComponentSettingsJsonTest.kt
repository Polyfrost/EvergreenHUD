package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.potion.EffectComponentSettings

class EffectComponentSettingsJsonTest {
    @Test
    fun overriddenCustomNameSurvivesJson() {
        val saved = EffectComponentSettings().apply {
            overriddenOptions = arrayOf("customName")
            customName = "#effect (custom)"
        }

        val loaded = EffectComponentSettings().apply { readJson(saved.toJson()) }

        assertEquals("#effect (custom)", loaded.customName)
    }
}
