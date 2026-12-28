package org.polyfrost.evergreenhud.client.hooks

//? if = 1.8.9 {
/*import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket
import org.polyfrost.oneconfig.utils.v1.dsl.mc

/** 1.8.9 has no in-game ping packet, so this times statistics requests on the game connection. */
object StatsPing {
    private const val TIMEOUT_MS = 5_000L

    private var sentAt = 0L
    private var awaiting = false

    var latency: Long? = null
        @Synchronized get
        private set

    /** Goes up by one for each reply. */
    var replies = 0L
        @Synchronized get
        private set

    fun poll(intervalMs: Int) {
        val connection = mc.connection ?: return
        if (begin(now(), intervalMs)) connection.sendPacket(ClientStatusC2SPacket(ClientStatusC2SPacket.Status.REQUEST_STATS))
    }

    @Synchronized
    private fun begin(now: Long, intervalMs: Int): Boolean {
        val elapsed = now - sentAt
        if (awaiting) {
            if (elapsed < TIMEOUT_MS) return false
            latency = null
        } else if (sentAt != 0L && elapsed < intervalMs) return false
        sentAt = now
        awaiting = true
        return true
    }

    @Synchronized
    fun received() {
        if (!awaiting) return
        awaiting = false
        latency = now() - sentAt
        replies++
    }

    @Synchronized
    fun reset() {
        sentAt = 0L
        awaiting = false
        latency = null
    }

    private fun now() = System.nanoTime() / 1_000_000L
}
*///?}
