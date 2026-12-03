package org.polyfrost.evergreenhud.client.hud

import net.minecraft.client.Minecraft
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.utils.FrameTimeHelper
import org.polyfrost.evergreenhud.client.utils.GenericNumberHud
import org.polyfrost.evergreenhud.client.utils.quality
import org.polyfrost.evergreenhud.client.utils.qualityColor
import org.polyfrost.evergreenhud.client.utils.replace
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.RangeSlider
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text

private const val WORST_RATIO = 0.5
private const val PREVIEW_BASELINE = 144.0
private const val PREVIEW_FPS = 141
private val PREVIEW_DATA = FrameTimeHelper.FrameData(0.08, 7_142_857.0, 7_092_198.0, 8_000_000.0, 9_000_000.0, 9_500_000.0, 12_000_000.0, 0)

class FpsHud : GenericNumberHud(
    title = "FPS",
    category = Category.INFO,
) {
    @Text(title = "Format String", description = "Use #avg for average, #med or #p50 for median, #fps for fps, #p95 for 95th percentile, #p99 for 99th percentile, #low1 for 1% low, #low01 for 0.1% low, #cst for consistency")
    private var formatString = "#fps"

    @Slider(title = "Update Rate", description = "Seconds between display updates. 0 updates as fast as possible.", min = 0F, max = 5F, step = 0.5F)
    private var updateRate = 1F

    @Switch(title = "Show 1% Low", description = "Shows the 1% or 0.1% low next to the value, averaged over the slowest frames of the last 10 seconds.")
    private var showLow = false

    @Dropdown(title = "Low Statistic", options = ["1% Low", "0.1% Low"])
    private var lowStatistic = 0

    @Switch(title = "Color By Value", description = "Colours the value green when FPS is near your usual, fading to red at half of it.", subcategory = "Colors")
    private var colorByValue = false

    @RangeSlider(title = "Show HUD Within Quality Range", description = "Show the FPS HUD only in a specific quality range, in %. 0-100% always shows.", min = 0F, max = 100F, step = 1F, subcategory = "Visibility")
    private var showRange = floatArrayOf(0f, 100f)

    @Number(title = "Hide Above FPS Number", description = "Hide the FPS HUD when above a specific number. 0 will always show.", min = 0F, max = 100000F, subcategory = "Visibility")
    private var hideAboveNumber = 0

    private var inRange = true

    init {
        accuracy = 0
    }

    override fun setup() {
        super.setup()

        if (isReal) {
            updateWhenChanged("formatString")
            updateWhenChanged("colorByValue")
            updateWhenChanged("updateRate")
            updateWhenChanged("showRange")
            updateWhenChanged("hideAboveNumber")
            updateWhenChanged("showLow")
            updateWhenChanged("lowStatistic")
            hideIf("lowStatistic") { !showLow }
        }
    }


    private val data get() = if (isReal) FrameTimeHelper.latest else PREVIEW_DATA

    // vanilla's counter, so the value matches the debug screen
    //~ if = 1.8.9 'Minecraft.getInstance().fps' -> 'Minecraft.getCurrentFps()'
    private val fps get() = if (isReal) Minecraft.getInstance().fps else PREVIEW_FPS
    private val baseline get() = if (isReal) FrameTimeHelper.baselineFps else PREVIEW_BASELINE

    override fun getText(): String {
        val hiddenByRange = baseline > 0.0 && qualityPercent(fps.toFloat(), baseline).let { it < showRange[0] || it > showRange[1] }
        val hiddenByNumber = hideAboveNumber > 0 && fps > hideAboveNumber

        inRange = !hiddenByRange && !hiddenByNumber
        if (isReal && (showLow || "#low" in formatString)) FrameTimeHelper.requestLows()

        val text = StringBuilder().append(formatString)
            .replace("#fps", format(fps))
            .replace("#avg", format(data.averageFps))
            .replace("#med", format(data.medianFps))
            .replace("#p50", format(data.medianFps))
            .replace("#low1", format(data.low1Fps))
            .replace("#low01", format(data.low01Fps))
            .replace("#p95", format(data.p95Fps))
            .replace("#p99", format(data.p99Fps))
            .replace("#cst", format(data.consistencyPercent))
        if (showLow) {
            if (suffix.isNotEmpty()) text.append(concatString).append(suffix)
            if (lowStatistic == 1) text.append(" | 0.1% Low: ").append(format(data.low01Fps))
            else text.append(" | 1% Low: ").append(format(data.low1Fps))
        }
        return text.toString()
    }

    override fun updateFrequency(): Long =
        if (updateRate <= 0F) -1L else (updateRate * 1_000_000_000.0).toLong()

    override fun shouldShow(): Boolean = inRange

    override fun valueColor(): PolyColor? {
        val baseline = baseline
        if (!colorByValue || baseline <= 0.0) return null
        return qualityColor(quality(fps.toFloat(), (baseline * WORST_RATIO).toFloat(), baseline.toFloat()))
    }

    private fun qualityPercent(fps: Float, baseline: Double): Float {
        val worst = (baseline * WORST_RATIO).toFloat()
        return quality(fps, worst, baseline.toFloat()) * 100F
    }
}
