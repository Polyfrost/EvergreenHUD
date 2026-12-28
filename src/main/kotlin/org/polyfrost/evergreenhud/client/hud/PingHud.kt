package org.polyfrost.evergreenhud.client.hud

//? if = 1.8.9 {
/*import net.minecraft.network.packet.s2c.play.StatsS2CPacket
import org.polyfrost.evergreenhud.client.hooks.StatsPing
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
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
                if (hud !is PingHud || hud.hidden || !hud.shouldShow()) continue
                if (interval == -1 || hud.sampleIntervalTicks < interval) interval = hud.sampleIntervalTicks
            }
            return interval
        }
        //?}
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
    //?} else
    //private var recordedReply = 0L

    override fun showsLive(): Boolean = showInSinglePlayer || !mc.hasSingleplayerServer()

    override fun setup() {
        super.setup()
        handlers = listOf(eventHandler { _: ServerChangedEvent ->
            resetStats()
        })

        //? if = 1.8.9 {
        /*if (isReal) {
            handlers += eventHandler<TickEvent.Start> {
                if (mc.level != null && !mc.hasSingleplayerServer() && !hidden && shouldShow()) StatsPing.poll(updateRate)
            }
            handlers += eventHandler { (packet): PacketEvent.Receive ->
                if (packet is StatsS2CPacket) StatsPing.received()
            }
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
    }

    override fun updateFrequency(): Long {
        return updateRate.milliseconds.inWholeNanoseconds
    }

    override fun getText(): String {
        if (!isReal) {
            lastPing = PREVIEW_PING
            return render(PREVIEW_PING, PREVIEW_AVG_PING, PREVIEW_HIGH_PING)
        }
        val ping = measuredPing() ?: serverReportedPing() ?: singleplayerPing()
        lastPing = ping
        if (ping == null) return formatString.replace("#ping", "-1").replace("#avg", "-1").replace("#high", "-1")
        //? if = 1.8.9 {
        /*val reply = StatsPing.replies
        val measured = StatsPing.latency
        if (reply != recordedReply && measured != null) {
            recordedReply = reply
            recordSample(measured)
        }
        if (sampleCount == 0L) return render(ping, ping, ping)
        *///?} else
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
        //? if = 1.8.9
        //StatsPing.reset()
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
    /*private fun measuredPing(): Long? = StatsPing.latency

    private fun serverReportedPing(): Long? =
        mc.player?.uuid?.let { mc.connection?.getPlayerInfo(it)?.ping?.toLong() }
    *///?}
}
