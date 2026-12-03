package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.utils.decimalFormat
import com.sun.management.OperatingSystemMXBean
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import java.lang.management.ManagementFactory
import java.text.DecimalFormat
import kotlin.time.Duration.Companion.seconds
//? if > 1.8.9 {
import oshi.SystemInfo
//?}

class MemoryHud : CachedTextHud(
    title = "Memory",
    category = Category.INFO,
    suffix = " GB"
) {
    @Dropdown(
        title = "Memory",
        description = "Minecraft shows the game's Java heap, like the debug screen. System shows RAM used by every program.",
        options = ["Minecraft", "System"]
    )
    var source = 0

    @RadioButton(
        title = "Display Type",
        options = ["Absolute", "Percentage"]
    )
    var displayType = 0

    @Switch(title = "Trailing Zeros")
    var trailingZeros = false

    @Number(title = "Update Frequency (requires restart)", min = 0.5F, max = 5F)
    var updateFrequency = 0.5F

    private val df: DecimalFormat get() = decimalFormat(1, trailingZeros, displayType == 1)

    private val osBean = ManagementFactory.getOperatingSystemMXBean() as? OperatingSystemMXBean

    //? if > 1.8.9 {
    private val globalMemory by lazy { runCatching { SystemInfo().hardware.memory }.getOrNull() }
    //?}

    override val legacySuffixes = mapOf("GB" to " GB")

    override fun setup() {
        super.setup()
        if (isReal) {
            hideIf("source") { osBean == null }
            updateWhenChanged("source")

            addCallback("trailingZeros") { _: Boolean ->
                updateAndRecalculate()
                false
            }

            addCallback("displayType") { value: Int ->
                suffix = when (value) {
                    1 -> ""
                    else -> " GB"
                }

                updateAndRecalculate()
                false
            }
        }
    }

    override fun updateFrequency(): Long {
        return updateFrequency.toDouble().seconds.inWholeNanoseconds
    }

    override fun getText(): String {
        if (!isReal) return df.format(if (displayType == 1) 0.42 else 3.4).trim()
        val usedMb: Long
        val totalMb: Long
        val system = if (source == 1) systemMemory() else null
        if (system != null) {
            totalMb = bytesToMb(system.second)
            usedMb = bytesToMb(system.second - system.first)
        } else {
            val r = Runtime.getRuntime()
            totalMb = bytesToMb(r.maxMemory())
            usedMb = bytesToMb(r.totalMemory() - r.freeMemory())
        }
        return df.format(when (displayType) {
            1 -> usedMb.toDouble() / totalMb.toDouble()
            else -> usedMb / 1024.0
        }).trim()
    }

    @Suppress("DEPRECATION")
    private fun systemMemory(): Pair<Long, Long>? {
        //? if > 1.8.9 {
        globalMemory?.let { memory -> return memory.available to memory.total }
        //?}
        val os = osBean ?: return null
        return os.freePhysicalMemorySize to os.totalPhysicalMemorySize
    }

    private fun bytesToMb(bytes: Long): Long {
        return bytes / 1024L / 1024L
    }
}
