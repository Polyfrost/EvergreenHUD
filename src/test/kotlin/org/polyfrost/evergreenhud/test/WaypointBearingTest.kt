package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.utils.Facing
import org.polyfrost.evergreenhud.client.utils.Waypoints

class WaypointBearingTest {

    @Test
    fun matchesTheCompass() {
        val offsets = mapOf(
            Facing.NORTH to (0.0 to -10.0),
            Facing.NORTH_EAST to (10.0 to -10.0),
            Facing.EAST to (10.0 to 0.0),
            Facing.SOUTH to (0.0 to 10.0),
            Facing.SOUTH_WEST to (-10.0 to 10.0),
            Facing.WEST to (-10.0 to 0.0),
        )
        for ((facing, offset) in offsets) {
            assertEquals(facing.bearing, Waypoints.bearingTo(offset.first, offset.second), 0.001f, facing.full)
        }
    }
}
