package org.polyfrost.evergreenhud.client.utils

import net.minecraft.world.item.ItemStack
import org.polyfrost.compose.render.PolyBitmap
import org.slf4j.LoggerFactory
import java.lang.reflect.Method
import java.net.URI
import kotlin.math.atan2

class VisibleWaypoint(
    val id: String,
    val x: Double,
    val z: Double,
    val rgb: Int,
    val alpha: Float,
    val initial: String,
    val item: ItemStack?,
    val image: URI?,
)

/** Reads the waypoints wWaypoints is showing. Versions without its `VisibleWaypoints` API count as unsupported. */
object Waypoints {
    private val LOGGER = LoggerFactory.getLogger("EvergreenHUD/Waypoints")

    private class Api {
        private val waypoint = Class.forName("com.wwaypoints.api.VisibleWaypoint")
        val get: Method = Class.forName("com.wwaypoints.api.VisibleWaypoints").getMethod("get")
        val id: Method = waypoint.getMethod("id")
        val x: Method = waypoint.getMethod("x")
        val z: Method = waypoint.getMethod("z")
        val rgb: Method = waypoint.getMethod("rgb")
        val alpha: Method = waypoint.getMethod("alpha")
        val initial: Method = waypoint.getMethod("initial")
        val item: Method = waypoint.getMethod("item")
        val image: Method = waypoint.getMethod("image")
    }

    private var api: Api? = runCatching { Api() }.getOrNull()

    private val images = HashMap<URI, PolyBitmap?>()

    val isSupported: Boolean get() = api != null

    /** Nearest first. */
    fun visible(): List<VisibleWaypoint> {
        val api = api ?: return emptyList()
        return try {
            (api.get.invoke(null) as List<*>).map {
                VisibleWaypoint(
                    id = api.id.invoke(it) as String,
                    x = api.x.invoke(it) as Double,
                    z = api.z.invoke(it) as Double,
                    rgb = api.rgb.invoke(it) as Int,
                    alpha = api.alpha.invoke(it) as Float,
                    initial = api.initial.invoke(it) as String,
                    item = api.item.invoke(it) as ItemStack?,
                    image = api.image.invoke(it) as URI?,
                )
            }
        } catch (e: Exception) {
            LOGGER.warn("Failed to read waypoints from wWaypoints, hiding them until restart", e)
            this.api = null
            emptyList()
        }
    }

    fun image(uri: URI): PolyBitmap? {
        if (uri !in images) {
            images[uri] = runCatching { PolyBitmap.decode(uri.toURL().readBytes()) }
                .onFailure { LOGGER.warn("Failed to load waypoint icon", it) }
                .getOrNull()
        }
        return images[uri]
    }

    /** Compass bearing of a point [dx] blocks east and [dz] blocks south, in the range of [Facing.bearingOf]. */
    fun bearingTo(dx: Double, dz: Double): Float {
        val bearing = Math.toDegrees(atan2(dx, -dz)).toFloat()
        return if (bearing < 0f) bearing + 360f else bearing
    }
}
