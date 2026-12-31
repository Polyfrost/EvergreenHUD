@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.render.FontManager
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.mcStyleCodes
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.evergreenhud.client.utils.media.HudMedia
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.lyrics.LyricLine
import org.polyfrost.mediasession.lyrics.LyricWord
import org.polyfrost.mediasession.lyrics.Lyrics
import org.polyfrost.mediasession.lyrics.LyricsProviders
import org.polyfrost.mediasession.lyrics.LyricsScript
import org.polyfrost.mediasession.lyrics.parseLrc
import org.polyfrost.oneconfig.api.config.v1.Properties.ktProperty
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.DraggableList
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudAnchor
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.platform.v1.Platform
import java.text.Bidi
import java.util.IdentityHashMap
import java.util.function.Supplier
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val FONT_SIZE = 9f
private const val INSET = MediaCardLayout.INSET
private const val CREDIT_SIZE = 4.5f
private const val ROW_HEIGHT = 11f
private const val LINE_GAP = 5f
private const val MIN_WIDTH = 60f
private const val MAX_WIDTH = 220f
private const val CARD_GAP = 4f
private const val FRAME_MS = 16L
private const val IDLE_MS = 100L
private const val NANOS_PER_MS = 1_000_000L
private const val FRAME_NS = FRAME_MS * NANOS_PER_MS
private const val IDLE_NS = IDLE_MS * NANOS_PER_MS
private const val HEIGHT_SETTLED = 0.01f

private const val FADE_MS = 320f
private const val HEIGHT_SMOOTHING_MS = 120.0
private const val POP_MS = 220f

private const val SPRING_DAMPING = 0.9f
private const val SPRING_OMEGA = 11f
private const val SPRING_SETTLED_MS = 1500f
private const val SCROLL_STAGGER_MS = 45f
private const val IDLE_SCALE = 0.95f

private const val LIFT = 0.5f
private const val SUNG_LIFT = 0.6f
private const val GLOW_ALPHA = 0.3f
private const val GLOW_SPREAD = 0.7f
private const val FEATHER = 4f
private const val FEATHER_STEPS = 4
private const val LETTER_MIN_MS = 1000L
private const val MIN_MOTION_MS = 450L
private const val LETTER_MAX = 12
private const val LETTER_SCALE = 0.08f
private const val LETTER_LIFT = 0.6f

private const val PAUSE_MS = 4000L
private const val PAUSE_DELAY_MS = 800L

private const val UNSUNG_ALPHA = 0.5f
private const val OTHER_ALPHA = 0.35f
private const val DISTANT_FADE = 0.3f
private const val MIN_DISTANT_ALPHA = 0.25f

private const val TEXT_CUSTOM = 1
private const val TEXT_ALBUM_ART = 2
private const val TEXT_ALBUM_AVERAGE = 3

private const val HIGHLIGHT_ACCENT = 1
private const val HIGHLIGHT_ALBUM_ART = 2
private const val HIGHLIGHT_ALBUM_AVERAGE = 3

private const val EXAMPLE_LOOP_MS = 14_000L
private val EXAMPLE: Lyrics = checkNotNull(
    parseLrc(
        """
        [00:00.40]Lyrics follow along
        [00:03.00]word by word as you listen
        [00:09.30]synced to your music
        """.trimIndent(),
    ),
)

private val PLAIN_WORD = Regex("""\S+\s*""")

private val NO_WIDTHS = FloatArray(0)

private class Placed(val startMs: Long, val endMs: Long, val text: String, val trimmed: String, val x: Float, val ink: Float) {
    private var letterTexts: Array<String>? = null

    var letterWidths: FloatArray = NO_WIDTHS
        private set

    fun letters(label: Label): Array<String> {
        letterTexts?.let { return it }
        val texts = Array(trimmed.length) { trimmed[it].toString() }
        letterWidths = FloatArray(texts.size) { label.width(texts[it]) }
        letterTexts = texts
        return texts
    }
}

private class LineLayout(val rows: List<List<Placed>>, val bidi: Boolean) {
    val height: Float get() = rows.size.coerceAtLeast(1) * ROW_HEIGHT
    fun rowWidth(row: List<Placed>): Float = row.lastOrNull()?.let { it.x + it.ink } ?: 0f
}

private data class LyricsColors(val sung: PolyColor, val unsung: PolyColor, val other: PolyColor)

private data class GlyphMark(
    val text: String,
    val cx: Float,
    val baseline: Float,
    val width: Float,
    val scale: Float,
    val base: Int,
    val sung: Int,
    val progress: Float,
    val glow: Float,
)

private data class LyricsFrame(
    val width: Float,
    val height: Float,
    val marks: List<GlyphMark>,
    val fontName: String?,
    val shadow: Boolean,
    val pop: Float,
    val art: PolyBitmap?,
    val credit: String?,
    val creditColor: Int,
)

class LyricsHud : Hud(
    id = "lyrics.json",
    title = "Lyrics",
    category = Category.INFO,
) {
    @Number(title = "evergreenhud.lyrics.lines_before", min = 0f, max = 5f)
    var linesBefore = 1

    @Number(title = "evergreenhud.lyrics.lines_after", min = 0f, max = 5f)
    var linesAfter = 1

    @Switch(title = "evergreenhud.lyrics.match_media_width", description = "evergreenhud.lyrics.match_media_width.description")
    var matchMediaWidth = true

    @Switch(title = "evergreenhud.lyrics.wrap_text", description = "evergreenhud.lyrics.wrap_text.description")
    var wrapText = true

    @Switch(title = "evergreenhud.lyrics.word_sync", description = "evergreenhud.lyrics.word_sync.description")
    var wordSync = true

    @Switch(
        title = "evergreenhud.lyrics.estimate_words",
        description = "evergreenhud.lyrics.estimate_words.description",
    )
    var estimateWords = true

    @Switch(title = "evergreenhud.lyrics.word_bounce", description = "evergreenhud.lyrics.word_bounce.description")
    var wordBounce = true

    @Switch(title = "evergreenhud.lyrics.word_glow", description = "evergreenhud.lyrics.word_glow.description")
    var wordGlow = true

    @Slider(title = "evergreenhud.lyrics.offset_ms", description = "evergreenhud.lyrics.offset_ms.description", min = -2000f, max = 2000f, step = 50f)
    var offsetMs = 0f

    @Switch(title = "evergreenhud.lyrics.show_plain", description = "evergreenhud.lyrics.show_plain.description")
    var showPlain = false

    @Dropdown(
        title = "evergreenhud.lyrics.text_source",
        description = "evergreenhud.lyrics.text_source.description",
        options = ["evergreenhud.lyrics.text_source.option.text_color", "evergreenhud.lyrics.text_source.option.custom", "evergreenhud.lyrics.text_source.option.album_art", "evergreenhud.lyrics.text_source.option.album_art_average"],
        subcategory = "evergreenhud.category.colors",
    )
    var textSource = 0

    @Color(title = "evergreenhud.lyrics.unsung_color", description = "evergreenhud.lyrics.unsung_color.description", subcategory = "evergreenhud.category.colors")
    var unsungColor = PolyColor(0x80FFFFFF.toInt())

    @Color(title = "evergreenhud.lyrics.other_color", subcategory = "evergreenhud.category.colors")
    var otherColor = PolyColor(0x59FFFFFF)

    @Slider(title = "evergreenhud.lyrics.album_text_saturation", description = "evergreenhud.lyrics.album_text_saturation.description", min = 0f, max = 200f, step = 5f, subcategory = "evergreenhud.category.colors")
    var albumTextSaturation = 100f

    @Slider(title = "evergreenhud.lyrics.album_text_lightness", description = "evergreenhud.lyrics.album_text_lightness.description", min = -100f, max = 100f, step = 5f, subcategory = "evergreenhud.category.colors")
    var albumTextLightness = 0f

    @Dropdown(
        title = "evergreenhud.lyrics.highlight_source",
        description = "evergreenhud.lyrics.highlight_source.description",
        options = ["evergreenhud.lyrics.highlight_source.option.same_as_text", "evergreenhud.lyrics.highlight_source.option.accent_color", "evergreenhud.lyrics.highlight_source.option.album_art", "evergreenhud.lyrics.highlight_source.option.album_art_average"],
        subcategory = "evergreenhud.category.colors",
    )
    var highlightSource = 0

    @Color(title = "evergreenhud.lyrics.accent_color", subcategory = "evergreenhud.category.colors")
    var accentColor = PolyColor(0xFF7CE0A8.toInt())

    @DraggableList(
        title = "evergreenhud.lyrics.providers",
        description = "evergreenhud.lyrics.providers.description",
        subcategory = "evergreenhud.category.providers",
        checkable = true,
        options = [LyricsProviders.LRC_RED, LyricsProviders.LRCLIB, LyricsProviders.KUGOU, LyricsProviders.NETEASE],
    )
    var providers = LyricsProviders.DEFAULT.toTypedArray()

    @Dropdown(
        title = "evergreenhud.lyrics.script",
        description = "evergreenhud.lyrics.script.description",
        options = ["evergreenhud.lyrics.script.option.any", "evergreenhud.lyrics.script.option.original", "evergreenhud.lyrics.script.option.romanized"],
        subcategory = "evergreenhud.category.providers",
    )
    var script = 0

    @Switch(title = "evergreenhud.lyrics.show_provider", description = "evergreenhud.lyrics.show_provider.description", subcategory = "evergreenhud.category.providers")
    var showProvider = false

    @Switch(title = "evergreenhud.lyrics.art_background", description = "evergreenhud.lyrics.art_background.description", subcategory = "evergreenhud.category.background")
    var artBackground = false

    @Slider(title = "evergreenhud.lyrics.art_background_blur", min = 0f, max = 20f, step = 1f, subcategory = "evergreenhud.category.background")
    var artBackgroundBlur = 8f

    @Slider(title = "evergreenhud.lyrics.art_background_opacity", min = 0f, max = 100f, step = 5f, subcategory = "evergreenhud.category.background")
    var artBackgroundOpacity = 100f

    @Switch(title = "evergreenhud.lyrics.only_in_guis", description = "evergreenhud.lyrics.only_in_guis.description", subcategory = "evergreenhud.category.visibility")
    var onlyInGuis = false

    @Switch(title = "evergreenhud.lyrics.pop_in", description = "evergreenhud.lyrics.pop_in.description", subcategory = "evergreenhud.category.visibility")
    var popIn = true

    private val _staticW = mutableFloatStateOf(0f)
    override var staticW: Float get() = _staticW.floatValue; set(v) { _staticW.floatValue = v }

    private val _staticH = mutableFloatStateOf(0f)
    override var staticH: Float get() = _staticH.floatValue; set(v) { _staticH.floatValue = v }

    private var frame = mutableStateOf<LyricsFrame?>(null)

    @Transient
    private var layouts = IdentityHashMap<LyricLine, LineLayout>()

    @Transient
    private var layoutLyrics: Lyrics? = null

    @Transient
    private var layoutWidth = Float.NaN

    @Transient
    private var layoutFont: String? = null

    @Transient
    private var layoutCase = 0

    @Transient
    private var layoutWrap = false

    @Transient
    private var layoutRevision = -1

    @Transient
    private var offsetBuffer = FloatArray(0)

    @Transient
    private var frameStepNs = FRAME_NS

    @Transient
    private var songWidth = 0f

    @Transient
    private var songLyrics: Lyrics? = null

    @Transient
    private var songM = Float.NaN

    @Transient
    private var songCase = 0

    @Transient
    private var shownHeight = 0f

    @Transient
    private var plainText: List<String>? = null

    @Transient
    private var plainLength = 0L

    @Transient
    private var plainLyrics: Lyrics? = null

    @Transient
    private var popStart = 0L

    @Transient
    private var acquired = false

    @Transient
    private var offscreen = false

    @Transient
    private var hiddenLookup: MediaInfo? = null

    private var mediaAnchorChecked = false

    private var mediaAnchorId = ""

    override fun defaultPosition(): Pair<Float, Float> =
        (HudManager.guiScreenWidth - scaledWidth) / 2f to HudManager.guiScreenHeight * 0.62f

    override fun canMergeBackground(): Boolean = true

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    override fun setup() {
        super.setup()
        tree?.getProp("staticW")?.addMetadata("default", naturalWidth())
        tree?.getProp("staticH")?.addMetadata("default", naturalHeight())
        showWhen("wordBounce") { wordSync }
        showWhen("wordGlow") { wordSync }
        showWhen("estimateWords") { wordSync }
        for (option in listOf("unsungColor", "otherColor")) showWhen(option, hide = true) { textSource == TEXT_CUSTOM }
        for (option in listOf("albumTextSaturation", "albumTextLightness")) {
            showWhen(option, hide = true) { textSource == TEXT_ALBUM_ART || textSource == TEXT_ALBUM_AVERAGE || highlightSource == HIGHLIGHT_ALBUM_ART || highlightSource == HIGHLIGHT_ALBUM_AVERAGE }
        }
        showWhen("accentColor", hide = true) { highlightSource == HIGHLIGHT_ACCENT }
        for (option in listOf("artBackgroundBlur", "artBackgroundOpacity")) showWhen(option) { artBackground }
        showWhen("popIn") { onlyInGuis }
        if (isReal) {
            applyProviders()
            addCallback("providers") { applyProviders() }
            addCallback("script") { applyProviders() }
            addCallback("matchMediaWidth") { if (matchMediaWidth) mediaAnchorChecked = false }
        }
        if (!isReal || acquired) return
        acquired = true
        HudMedia.acquire()
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
        tree.set("mediaAnchorChecked", ktProperty(this::mediaAnchorChecked).addDisplayCondition(Supplier { Property.Display.HIDDEN }))
        tree.set("mediaAnchorId", ktProperty(this::mediaAnchorId).addDisplayCondition(Supplier { Property.Display.HIDDEN }))
    }

    private fun anchorToMediaCard() {
        if (isStatic) return
        if (!matchMediaWidth || isAnchored) {
            mediaAnchorChecked = true
            return
        }
        val cx = x + scaledWidth / 2f
        val cy = y + scaledHeight / 2f
        val card = HudManager.getHudsOfType(MediaHud::class.java)
            .filter { !it.hidden && it.tree != null }
            .minByOrNull { (it.x + it.scaledWidth / 2f - cx).pow(2) + (it.y + it.scaledHeight / 2f - cy).pow(2) }
            ?: return
        val snap = isAtDefaultPosition
        val below = if (snap) card.y + card.scaledHeight + CARD_GAP + scaledHeight <= HudManager.guiScreenHeight
        else cy >= card.y + card.scaledHeight / 2f
        val pivot = if (card.isAnchored) card.effectiveSelfAnchorPoint else card.effectiveGrowthAnchor
        val (top, bottom) = when (pivot) {
            HudAnchor.TopLeft, HudAnchor.Left, HudAnchor.BottomLeft -> HudAnchor.TopLeft to HudAnchor.BottomLeft
            HudAnchor.TopRight, HudAnchor.Right, HudAnchor.BottomRight -> HudAnchor.TopRight to HudAnchor.BottomRight
            else -> HudAnchor.Top to HudAnchor.Bottom
        }
        if (below) anchorTo(card, bottom, top) else anchorTo(card, top, bottom)
        if (snap) {
            anchorOffsetX = 0f
            anchorOffsetY = if (below) CARD_GAP else -CARD_GAP
            setAbsolutePosition(x, y)
        }
        mediaAnchorId = anchorTargetId
        mediaAnchorChecked = true
        save()
    }

    private fun rearmIfCardGone() {
        if (mediaAnchorId.isEmpty() || anchorTargetId == mediaAnchorId) return
        if (anchorTargetId.isEmpty() && HudManager.instanceById(mediaAnchorId) == null) mediaAnchorChecked = false
        mediaAnchorId = ""
        save()
    }

    private fun applyProviders() {
        HudMedia.lyrics.providers = providers.toList()
        HudMedia.lyrics.script = LyricsScript.values().getOrElse(script) { LyricsScript.Any }
    }

    private fun showWhen(option: String, hide: Boolean = false, condition: () -> Boolean) {
        val off = if (hide) Property.Display.HIDDEN else Property.Display.DISABLED
        addDependency(option, null) { if (condition()) Property.Display.SHOWN else off }
    }

    override fun remove() {
        if (acquired) HudMedia.release()
        acquired = false
    }

    override fun updateFrequency(): Long = if (onlyInGuis && offscreen == screenOpen()) -1L else frameStepNs

    override fun shouldShow(): Boolean {
        val shown = frame.value != null && (!onlyInGuis || screenOpen())
        if (shown && isReal && !effectivelyHidden) HudMedia.markDrawn()
        return shown
    }

    override fun update(): Boolean {
        if (isReal) rearmIfCardGone()
        if (isReal && !mediaAnchorChecked && !HudManager.isEditing && MediaHud.shownWidth > 0f && frame.value != null) anchorToMediaCard()
        val now = KeyframeSync.wallMillis()
        val wasOffscreen = offscreen
        offscreen = onlyInGuis && !screenOpen()
        if (now < popStart) popStart = now else if (!offscreen && wasOffscreen) popStart = maxOf(popStart, now - FRAME_MS)
        if (offscreen) {
            frameStepNs = IDLE_NS
            popStart = now
            shownHeight = 0f
            val info = HudMedia.current
            if (isReal && info !== hiddenLookup) {
                hiddenLookup = info
                HudMedia.lyrics.lyricsFor(info)
            }
            return false
        }
        val next = buildFrame(now)
        if (next == null) frameStepNs = IDLE_NS
        val changed = next != frame.value
        frame.value = next
        return changed
    }

    // one per-frame pass over the visible lines, words and letters; splitting it would pass a dozen locals around
    @Suppress("CyclomaticComplexMethod")
    private fun buildFrame(now: Long): LyricsFrame? {
        val info = if (isReal) HudMedia.current else null
        val found = if (isReal) HudMedia.lyrics.lyricsFor(info) else null
        val synced = found?.lyrics
        val live = synced ?: plainLyrics(info, found?.plain.orEmpty())
        val plain = synced == null && live != null
        val lyrics = live ?: EXAMPLE.takeIf { !isReal || HudManager.isEditing } ?: return null
        val position = if (live != null && info != null) HudMedia.positionAt(info, now).toLong() + offsetMs.toLong() else now % EXAMPLE_LOOP_MS
        val moving = live == null || info == null || info.playing
        val fontName = cardFont()
        val label = label(FONT_SIZE, fontName)
        val width = contentWidth(lyrics, label)
        val case = caseType
        val revision = FontManager.revision
        if (lyrics !== layoutLyrics || width != layoutWidth || fontName != layoutFont || case != layoutCase || wrapText != layoutWrap || revision != layoutRevision) {
            layoutLyrics = lyrics
            layoutWidth = width
            layoutFont = fontName
            layoutCase = case
            layoutWrap = wrapText
            layoutRevision = revision
            layouts.clear()
        }

        val lines = lyrics.lines
        val current = lyrics.lineAt(position).coerceAtLeast(0)
        val first = (current - linesBefore).coerceAtLeast(0)
        val last = (current + linesAfter).coerceAtMost(lines.lastIndex)
        fun height(i: Int): Float = layout(lines[i], label, width).height

        val targetHeight = if (isStatic) {
            (staticH - padTop - padBottom - 2f * INSET).coerceAtLeast(ROW_HEIGHT)
        } else {
            var sum = 0.0
            for (i in first..last) sum += height(i).toDouble()
            sum.toFloat() + LINE_GAP * (last - first)
        }
        shownHeight = if (isStatic || shownHeight <= 0f) targetHeight else {
            shownHeight + (targetHeight - shownHeight) * (1f - exp(-FRAME_MS / HEIGHT_SMOOTHING_MS).toFloat())
        }

        val drawFirst = (first - 1).coerceAtLeast(0)
        val drawLast = (last + 1).coerceAtMost(lines.lastIndex)
        var offsets = offsetBuffer
        if (offsets.size < drawLast - drawFirst + 2) {
            offsets = FloatArray(drawLast - drawFirst + 2)
            offsetBuffer = offsets
        }
        offsets[0] = 0f
        for (i in drawFirst..drawLast) offsets[i - drawFirst + 1] = offsets[i - drawFirst] + height(i) + LINE_GAP
        fun offset(i: Int): Float = offsets[i - drawFirst]
        fun anchor(index: Int): Float {
            var sum = 0.0
            for (i in (index - linesBefore).coerceAtLeast(0) until index.coerceAtLeast(0)) sum += (height(i) + LINE_GAP).toDouble()
            return sum.toFloat()
        }
        val sinceLine = (position - lines[current].startMs).toFloat()
        val anchorCurrent = anchor(current)
        val anchorPrevious = if (current == 0) 0f else anchor(current - 1)

        val colors = colors()
        val marks = ArrayList<GlyphMark>()
        val align = alignFraction()
        val capHeight = label.capHeight
        val wordLevel = wordSync && !plain && (lyrics.wordSynced || estimateWords)
        val motion = wordLevel && wordBounce
        val glowing = wordLevel && wordGlow
        var transitioning = false
        for (i in drawFirst..drawLast) {
            val line = lines[i]
            val settled = anchorCurrent + offset(i) - offset(current)
            val scrollMs = sinceLine - SCROLL_STAGGER_MS * (i - current + 1).coerceAtLeast(0)
            if (current != 0 && scrollMs < SPRING_SETTLED_MS) transitioning = true
            val scroll = if (current == 0) 1f else spring(scrollMs)
            val top = if (current == 0) settled else lerp(anchorPrevious + offset(i) - offset(current - 1), settled, scroll)
            val visibility = when {
                i < current - linesBefore -> 1f - scroll
                i > current + linesAfter -> 0f
                i == current + linesAfter -> scroll
                else -> 1f
            }.coerceIn(0f, 1f)
            if (visibility <= 0f) continue
            val emphasis = if (plain) 0f else when (i) {
                current -> ((position - line.startMs) / FADE_MS).coerceIn(0f, 1f) * pauseFade(line, lines.getOrNull(i + 1), position)
                current - 1 -> 1f - ((position - lines[current].startMs) / FADE_MS).coerceIn(0f, 1f)
                else -> 0f
            }
            val distance = abs(i - current)
            val dim = if (distance <= 1) 1f else (1f - DISTANT_FADE * (distance - 1)).coerceAtLeast(MIN_DISTANT_ALPHA)
            val other = (if (plain) colors.unsung else colors.other).argb.withAlphaScale(dim * visibility)
            val base = mix(other, colors.unsung.argb.withAlphaScale(visibility), emphasis)
            val sung = mix(other, colors.sung.argb.withAlphaScale(visibility), emphasis)
            val lineScale = if (motion) lerp(IDLE_SCALE, 1f, emphasis) else 1f
            val anchorX = width * align
            fun place(x: Float): Float = anchorX + (x - anchorX) * lineScale

            val layout = layout(line, label, width)
            val rows = layout.rows
            val words = wordLevel && !layout.bidi
            val bouncing = motion && words
            val wordGlowing = glowing && words
            for (r in rows.indices) {
                val row = rows[r]
                val rowOffset = (width - layout.rowWidth(row)) * align
                val baseline = top + (r * ROW_HEIGHT + (ROW_HEIGHT + capHeight) / 2f) * lineScale
                for (w in row.indices) {
                    val word = row[w]
                    val progress = when {
                        emphasis <= 0f -> 0f
                        !words -> if (position >= line.startMs) 1f else 0f
                        else -> ((position - word.startMs).toFloat() / (word.endMs - word.startMs)).coerceIn(0f, 1f)
                    }
                    val settle = if (emphasis <= 0f || !words) progress else {
                        ((position - word.startMs).toFloat() / maxOf(word.endMs - word.startMs, MIN_MOTION_MS)).coerceIn(0f, 1f)
                    }
                    val scale = lineScale * (if (bouncing) lerp(1f, wordScale(settle), emphasis) else 1f)
                    val lift = if (bouncing) LIFT * wordLift(settle) * emphasis else 0f
                    val glow = if (wordGlowing) wordGlow(settle) * emphasis else 0f
                    val cx = place(rowOffset + word.x + word.ink / 2f)
                    val trimmed = word.trimmed
                    val held = bouncing && progress > 0f && progress < 1f && word.endMs - word.startMs >= LETTER_MIN_MS && trimmed.length in 2..LETTER_MAX
                    if (!held) {
                        marks.add(GlyphMark(trimmed, cx, baseline - lift, word.ink, scale, base, sung, progress, glow))
                        continue
                    }
                    val letters = word.letters(label)
                    val letterWidths = word.letterWidths
                    val active = progress * trimmed.length
                    val envelope = (minOf(progress, 1f - progress) * 6f).coerceAtMost(1f)
                    var x = 0f
                    for (k in letters.indices) {
                        val letter = letters[k]
                        val letterWidth = letterWidths[k]
                        val falloff = envelope / (1f + abs(k + 0.5f - active).pow(2.8f))
                        val letterScale = scale * (1f + LETTER_SCALE * falloff)
                        val letterCx = cx + (x + letterWidth / 2f - word.ink / 2f) * scale
                        val letterGlow = if (wordGlowing) maxOf(glow, falloff) else 0f
                        marks.add(GlyphMark(letter, letterCx, baseline - lift - LETTER_LIFT * falloff, letterWidth, letterScale, base, sung, (active - k).coerceIn(0f, 1f), letterGlow))
                        x += letterWidth
                    }
                }
            }
        }

        val pop = if (onlyInGuis && popIn && !HudManager.isEditing) ((now - popStart) / POP_MS).coerceIn(0f, 1f) else 1f
        frameStepNs = when {
            live == null || HudManager.isEditing || pop < 1f || abs(targetHeight - shownHeight) > HEIGHT_SETTLED -> FRAME_NS
            colors.sung.chroma || colors.unsung.chroma || colors.other.chroma -> FRAME_NS
            !moving -> IDLE_NS
            transitioning -> FRAME_NS
            else -> nextEventStep(lines, current, position, wordLevel && !layout(lines[current], label, width).bidi)
        }

        return LyricsFrame(
            width = width,
            height = shownHeight,
            marks = marks,
            fontName = fontName,
            shadow = showShadow,
            pop = pop,
            art = if (artBackground && live != null) HudMedia.art else null,
            credit = live?.source?.takeIf { showProvider && it.isNotEmpty() },
            creditColor = colors.other.argb,
        )
    }

    private fun plainLyrics(info: MediaInfo?, text: List<String>): Lyrics? {
        if (!showPlain || info == null || info.lengthMs <= 0L) return null
        if (text === plainText && info.lengthMs == plainLength) return plainLyrics
        plainText = text
        plainLength = info.lengthMs
        plainLyrics = spread(text.filter { it.isNotBlank() }, info.lengthMs)
        return plainLyrics
    }

    private fun spread(text: List<String>, lengthMs: Long): Lyrics? {
        if (text.isEmpty()) return null
        val lines = text.mapIndexed { i, line ->
            val start = lengthMs * i / text.size
            val end = lengthMs * (i + 1) / text.size
            LyricLine(start, end, PLAIN_WORD.findAll(line).map { LyricWord(it.value, start, end) }.toList())
        }
        return Lyrics(lines, wordSynced = false)
    }

    private fun nextEventStep(lines: List<LyricLine>, current: Int, position: Long, wordLevel: Boolean): Long {
        val line = lines[current]
        val next = lines.getOrNull(current + 1)
        if (position >= line.startMs && position - line.startMs < FADE_MS) return FRAME_NS
        var event = Long.MAX_VALUE
        if (line.startMs > position) event = line.startMs
        if (next != null && next.startMs > position) event = minOf(event, next.startMs)
        if ((next?.startMs ?: Long.MAX_VALUE) - line.endMs >= PAUSE_MS) {
            val fadeStart = line.endMs + PAUSE_DELAY_MS
            if (position >= fadeStart && position - fadeStart < FADE_MS) return FRAME_NS
            if (fadeStart > position) event = minOf(event, fadeStart)
        }
        if (wordLevel) {
            val words = line.words
            for (i in words.indices) {
                val word = words[i]
                if (word.startMs > position) {
                    event = minOf(event, word.startMs)
                } else if (position - word.startMs < maxOf(word.endMs - word.startMs, MIN_MOTION_MS)) {
                    return FRAME_NS
                }
            }
        }
        if (event == Long.MAX_VALUE) return IDLE_NS
        return (event - position).coerceIn(FRAME_MS, IDLE_MS) * NANOS_PER_MS
    }

    private fun pauseFade(line: LyricLine, next: LyricLine?, position: Long): Float {
        val gap = (next?.startMs ?: Long.MAX_VALUE) - line.endMs
        if (gap < PAUSE_MS) return 1f
        return 1f - ((position - line.endMs - PAUSE_DELAY_MS) / FADE_MS).coerceIn(0f, 1f)
    }

    private fun layout(line: LyricLine, label: Label, maxWidth: Float): LineLayout = layouts.getOrPut(line) {
        val rows = ArrayList<List<Placed>>()
        var row = ArrayList<Placed>()
        var x = 0f
        for (word in line.words) {
            val text = applyCase(word.text)
            val trimmed = text.trimEnd()
            val ink = label.width(trimmed)
            if (wrapText && row.isNotEmpty() && x + ink > maxWidth) {
                rows.add(row)
                row = ArrayList()
                x = 0f
            }
            row.add(Placed(word.startMs, word.endMs, text, trimmed, x, ink))
            x += label.width(text)
        }
        if (row.isNotEmpty()) rows.add(row)
        val joined = rows.joinToString("") { words -> words.joinToString("") { it.text } }
        if (!Bidi.requiresBidi(joined.toCharArray(), 0, joined.length)) return@getOrPut LineLayout(rows, false)
        LineLayout(rows.map { words ->
            val text = words.joinToString("") { it.text }
            val trimmed = text.trimEnd()
            listOf(Placed(line.startMs, line.endMs, text, trimmed, 0f, label.width(trimmed)))
        }, true)
    }

    private fun contentWidth(lyrics: Lyrics, label: Label): Float {
        if (isStatic) return (staticW - padLeft - padRight - 2f * INSET).coerceAtLeast(1f)
        val media = MediaHud.shownWidth
        if (matchMediaWidth && media > 0f) return (media / effectiveScale.coerceAtLeast(0.01f) - padLeft - padRight - 2f * INSET).coerceAtLeast(MIN_WIDTH)
        val m = label.width("M")
        val case = caseType
        if (lyrics !== songLyrics || m != songM || case != songCase) {
            songLyrics = lyrics
            songM = m
            songCase = case
            songWidth = lyrics.lines.maxOfOrNull { label.width(applyCase(it.text.trimEnd())) } ?: 0f
        }
        return songWidth.coerceIn(MIN_WIDTH, if (wrapText) MAX_WIDTH else Float.MAX_VALUE)
    }

    private fun colors(): LyricsColors {
        val text = when (textSource) {
            TEXT_ALBUM_ART -> albumColor(average = false)
            TEXT_ALBUM_AVERAGE -> albumColor(average = true)
            else -> null
        } ?: textPolyColor
        val sung = when (highlightSource) {
            HIGHLIGHT_ACCENT -> accentColor
            HIGHLIGHT_ALBUM_ART -> albumColor(average = false) ?: text
            HIGHLIGHT_ALBUM_AVERAGE -> albumColor(average = true) ?: text
            else -> text
        }
        if (textSource == TEXT_CUSTOM) return LyricsColors(sung, unsungColor, otherColor)
        return LyricsColors(sung, text.multiplyAlpha(UNSUNG_ALPHA), text.multiplyAlpha(OTHER_ALPHA))
    }

    private fun albumColor(average: Boolean): PolyColor? {
        if (!isReal || HudMedia.current == null) return null
        val argb = (if (average) HudMedia.artAverage else HudMedia.artAccent) ?: return null
        return PolyColor(adjustColor(argb, albumTextSaturation / 100f, albumTextLightness / 100f))
    }

    private fun alignFraction(): Float = when (alignment) {
        PolyAlign.TopLeft, PolyAlign.Left, PolyAlign.BottomLeft -> 0f
        PolyAlign.TopRight, PolyAlign.Right, PolyAlign.BottomRight -> 1f
        else -> 0.5f
    }

    private val isStatic: Boolean get() = staticWidth && staticW > 0f && staticH > 0f

    private fun naturalWidth(): Float = padLeft + padRight + (frame.value?.width ?: MAX_WIDTH) + 2f * INSET

    private fun naturalHeight(): Float =
        padTop + padBottom + (frame.value?.height ?: ((linesBefore + linesAfter + 1) * (ROW_HEIGHT + LINE_GAP) - LINE_GAP)) + 2f * INSET

    private fun cardFont(): String? = if (font == Font.Minecraft) mcStyleCodes().ifEmpty { null } else getPoppinsFontName()

    private fun screenOpen(): Boolean = Platform.screen().current<Any?>() != null || HudManager.isTabListVisible

    @Composable
    override fun Content() {
        val current = frame.value ?: return
        val backdrop = backdrop(current)
        val box = if (backdrop != null) PolyModifier else hudBackground()
        val sized = if (isStatic) box.size(staticW, staticH) else box
        val bounds = boxBounds(current)
        NodeBox(modifier = sized.padding(padLeft + INSET, padTop + INSET, padRight + INSET, padBottom + INSET)) {
            NodeCanvas(PolyModifier.size(current.width, current.height)) { x, y, _, h ->
                val unit = h / current.height.coerceAtLeast(0.01f)
                save()
                translate(x, y)
                scale(unit, unit)
                val popping = current.pop < 1f
                if (popping) beginPop(current.pop, backdrop?.bounds ?: Rect.makeWH(current.width, current.height))
                if (backdrop != null) drawBackdrop(backdrop)
                save()
                clipRect(bounds.left, bounds.top, bounds.width, bounds.height)
                drawMarks(current)
                restore()
                if (popping) restore()
                restore()
            }
        }
    }

    private fun boxBounds(current: LyricsFrame): Rect {
        val boxW = if (isStatic) staticW else padLeft + padRight + current.width + 2f * INSET
        val boxH = if (isStatic) staticH else padTop + padBottom + current.height + 2f * INSET
        return Rect.makeXYWH(-padLeft - INSET, -padTop - INSET, boxW, boxH)
    }

    private fun backdrop(current: LyricsFrame): MediaCardBackdrop? {
        if (!artBackground && !(onlyInGuis && popIn)) return null
        val merged = if (bgMerged) mediaMergePiece(padLeft + INSET, padTop + INSET, 1f) ?: return null else null
        if (merged != null && (!artBackground || current.art == null)) return null
        val showColor = merged == null && showBackground && hasBackground()
        val bounds = boxBounds(current)
        return MediaCardBackdrop(
            bounds = bounds,
            radius = if (showColor || artBackground) bgRadius else 0f,
            color = if (showColor) bgPolyColor else null,
            art = current.art,
            artBlur = artBackgroundBlur,
            artAlpha = artBackgroundOpacity / 100f,
            artBounds = merged?.artBounds ?: bounds,
            roundedCorners = merged?.roundedCorners ?: ALL_CORNERS,
            border = borderPolyColor.takeIf { showColor && borderEnabled && borderSize > 0f && hasBorder() },
            borderSize = borderSize,
        )
    }

    override fun onCloned() {
        frame = mutableStateOf(null)
        layouts = IdentityHashMap()
        layoutLyrics = null
        layoutWidth = Float.NaN
        layoutFont = null
        layoutCase = 0
        layoutWrap = false
        layoutRevision = -1
        offsetBuffer = FloatArray(0)
        frameStepNs = FRAME_NS
        songWidth = 0f
        songLyrics = null
        songM = Float.NaN
        songCase = 0
        shownHeight = 0f
        plainText = null
        plainLength = 0L
        plainLyrics = null
        popStart = 0L
        acquired = false
        offscreen = false
    }
}

private val GLOW_DX = floatArrayOf(-GLOW_SPREAD, GLOW_SPREAD, 0f, 0f)
private val GLOW_DY = floatArrayOf(0f, 0f, -GLOW_SPREAD, GLOW_SPREAD)

private fun RenderContext.drawMarks(frame: LyricsFrame) {
    val label = label(FONT_SIZE, frame.fontName, frame.shadow)
    val plain = label(FONT_SIZE, frame.fontName)
    val marks = frame.marks
    for (i in marks.indices) {
        val mark = marks[i]
        save()
        translate(mark.cx, mark.baseline)
        if (mark.scale != 1f) scale(mark.scale, mark.scale)
        drawGlyph(mark, label, plain)
        restore()
    }
    val credit = frame.credit ?: return
    if (!frame.creditColor.visible) return
    val small = label(CREDIT_SIZE, frame.fontName)
    with(small) { draw(credit, frame.width - small.width(credit), frame.height + INSET - CREDIT_SIZE / 3f, PolyColor(frame.creditColor)) }
}

private fun RenderContext.drawGlyph(mark: GlyphMark, label: Label, plain: Label) {
    val x = -mark.width / 2f
    if (mark.glow > 0f) {
        val halo = mark.sung.withAlphaScale(GLOW_ALPHA * mark.glow)
        if (halo.visible) for (i in GLOW_DX.indices) with(plain) { draw(mark.text, x + GLOW_DX[i], GLOW_DY[i], halo) }
    }
    if (mark.progress < 1f && mark.base.visible) with(label) { draw(mark.text, x, 0f, mark.base) }
    if (mark.progress <= 0f || !mark.sung.visible) return
    if (mark.progress >= 1f) {
        with(label) { draw(mark.text, x, 0f, mark.sung) }
        return
    }
    val edge = -FEATHER + (mark.width + FEATHER) * mark.progress
    fun slice(from: Float, to: Float, color: Int) {
        val left = from.coerceAtLeast(0f)
        val right = to.coerceAtMost(mark.width + 1f)
        if (right <= left || !color.visible) return
        save()
        clipRect(x + left, -ROW_HEIGHT * 2f, right - left, ROW_HEIGHT * 3f)
        with(plain) { draw(mark.text, x, 0f, color) }
        restore()
    }
    slice(-1f, edge, mark.sung)
    val step = FEATHER / FEATHER_STEPS
    for (k in 0 until FEATHER_STEPS) slice(edge + k * step, edge + (k + 1) * step, mark.sung.withAlphaScale(1f - (k + 0.5f) / FEATHER_STEPS))
}

private fun spring(ms: Float): Float {
    if (ms <= 0f) return 0f
    if (ms >= SPRING_SETTLED_MS) return 1f
    val t = ms / 1000f
    val damped = SPRING_OMEGA * sqrt(1f - SPRING_DAMPING * SPRING_DAMPING)
    val decay = exp(-SPRING_DAMPING * SPRING_OMEGA * t)
    return 1f - decay * (cos(damped * t) + SPRING_DAMPING * SPRING_OMEGA / damped * sin(damped * t))
}

private fun curve(t: Float, vararg keys: Float): Float {
    if (t <= keys[0]) return keys[1]
    for (i in 2 until keys.size step 2) {
        if (t > keys[i]) continue
        val f = (t - keys[i - 2]) / (keys[i] - keys[i - 2])
        return lerp(keys[i - 1], keys[i + 1], f * f * (3f - 2f * f))
    }
    return keys.last()
}

private fun wordScale(progress: Float): Float = curve(progress, 0f, 0.985f, 0.7f, 1.02f, 1f, 1f)

private fun wordLift(progress: Float): Float = curve(progress, 0f, 0f, 0.9f, 1f, 1f, SUNG_LIFT)

private fun wordGlow(progress: Float): Float = curve(progress, 0f, 0f, 0.15f, 1f, 0.6f, 1f, 1f, 0f)

private val Int.visible: Boolean get() = (this ushr 24) >= 8

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun Int.withAlphaScale(scale: Float): Int =
    ((((this ushr 24) and 0xFF) * scale).roundToInt().coerceIn(0, 255) shl 24) or (this and 0xFFFFFF)

private fun mix(a: Int, b: Int, t: Float): Int {
    if (t <= 0f) return a
    if (t >= 1f) return b
    var out = 0
    for (shift in 0..24 step 8) {
        val from = (a ushr shift) and 0xFF
        val to = (b ushr shift) and 0xFF
        out = out or ((from + (to - from) * t).roundToInt() shl shift)
    }
    return out
}
