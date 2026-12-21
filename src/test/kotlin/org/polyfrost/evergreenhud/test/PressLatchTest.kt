package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.keystrokes.PressLatch

class PressLatchTest {

    @Test
    fun tapBetweenSamplesIsKept() {
        val latch = PressLatch()
        latch.live = 1
        latch.live = 0
        assertEquals(1, latch.sample())
        assertEquals(0, latch.sample())
    }

    @Test
    fun releaseIsNotDelayed() {
        val latch = PressLatch()
        latch.live = 1
        assertEquals(1, latch.sample())
        latch.live = 1
        latch.live = 0
        assertEquals(0, latch.sample())
    }

    @Test
    fun heldKeySurvivesFramesWithoutUpdates() {
        val latch = PressLatch()
        latch.live = 3
        assertEquals(3, latch.sample())
        assertEquals(3, latch.sample())
    }

    @Test
    fun releaseAndRetapBetweenSamplesIsKept() {
        val latch = PressLatch()
        latch.live = 1
        latch.sample()
        latch.live = 0
        latch.live = 1
        latch.live = 0
        assertEquals(1, latch.sample())
    }
}
