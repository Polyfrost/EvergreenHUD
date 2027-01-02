package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.keystrokes.CPS_LARGE
import org.polyfrost.evergreenhud.client.hud.keystrokes.GridKey
import org.polyfrost.evergreenhud.client.hud.keystrokes.GridLayout
import org.polyfrost.evergreenhud.client.hud.keystrokes.GridRow
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeyPreset
import org.polyfrost.evergreenhud.client.hud.keystrokes.LegacyLayout
import org.polyfrost.evergreenhud.client.hud.keystrokes.MODE_CUSTOM
import org.polyfrost.evergreenhud.client.hud.keystrokes.MODE_NORMAL
import org.polyfrost.evergreenhud.client.hud.keystrokes.RowAlign
import org.polyfrost.evergreenhud.client.hud.keystrokes.defaultBind
import org.polyfrost.evergreenhud.client.hud.keystrokes.layoutGrid

class KeyGridLayoutTest {

    private val keyW = 16f
    private val gap = 2f
    private val defaultRows = arrayOf("Movement", "Spacebar", "Mouse")

    private fun layout(rows: List<GridRow>, fixedW: Float = 0f, minW: Float = 0f): GridLayout =
        layoutGrid(rows, padX = 0f, padY = 0f, gap = gap, q = { it }, fixedW = fixedW, minW = minW)

    private fun legacy(names: Array<String>, cps: Int = 0) =
        LegacyLayout.rows(MODE_NORMAL, names, defaultBind(), "", keyW, keyW, cps)

    @Test
    fun emptyGridHasNoSize() {
        val grid = layout(listOf(GridRow()))
        assertEquals(0f, grid.w)
        assertEquals(0f, grid.h)
    }

    @Test
    fun centeredRowSitsInTheMiddleOfAWiderGrid() {
        val wide = GridRow(List(3) { GridKey(KeyPreset.CUSTOM) })
        val narrow = GridRow(listOf(GridKey(KeyPreset.CUSTOM)))
        val grid = layout(listOf(wide, narrow))
        assertEquals(52f, grid.w)
        assertEquals(18f, grid.keys.last().x)
    }

    @Test
    fun rowAlignmentPlacesTheBlock() {
        val wide = GridRow(List(3) { GridKey(KeyPreset.CUSTOM) })
        fun xOf(align: RowAlign) = layout(listOf(wide, GridRow(listOf(GridKey(KeyPreset.CUSTOM)), align))).keys.last().x
        assertEquals(0f, xOf(RowAlign.LEFT))
        assertEquals(36f, xOf(RowAlign.RIGHT))
    }

    @Test
    fun staticRowIsAlignedWithinAWiderGrid() {
        val wide = GridRow(List(3) { GridKey(KeyPreset.CUSTOM) })
        fun xOf(align: RowAlign): Float {
            val narrow = GridRow(listOf(GridKey(KeyPreset.CUSTOM)), align).apply {
                static = true
                width = keyW
            }
            return layout(listOf(wide, narrow)).keys.last().x
        }
        assertEquals(0f, xOf(RowAlign.LEFT))
        assertEquals(18f, xOf(RowAlign.CENTER))
        assertEquals(36f, xOf(RowAlign.RIGHT))
    }

    @Test
    fun fillKeysSplitTheSlackEvenly() {
        val wide = GridRow(List(3) { GridKey(KeyPreset.CUSTOM) })
        val fills = GridRow(listOf(GridKey.of(KeyPreset.ATTACK, fill = true), GridKey.of(KeyPreset.USE, fill = true)))
        val placed = layout(listOf(wide, fills)).keys.takeLast(2)
        assertEquals(25f, placed[0].w)
        assertEquals(25f, placed[1].w)
        assertEquals(27f, placed[1].x)
    }

    @Test
    fun staticRowShrinksItsKeysToFit() {
        val row = GridRow(List(3) { GridKey(KeyPreset.CUSTOM) }).apply {
            static = true
            width = 30f
        }
        val grid = layout(listOf(row))
        assertEquals(30f, grid.w)
        assertTrue(grid.keys.all { it.w < keyW })
        assertEquals(30f, grid.keys.last().let { it.x + it.w }, 0.001f)
    }

    @Test
    fun fixedWidthFillsTheWholeGrid() {
        val grid = layout(listOf(GridRow(listOf(GridKey.of(KeyPreset.JUMP, fill = true)))), fixedW = 80f)
        assertEquals(80f, grid.w)
        assertEquals(80f, grid.keys.single().w)
    }

    @Test
    fun minimumWidthWidensANarrowGridButNeverShrinksOne() {
        val narrow = listOf(GridRow(listOf(GridKey.of(KeyPreset.JUMP, fill = true))))
        assertEquals(52f, layout(narrow, minW = 52f).keys.single().w)
        assertEquals(16f, layout(narrow, minW = 4f).keys.single().w)
    }

    @Test
    fun rowsStackWithTheGapBetweenThem() {
        val grid = layout(legacy(defaultRows))
        val heights = 16f * 2 + 11f + 16f
        assertEquals(heights + gap * 3, grid.h, 0.001f)
    }

    @Test
    fun legacyNormalLayoutMatchesTheOldFixedLayout() {
        val grid = layout(legacy(defaultRows, CPS_LARGE))
        assertEquals(52f, grid.w)
        val byPreset = grid.keys.associateBy { it.key.preset }
        assertEquals(18f, byPreset.getValue(KeyPreset.FORWARD).x)
        assertEquals(0f, byPreset.getValue(KeyPreset.FORWARD).y)
        assertEquals(52f, byPreset.getValue(KeyPreset.JUMP).w)
        assertEquals(11f, byPreset.getValue(KeyPreset.JUMP).h)
        assertEquals(25f, byPreset.getValue(KeyPreset.ATTACK).w)
        assertEquals(27f, byPreset.getValue(KeyPreset.USE).x)
    }

    @Test
    fun legacyRowsFollowTheChecklistOrderAndSkipUnknownNames() {
        val rows = legacy(arrayOf("Sneak", "Nope", "Sprint"))
        assertEquals(listOf(KeyPreset.SNEAK, KeyPreset.SPRINT), rows.flatMap { it.keys }.map { it.preset })
    }

    @Test
    fun legacyCustomModeIsOneKeyWithItsOwnSizeAndACopiedBind() {
        val bind = defaultBind()
        val rows = LegacyLayout.rows(MODE_CUSTOM, defaultRows, bind, "G", 24f, 20f, 0)
        val key = rows.single().keys.single()
        assertEquals(KeyPreset.CUSTOM, key.preset)
        assertEquals("G", key.label)
        assertEquals(24f, key.width)
        assertEquals(20f, key.height)
        assertNotSame(bind, key.bind)
        assertEquals(bind.keyCodes?.toList(), key.bind.keyCodes?.toList())
    }
}
