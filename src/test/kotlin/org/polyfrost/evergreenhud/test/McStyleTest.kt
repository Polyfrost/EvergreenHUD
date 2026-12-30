package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.utils.withMcStyle

class McStyleTest {
    @Test
    fun `text without a style is unchanged`() {
        assertEquals("§aLMB", withMcStyle("§aLMB", ""))
    }

    @Test
    fun `the style is put before the text`() {
        assertEquals("§l§o§nLMB", withMcStyle("LMB", "§l§o§n"))
    }

    @Test
    fun `the style is kept after color codes`() {
        assertEquals("§lFaithful §a§l32x§r§l!", withMcStyle("Faithful §a32x§r!", "§l"))
    }

    @Test
    fun `the style is kept on every line`() {
        for (end in listOf("\n", "\r\n", "\r")) assertEquals("§lLeft$end§lclick", withMcStyle("Left${end}click", "§l"))
    }

    @Test
    fun `empty text stays empty`() {
        assertEquals("", withMcStyle("", "§l"))
    }
}
