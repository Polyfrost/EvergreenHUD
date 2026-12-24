package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.utils.MendBottles

class MendBottlesTest {

    // diamond boots, leggings, chestplate, helmet
    private val max = intArrayOf(429, 495, 528, 363)
    private val remaining = intArrayOf(109, 229, 252, 57)

    @Test
    fun evensOutPieces() {
        assertArrayEquals(intArrayOf(10, 1, 0, 13), MendBottles.plan(remaining, max, 24))
    }

    @Test
    fun fewBottlesGoToLowestPieces() {
        assertArrayEquals(intArrayOf(4, 0, 0, 8), MendBottles.plan(remaining, max, 12))
    }

    @Test
    fun recalculatesPartwayThroughAPiece() {
        assertArrayEquals(intArrayOf(9, 1, 0, 7), MendBottles.plan(intArrayOf(109, 229, 252, 137), max, 17))
    }

    @Test
    fun earlierPieceWinsTie() {
        assertArrayEquals(intArrayOf(1, 0), MendBottles.plan(intArrayOf(321, 320), intArrayOf(429, 363), 1))
    }

    @Test
    fun stopsWhenEverythingIsFull() {
        assertArrayEquals(intArrayOf(1, 0), MendBottles.plan(intArrayOf(420, 363), intArrayOf(429, 363), 64))
    }
}
