package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.keystrokes.CPS_SMALL
import org.polyfrost.evergreenhud.client.hud.keystrokes.GridKey
import org.polyfrost.evergreenhud.client.hud.keystrokes.GridRow
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeyGridCodec
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeyPreset
import org.polyfrost.evergreenhud.client.hud.keystrokes.RowAlign
import org.polyfrost.evergreenhud.client.hud.keystrokes.defaultBind

class KeyGridCodecTest {

    private val DEFAULT_PRESETS = listOf(
        KeyPreset.EMPTY, KeyPreset.FORWARD, KeyPreset.EMPTY,
        KeyPreset.LEFT, KeyPreset.BACK, KeyPreset.RIGHT,
        KeyPreset.JUMP, KeyPreset.ATTACK, KeyPreset.USE,
    )

    private fun roundTrip(rows: List<GridRow>) = KeyGridCodec.decode(KeyGridCodec.encode(rows))

    @Test
    fun rowOptionsSurviveARoundTrip() {
        val rows = roundTrip(listOf(GridRow(listOf(GridKey(KeyPreset.JUMP)), RowAlign.RIGHT).apply {
            static = true
            width = 40f
        }))
        val row = rows.single()
        assertEquals(RowAlign.RIGHT, row.align)
        assertTrue(row.static)
        assertEquals(40f, row.width)
    }

    @Test
    fun keyOptionsSurviveARoundTrip() {
        val key = GridKey.of(KeyPreset.ATTACK, fill = true, bar = true, width = 20f, height = 12f, cps = CPS_SMALL).also { it.label = "L" }
        val decoded = roundTrip(listOf(GridRow(listOf(key)))).single().keys.single()
        assertEquals(KeyPreset.ATTACK, decoded.preset)
        assertEquals("L", decoded.label)
        assertEquals(20f, decoded.width)
        assertEquals(12f, decoded.height)
        assertTrue(decoded.fill)
        assertTrue(decoded.bar)
        assertEquals(CPS_SMALL, decoded.cps)
    }

    @Test
    fun onlyACustomKeyKeepsItsBind() {
        val bind = defaultBind().copyWith(intArrayOf(70), intArrayOf(1), 2)
        val custom = GridKey(KeyPreset.CUSTOM).also { it.bind = bind }
        val forward = GridKey(KeyPreset.FORWARD).also { it.bind = bind }
        val keys = roundTrip(listOf(GridRow(listOf(custom, forward)))).single().keys
        assertArrayEquals(intArrayOf(70), keys[0].bind.keyCodes)
        assertArrayEquals(intArrayOf(1), keys[0].bind.mouseBtns)
        assertEquals(2.toByte(), keys[0].bind.mods)
        assertFalse(keys[1].bind.keyCodes.contentEquals(intArrayOf(70)))
    }

    @Test
    fun blankDataGivesTheDefaultLayout() {
        assertEquals(DEFAULT_PRESETS, KeyGridCodec.decode("").flatMap { it.keys }.map { it.preset })
    }

    @Test
    fun unreadableDataGivesTheDefaultLayoutInsteadOfThrowing() {
        for (data in listOf("{", "[]", "{\"rows\":5}", "not json")) {
            assertEquals(DEFAULT_PRESETS, KeyGridCodec.decode(data).flatMap { it.keys }.map { it.preset }, data)
        }
    }

    @Test
    fun unknownPresetsAreDroppedAndTheRestIsKept() {
        val data = """{"rows":[{"keys":[{"preset":"warp"},{"preset":"jump"}]}]}"""
        assertEquals(listOf(KeyPreset.JUMP), KeyGridCodec.decode(data).single().keys.map { it.preset })
    }
}
