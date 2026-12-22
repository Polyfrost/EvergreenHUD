package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.keystrokes.LINE_GAP
import org.polyfrost.evergreenhud.client.hud.keystrokes.MAX_CPS_SCALE
import org.polyfrost.evergreenhud.client.hud.keystrokes.cpsLineGap
import org.polyfrost.evergreenhud.client.hud.keystrokes.cpsTextScale

class CpsTextTest {

    private val textWidthAndLineHeight = mapOf("minecraft" to (33f to 9f), "poppins" to (28.2f to 11.2f))

    private fun stock(textScale: Float, cpsScale: Float, textW: Float) = cpsTextScale(textScale, cpsScale, 25f, 4f, textW)

    @Test
    fun defaultIsNeverChanged() {
        for ((name, font) in textWidthAndLineHeight) for (textScale in listOf(0.5f, 1f, 1.5f, 3f)) {
            val scale = stock(textScale, 0.5f, font.first)
            assertEquals(textScale * 0.5f, scale, name)
            assertEquals(LINE_GAP * textScale, cpsLineGap(textScale, scale, font.second), name)
        }
    }

    @Test
    fun everyStepWorksOnAStockKey() {
        for ((name, font) in textWidthAndLineHeight) {
            val sizes = (5..13).map { stock(1f, it * 0.05f, font.first) }
            for ((smaller, larger) in sizes.zipWithNext()) assertTrue(larger - smaller > 0.03f, name)
        }
    }

    @Test
    fun growthStopsAtTheRoomButNotBelowTheDefault() {
        assertEquals(21f / 33f, stock(1f, MAX_CPS_SCALE, 33f), 1e-4f)
        assertEquals(1.5f, stock(3f, MAX_CPS_SCALE, 33f))
        assertEquals(0.5f, cpsTextScale(1f, MAX_CPS_SCALE, 25f, 30f, 33f))
    }

    @Test
    fun growthKeepsTheTotalHeightAndStaysClearOfTheLabel() {
        for ((name, font) in textWidthAndLineHeight) {
            val (textW, lineH) = font
            val scale = stock(1f, MAX_CPS_SCALE, textW)
            val gap = cpsLineGap(1f, scale, lineH)
            assertEquals(LINE_GAP + lineH * 0.5f, gap + lineH * scale, 1e-4f, name)
            assertTrue(gap > -1f, name)
        }
    }
}
