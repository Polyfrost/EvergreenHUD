package org.polyfrost.evergreenhud.client.hud


//? if > 1.8.9 {
import net.minecraft.network.protocol.common.ClientboundPingPacket
//?} else
//import net.minecraft.network.packet.s2c.play.InventoryMenuConfirmS2CPacket
import net.minecraft.client.Minecraft
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.ServerChangedEvent
import org.polyfrost.evergreenhud.client.utils.GenericNumberHud
import org.polyfrost.evergreenhud.client.utils.quality
import org.polyfrost.evergreenhud.client.utils.qualityColor
import org.polyfrost.evergreenhud.client.utils.replace
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler

class TpsHud : GenericNumberHud(
    title = "TPS",
    category = Category.INFO,
) {
    @Text(title = "Format String", description = "Use #tps for the current tps, #avg for the average, #low for the lowest. Average and lowest reset when you change server.")
    private var formatString = "#tps"

    @Switch(title = "Color By Value", description = "Colours the value green at the server's tick rate (usually 20), fading to red at 75% of that or lower.", subcategory = "Colors")
    private var colorByValue = false

    private var useTickPings = false

    private val timeSamples = ArrayDeque<TimeSample>()

    @Volatile
    private var pausedAt = 0L

    private val pingTimes = ArrayDeque<Long>()

    private var sampleCount = 0L
    private var sampleSum = 0.0
    private var lowest = 0f

    private val recent = ArrayDeque<Float>()

    private var handlers = emptyList<EventHandler<*>>()

    override fun setup() {
        super.setup()

        handlers = listOf(
            eventHandler { (ip, _, _): ServerChangedEvent ->
                useTickPings = isHypixel(ip)
                timeSamples.clear()
                pingTimes.clear()
                resetStats()
                updateAndRecalculate()
            },
            eventHandler { (packet): PacketEvent.Receive ->
                when (packet) {
                    //? if > 1.8.9 {
                    is ClientboundSetTimePacket -> if (!useTickPings) onTimeUpdate(packet.gameTime)
                    //?} else
                    //is ClientboundSetTimePacket -> if (!useTickPings) onTimeUpdate(packet.time)
                    //? if > 1.8.9 {
                    is ClientboundPingPacket -> if (useTickPings) onTickPing()
                    //?} else
                    //is InventoryMenuConfirmS2CPacket -> if (useTickPings && packet.menuId == 0 && !packet.accepted) onTickPing()
                }
            },
            eventHandler { _: TickEvent.End ->
                if (Minecraft.getInstance().isPaused) pausedAt = System.currentTimeMillis()
            },
        )

        if (isReal) {
            updateWhenChanged("formatString")
            updateWhenChanged("colorByValue")
        }
    }

    override fun remove() {
        super.remove()
        handlers.forEach { it.unregister() }
        handlers = emptyList()
    }

    private fun onTimeUpdate(gameTime: Long) {
        //? if > 1.8.9 {
        if (Minecraft.getInstance().level?.tickRateManager()?.isFrozen == true) {
            timeSamples.clear()
            return
        }
        //?}
        val now = System.currentTimeMillis()
        val last = timeSamples.lastOrNull()
        if (last != null) {
            val ticks = gameTime - last.gameTime
            val maxPlausible = maxOf(MAX_PLAUSIBLE_TPS, targetTps * PLAUSIBLE_FACTOR)
            if (ticks < 0L || ticks > (now - last.millis) * maxPlausible / 1000f + JUMP_SLACK_TICKS) {
                timeSamples.clear()
                resetStats()
                updateAndRecalculate()
            } else if (pausedAt >= last.millis) {
                timeSamples.clear()
            }
        }
        timeSamples.addLast(TimeSample(now, gameTime))

        while (timeSamples.size > MIN_WINDOW_SAMPLES && now - timeSamples.first().millis > TIME_WINDOW_MS) {
            timeSamples.removeFirst()
        }

        val first = timeSamples.first()
        val span = now - first.millis
        if (span < MIN_TIME_SPAN_MS) return
        record((gameTime - first.gameTime) * 1000f / span)
    }

    private fun onTickPing() {
        val now = System.currentTimeMillis()
        pingTimes.addLast(now)

        while (pingTimes.size > 2 && now - pingTimes.first() > WINDOW_MS) {
            pingTimes.removeFirst()
        }

        val span = now - pingTimes.first()
        if (pingTimes.size < 2 || span <= 0L) return
        record((pingTimes.size - 1) * 1000f / span)
    }

    private fun record(measured: Float) {
        recent.addLast(measured)
        while (recent.size > SAMPLE_WINDOW) recent.removeFirst()
        val tps = median(recent).coerceIn(0f, targetTps)
        lowest = if (sampleCount == 0L) tps else minOf(lowest, tps)
        sampleCount++
        sampleSum += tps
        value = tps
        updateWithText(render(tps))
    }

    private fun render(tps: Float): String {
        val average = if (sampleCount == 0L) tps else (sampleSum / sampleCount).toFloat()
        return StringBuilder().append(formatString)
            .replace("#tps", format(tps))
            .replace("#avg", format(average))
            .replace("#low", format(if (sampleCount == 0L) tps else lowest))
            .toString()
    }

    override fun getText(): String? = if (isReal) {
        super.getText()
    } else {
        StringBuilder().append(formatString)
            .replace("#tps", format(PREVIEW_TPS))
            .replace("#avg", format(PREVIEW_AVG_TPS))
            .replace("#low", format(PREVIEW_LOW_TPS))
            .toString()
    }

    override fun valueColor(): PolyColor? {
        if (!colorByValue || (isReal && recent.isEmpty())) return null
        val target = if (isReal) targetTps else PERFECT_TPS
        return qualityColor(quality(if (isReal) value else PREVIEW_TPS, target * LOW_FRACTION, target))
    }

    private fun resetStats() {
        sampleCount = 0L
        sampleSum = 0.0
        lowest = 0f
        recent.clear()
    }

    private val targetTps: Float
        get() {
            //? if > 1.8.9 {
            return Minecraft.getInstance().level?.tickRateManager()?.tickrate() ?: PERFECT_TPS
            //?} else
            //return PERFECT_TPS
        }

    private class TimeSample(val millis: Long, val gameTime: Long)

    private companion object {
        const val WINDOW_MS = 1000L

        const val TIME_WINDOW_MS = 3000L
        const val MIN_TIME_SPAN_MS = 900L
        const val MIN_WINDOW_SAMPLES = 3
        const val MAX_PLAUSIBLE_TPS = 100f
        const val PLAUSIBLE_FACTOR = 5f
        const val JUMP_SLACK_TICKS = 100L
        const val PERFECT_TPS = 20f

        const val LOW_FRACTION = 0.75f

        const val PREVIEW_TPS = 19.97f
        const val PREVIEW_AVG_TPS = 19.85f
        const val PREVIEW_LOW_TPS = 18.4f

        const val SAMPLE_WINDOW = 5

        fun median(samples: Collection<Float>): Float {
            val sorted = samples.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2f else sorted[mid]
        }

        fun isHypixel(ip: String?): Boolean {
            val host = ip?.substringBefore(':')?.trimEnd('.')?.lowercase() ?: return false
            return host == "hypixel.net" || host.endsWith(".hypixel.net")
        }
    }
}
