package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.keystrokes.LINE_GAP
import org.polyfrost.evergreenhud.client.hud.keystrokes.cpsLineGap
import org.polyfrost.evergreenhud.client.hud.keystrokes.cpsTextScale

class CpsTextTest {

    private val stockKeyW = 25f

    // width of "00 CPS" and line height at scale 1
    private val fonts = mapOf("minecraft" to (33f to 9f), "poppins" to (28.2f to 11.2f))

    @Test
    fun defaultIsNeverChanged() {
        for ((name, font) in fonts) for (textScale in listOf(0.5f, 1f, 1.5f, 3f)) {
            val scale = cpsTextScale(textScale, 0.5f, stockKeyW, font.first)
            assertEquals(textScale * 0.5f, scale, name)
            assertEquals(LINE_GAP * textScale, cpsLineGap(textScale, scale, font.second), name)
        }
    }

    @Test
    fun everyStepWorksOnAStockKey() {
        for ((name, font) in fonts) for (step in 5..15) {
            val wanted = step * 0.05f
            assertEquals(wanted, cpsTextScale(1f, wanted, stockKeyW, font.first), 1e-4f, name)
        }
    }

    @Test
    fun growthStopsAtTheKeyWidthButNotBelowTheDefault() {
        assertEquals(stockKeyW / 28.2f, cpsTextScale(1.5f, 0.75f, stockKeyW, 28.2f), 1e-4f)
        assertEquals(1.5f, cpsTextScale(3f, 0.75f, stockKeyW, 33f))
    }

    @Test
    fun growthKeepsTheTotalHeightAndStaysClearOfTheLabel() {
        for ((name, font) in fonts) {
            val (textW, lineH) = font
            val scale = cpsTextScale(1f, 0.75f, stockKeyW, textW)
            val gap = cpsLineGap(1f, scale, lineH)
            assertEquals(LINE_GAP + lineH * 0.5f, gap + lineH * scale, 1e-4f, name)
            assertTrue(gap > -2f, name)
        }
    }
}
