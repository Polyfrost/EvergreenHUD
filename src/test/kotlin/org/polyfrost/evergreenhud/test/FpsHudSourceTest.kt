package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.leadsWithCurrentFps

class FpsHudSourceTest {

    @Test
    fun colorFollowsTheFirstFpsFigure() {
        assertTrue(leadsWithCurrentFps("#cur"))
        assertTrue(leadsWithCurrentFps("#cur (#fps)"))
        assertTrue(leadsWithCurrentFps("#avg / #cur"))
        assertFalse(leadsWithCurrentFps("#fps"))
        assertFalse(leadsWithCurrentFps("#fps (#cur)"))
        assertFalse(leadsWithCurrentFps("#avg"))
    }
}
