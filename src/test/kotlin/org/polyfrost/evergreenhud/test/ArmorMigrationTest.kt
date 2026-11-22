package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.armor.ArmorMigration

class ArmorMigrationTest {

    @Test
    fun anchorPointIsReadFromTheSavedEnumObject() {
        val hud = mapOf(
            "anchorPoint" to mapOf("class" to "org.polyfrost.oneconfig.api.hud.v1.HudAnchor", "value" to "BottomRight"),
        )
        assertEquals("BottomRight", ArmorMigration.anchorPointName(hud))
    }

    @Test
    fun rightEdgeOfAHorizontalRowPicksTheLastPiece() {
        assertEquals(5, ArmorMigration.pieceIndex("BottomRight", vertical = false, count = 6))
    }

    @Test
    fun leftEdgeOfAHorizontalRowPicksTheFirstPiece() {
        assertEquals(0, ArmorMigration.pieceIndex("TopLeft", vertical = false, count = 6))
    }

    @Test
    fun bottomEdgeOfAVerticalColumnPicksTheLastPiece() {
        assertEquals(5, ArmorMigration.pieceIndex("BottomLeft", vertical = true, count = 6))
    }
}
