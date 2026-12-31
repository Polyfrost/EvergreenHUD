package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.client.utils.Facing
import org.polyfrost.evergreenhud.client.utils.cameraYaw
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val PREVIEW_YAW = -135f

private val CARDINALS = arrayOf(Facing.NORTH, Facing.EAST, Facing.SOUTH, Facing.WEST)

class FacingHud : CachedTextHud(
    title = "Facing",
    category = Category.INFO,
    defaultText = "North"
) {
    @Switch(title = "evergreenhud.facing.show_direction", description = "evergreenhud.facing.show_direction.description")
    var showDirection = true

    @Dropdown(title = "evergreenhud.facing.style", options = ["evergreenhud.facing.style.option.full", "evergreenhud.facing.style.option.abbreviated"])
    var style = 0

    @Switch(title = "evergreenhud.facing.show_intercardinals", description = "evergreenhud.facing.show_intercardinals.description")
    var showIntercardinals = true

    @Switch(title = "evergreenhud.facing.show_bearing", description = "evergreenhud.facing.show_bearing.description")
    var showBearing = false

    @Switch(title = "evergreenhud.facing.show_axis", description = "evergreenhud.facing.show_axis.description")
    var showAxis = false

    override fun setup() {
        super.setup()

        if (isReal) {
            updateWhenChanged("showDirection")
            updateWhenChanged("style")
            updateWhenChanged("showIntercardinals")
            updateWhenChanged("showBearing")
            updateWhenChanged("showAxis")
        }
    }

    override fun getText(): String {
        val yaw = if (isReal) cameraYaw ?: return defaultText else PREVIEW_YAW
        val bearing = Facing.bearingOf(yaw)
        val facing = if (showIntercardinals) {
            Facing.parse(yaw)
        } else {
            CARDINALS[(bearing / 90f).roundToInt() % 4]
        }

        if (!showDirection) {
            return buildString {
                append(bearing.roundToInt() % 360).append('°')

                if (showAxis) {
                    append(' ').append(axisOf(facing))
                }
            }
        }

        return buildString {
            append(if (style == 1) facing.abbreviated else facing.full)

            if (showAxis) {
                append(' ').append(axisOf(facing))
            }

            if (showBearing) {
                append(" (").append(bearing.roundToInt() % 360).append("°)")
            }
        }
    }

    override fun updateFrequency(): Long = 50.milliseconds.inWholeNanoseconds

    private fun axisOf(facing: Facing): String = when (facing) {
        Facing.NORTH -> "-Z"
        Facing.SOUTH -> "+Z"
        Facing.EAST -> "+X"
        Facing.WEST -> "-X"
        Facing.NORTH_EAST -> "+X -Z"
        Facing.SOUTH_EAST -> "+X +Z"
        Facing.SOUTH_WEST -> "-X +Z"
        Facing.NORTH_WEST -> "-X -Z"
    }
}
