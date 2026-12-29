package org.polyfrost.evergreenhud.client.hud

//? if = 1.8.9 {
/*import net.minecraft.client.network.ServerAddress
import net.minecraft.client.network.handler.ClientQueryPacketHandler
import net.minecraft.network.Connection
import net.minecraft.network.NetworkProtocol
import net.minecraft.network.packet.c2s.handshake.HandshakeC2SPacket
import net.minecraft.network.packet.c2s.query.PingC2SPacket
import net.minecraft.network.packet.c2s.query.ServerStatusC2SPacket
import net.minecraft.network.packet.s2c.query.PingS2CPacket
import net.minecraft.network.packet.s2c.query.ServerStatusS2CPacket
import net.minecraft.network.chat.Component as MinecraftText
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.utils.v1.Multithreading
import java.net.InetAddress
*///?}
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.ServerChangedEvent
import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.client.utils.quality
import org.polyfrost.evergreenhud.client.utils.qualityColor
import org.polyfrost.evergreenhud.client.utils.replace
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.time.Duration.Companion.milliseconds

class PingHud : CachedTextHud(
    title = "Ping",
    category = Category.INFO,
) {
    companion object {
        private const val BEST_PING = 30f

        private const val WORST_PING = 200f

        private const val PREVIEW_PING = 42L
        private const val PREVIEW_AVG_PING = 48L
        private const val PREVIEW_HIGH_PING = 87L

        //? if > 1.8.9 {
        private const val MS_PER_TICK = 50

        @JvmStatic
        fun sampleIntervalTicks(): Int {
            var interval = -1
            for (hud in HudManager.activeInstances) {
                if (hud !is PingHud || (hud.effectivelyHidden && !hud.keepBgWhenHidden) || !hud.shouldShow()) continue
                if (interval == -1 || hud.sampleIntervalTicks < interval) interval = hud.sampleIntervalTicks
            }
            return interval
        }
        //?} else {
        /*private const val TIMEOUT_MS = 5_000L
        private fun now() = System.nanoTime() / 1_000_000L
        *///?}
    }

    //? if > 1.8.9 {
    @Slider(title = "Update Rate (ms)", min = 250F, max = 5000F, step = 250F)
    var updateRate = 500
    //?} else {
    /*@Slider(title = "Update Rate (ms)", min = 1000F, max = 5000F, step = 250F)
    var updateRate = 1000
    *///?}

    @Text(title = "Format String", description = "Use #ping for the current ping, #avg for the average, #high for the highest. Average and highest reset when you change server.")
    private var formatString = "#pingms"

    @Switch(title = "Show in Single Player")
    var showInSinglePlayer = true

    @Switch(title = "Color By Value", description = "Colours the value green at 30ms or less, fading to red at 200ms and above.", subcategory = "Colors")
    private var colorByValue = false

    private var sampleCount = 0L
    private var sampleSum = 0.0
    private var highest = 0L
    private var lastPing: Long? = null

    private var handlers = emptyList<EventHandler<*>>()

    //? if > 1.8.9 {
    private val sampleIntervalTicks get() = (updateRate / MS_PER_TICK).coerceAtLeast(1)
    //?} else {
    /*@Volatile private var ping: Long? = null
    @Volatile private var connection: Connection? = null
    private var statusAddress: String? = null
    @Volatile private var requestStarted = 0L
    private var nextRequest = 0L
    @Volatile private var generation = 0L
    *///?}

    override fun showsLive(): Boolean = showInSinglePlayer || !mc.hasSingleplayerServer()

    override fun setup() {
        super.setup()
        handlers = listOf(eventHandler { _: ServerChangedEvent ->
            resetStats()
        })

        //? if = 1.8.9 {
        /*handlers += eventHandler<TickEvent.Start> {
            connection?.let { conn -> if (conn.isConnected) conn.tick() else conn.handleDisconnection() }
            val address = mc.currentServer?.ip?.takeIf { mc.level != null }
            if (address != statusAddress) {
                cancelPing()
                statusAddress = address
            }
            val now = now()
            if (requestStarted != 0L && now - requestStarted >= TIMEOUT_MS) finish(generation, null)
            if (isReal && (!effectivelyHidden || keepBgWhenHidden) && shouldShow() && requestStarted == 0L && now >= nextRequest) address?.let(::requestPing)
        }
        *///?}

        if (isReal) {
            updateWhenChanged("showInSinglePlayer")
            updateWhenChanged("formatString")
            updateWhenChanged("colorByValue")
        }
    }

    override fun remove() {
        super.remove()
        handlers.forEach { it.unregister() }
        handlers = emptyList()
        //? if = 1.8.9
        //cancelPing()
    }

    override fun updateFrequency(): Long {
        return updateRate.milliseconds.inWholeNanoseconds
    }

    override fun getText(): String {
        if (!isReal) {
            lastPing = PREVIEW_PING
            return render(PREVIEW_PING, PREVIEW_AVG_PING, PREVIEW_HIGH_PING)
        }
        //? if > 1.8.9 {
        val ping = measuredPing() ?: serverReportedPing() ?: singleplayerPing()
        //?} else
        //val ping = ping ?: singleplayerPing()
        lastPing = ping
        if (ping == null) return formatString.replace("#ping", "-1").replace("#avg", "-1").replace("#high", "-1")
        //? if > 1.8.9
        recordSample(ping)
        return render(ping, (sampleSum / sampleCount).toLong(), highest)
    }

    private fun render(ping: Long, average: Long, highest: Long): String {
        return StringBuilder().append(formatString)
            .replace("#ping", ping.toString())
            .replace("#avg", average.toString())
            .replace("#high", highest.toString())
            .toString()
    }

    private fun recordSample(ping: Long) {
        highest = if (sampleCount == 0L) ping else maxOf(highest, ping)
        sampleCount++
        sampleSum += ping
    }

    override fun valueColor(): PolyColor? {
        val ping = lastPing
        if (!colorByValue || ping == null) return null
        return qualityColor(quality(ping.toFloat(), WORST_PING, BEST_PING))
    }

    private fun singleplayerPing(): Long? = if (mc.hasSingleplayerServer()) 0L else null

    private fun resetStats() {
        sampleCount = 0L
        sampleSum = 0.0
        highest = 0L
        lastPing = null
    }

    //? if > 1.8.9 {
    private fun measuredPing(): Long? {
        if (mc.connection == null) return null
        val logger = mc.debugOverlay?.pingLogger ?: return null
        val size = logger.size()
        return if (size == 0) null else logger.get(size - 1)
    }

    private fun serverReportedPing(): Long? =
        mc.player?.uuid?.let { mc.connection?.getPlayerInfo(it)?.latency?.toLong() }
    //?} else {
    /*private fun requestPing(addressString: String) {
        requestStarted = now()
        val requestGeneration = generation
        Multithreading.submit {
            try {
                val address = ServerAddress.parse(addressString)
                val next = Connection.connect(InetAddress.getByName(address.address), address.port, false)
                val cancelled = synchronized(this) {
                    if (requestGeneration != generation) return@synchronized true
                    next.listener = PingHandler(next, requestGeneration)
                    connection = next
                    false
                }
                if (cancelled) {
                    next.channel.close()
                    return@submit
                }
                next.send(HandshakeC2SPacket(47, address.address, address.port, NetworkProtocol.STATUS))
                next.send(ServerStatusC2SPacket())
            } catch (_: Exception) {
                finish(requestGeneration, null)
            }
        }
    }

    private fun finish(requestGeneration: Long, result: Long?) {
        val closing = synchronized(this) {
            if (requestGeneration != generation) return
            if (result != null) {
                ping = result
                lastPing = result
                recordSample(result)
            }
            generation++
            nextRequest = now() + updateRate
            requestStarted = 0L
            takeConnection()
        }
        closing?.channel?.close()
    }

    private fun cancelPing() {
        val closing = synchronized(this) {
            generation++
            ping = null
            lastPing = null
            nextRequest = 0L
            requestStarted = 0L
            takeConnection()
        }
        closing?.channel?.close()
    }

    private fun takeConnection(): Connection? = connection.also { connection = null }

    private inner class PingHandler(
        private val connection: Connection,
        private val requestGeneration: Long,
    ) : ClientQueryPacketHandler {
        private var started = 0L
        override fun handleServerStatus(packet: ServerStatusS2CPacket) {
            started = now()
            connection.send(PingC2SPacket(started))
        }
        override fun handlePing(packet: PingS2CPacket) = finish(requestGeneration, now() - started)
        override fun onDisconnect(reason: MinecraftText) = finish(requestGeneration, null)
    }
    *///?}
}
