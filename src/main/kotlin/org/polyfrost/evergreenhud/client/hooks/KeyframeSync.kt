package org.polyfrost.evergreenhud.client.hooks

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.hud.v1.Hud
import java.lang.ref.WeakReference
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Collections
import java.util.WeakHashMap
import java.util.function.BiConsumer
import java.util.function.BooleanSupplier
import java.util.function.Consumer
import java.util.function.Function
import java.util.function.LongSupplier
import java.util.function.Supplier

object KeyframeSync {
    private const val WALL_CLOCK = "evergreenhud:wall_clock"

    private val share = FabricLoader.getInstance().objectShare

    private val tracked: MutableSet<Synced> = Collections.newSetFromMap(WeakHashMap())

    private var wasReplaying = false

    val replaying: Boolean get() = (share.get("keyframe:replaying") as? BooleanSupplier)?.asBoolean == true

    fun initialize() {
        if (!FabricLoader.getInstance().isModLoaded("keyframe")) return
        register(WALL_CLOCK) {
            val now = System.currentTimeMillis()
            "$now,${ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds}"
        }
        eventHandler { _: TickEvent.End ->
            val now = replaying
            if (!now && !wasReplaying) return@eventHandler
            wasReplaying = now
            tracked.toList().forEach(Synced::refreshFromPlayback)
        }
    }

    fun channel(hud: Hud, name: String = "text"): String? = hud.tree?.id?.let { "evergreenhud:$it:$name" }

    // the object share is untyped, and Keyframe publishes this entry as BiConsumer<String, Supplier<String?>>
    @Suppress("UNCHECKED_CAST")
    fun register(id: String, sampler: () -> String?) {
        share.whenAvailable("keyframe:register_channel") { _, register ->
            (register as? BiConsumer<String, Supplier<String?>>)?.accept(id, Supplier(sampler))
        }
    }

    fun <T : Any> register(owner: T, id: String, sampler: (T) -> String?) {
        val ref = WeakReference(owner)
        register(id) { ref.get()?.let(sampler) }
    }

    /** Writes the channel at the current frame. Without this call, Keyframe writes a change only at the end of a tick. */
    // the object share is untyped, and Keyframe publishes this entry as Consumer<String>
    @Suppress("UNCHECKED_CAST")
    fun write(hud: Hud, name: String) {
        val write = share.get("keyframe:write_channel") as? Consumer<String> ?: return
        channel(hud, name)?.let(write::accept)
    }

    // the object share is untyped, and Keyframe publishes this entry as Function<String, String?>
    @Suppress("UNCHECKED_CAST")
    fun replayed(id: String?): String? = id?.let { (share.get("keyframe:channel") as? Function<String, String?>)?.apply(it) }

    // HUDs ask every frame, so the channel name is only built during a replay
    fun replayed(hud: Hud, name: String = "text"): String? = if (replaying) replayed(channel(hud, name)) else null

    private var wallBase = Long.MIN_VALUE

    private var wallBaseNanos = 0L

    private fun replayedWall(): List<String>? = replayed(WALL_CLOCK)?.split(',')

    fun replayedWallClock(): Long? = replayedWall()?.getOrNull(0)?.toLongOrNull()

    fun replayedWallOffset(): ZoneOffset? =
        replayedWall()?.getOrNull(1)?.toIntOrNull()?.let { runCatching { ZoneOffset.ofTotalSeconds(it) }.getOrNull() }

    fun wallMillis(): Long {
        val recorded = replayedWallClock() ?: return System.currentTimeMillis()
        val now = nanoTime()
        if (recorded != wallBase) {
            wallBase = recorded
            wallBaseNanos = now
        }
        return recorded + ((now - wallBaseNanos) / 1_000_000L).coerceIn(0L, 50L)
    }

    fun nanoTime(): Long = (share.get("keyframe:nanos") as? LongSupplier)?.asLong ?: System.nanoTime()

    fun track(synced: Synced) {
        tracked += synced
    }

    interface Synced {
        fun refreshFromPlayback()
    }
}
