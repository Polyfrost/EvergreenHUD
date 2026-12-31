@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.minecraft.hud.HudInput
import org.polyfrost.compose.render.FontManager
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.mcStyleCodes
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.evergreenhud.client.utils.media.HudMedia
import org.polyfrost.mediasession.MediaCommand
import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.cleanTitle
import org.polyfrost.mediasession.mediaInfo
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.HudMouseButton
import org.polyfrost.oneconfig.api.hud.v1.clickRegion
import org.polyfrost.oneconfig.api.hud.v1.hoverRegion
import org.polyfrost.oneconfig.api.hud.v1.isClickRegionHovered
import org.polyfrost.oneconfig.api.hud.v1.removeClickRegion
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import kotlin.math.abs
import kotlin.math.ceil

private const val SCROLL_STEP_MS = 16L
private const val IDLE_STEP_MS = 100L
private const val NANOS_PER_MS = 1_000_000L
private const val SCROLL_STEP_NS = SCROLL_STEP_MS * NANOS_PER_MS
private const val IDLE_STEP_NS = IDLE_STEP_MS * NANOS_PER_MS
private const val ACCENT_ALBUM_ART = 1
private const val ACCENT_ALBUM_AVERAGE = 2
private const val SCROLL_BOUNCE = 1
private const val TEXT_CUSTOM = 1
private const val TEXT_ALBUM_ART = 2
private const val TEXT_ALBUM_AVERAGE = 3
private const val POP_MS = 220f
private const val DRAWN_GRACE_NS = 200_000_000L

private const val SEEK_STEPS = 2000L

private const val MAX_POSITION_STEP_MS = 250L
private const val VANILLA_EFFECTS_MARGIN = 1f

//? if > 1.8.9 {
private const val VANILLA_EFFECTS_BOTTOM = 51f
private const val VANILLA_EFFECTS_GAP = 2f
private const val DEFAULT_Y = VANILLA_EFFECTS_BOTTOM + VANILLA_EFFECTS_GAP
//?} else
//private const val DEFAULT_Y = VANILLA_EFFECTS_MARGIN

private fun mediaBind(command: MediaCommand, allowed: (MediaInfo) -> Boolean): OneConfigKeybind =
    KeybindHelper.builder()
        .action { pressed: Boolean ->
            val current = HudMedia.current
            if (pressed && current != null && allowed(current)) HudMedia.send(command)
            true
        }
        .register()

internal fun stepPosition(positionMs: Long, lengthMs: Long): Long {
    if (lengthMs > 0L && positionMs >= lengthMs) return lengthMs
    val step = if (lengthMs > 0L) (lengthMs / SEEK_STEPS).coerceIn(1L, MAX_POSITION_STEP_MS) else 1000L
    return positionMs - positionMs % 1000L % step
}

private val EXAMPLE = mediaInfo("example") {
    title = "Midnight City"
    artist = "M83"
    playing = true
    positionMs = 83_000L
    lengthMs = 243_000L
    canPrevious = true
    canNext = true
    canToggle = true
}

class MediaHud : Hud(
    id = "media.json",
    title = "Media Player",
    category = Category.INFO,
) {
    @Text(
        title = "evergreenhud.media.sources",
        description = "evergreenhud.media.sources.description",
    )
    var sources = ""

    @Switch(title = "evergreenhud.media.prefer_music_apps", description = "evergreenhud.media.prefer_music_apps.description")
    var preferMusicApps = true

    @Switch(title = "evergreenhud.media.clean_titles", description = "evergreenhud.media.clean_titles.description")
    var cleanTitles = true

    @Switch(title = "evergreenhud.media.show_album_art")
    var showAlbumArt = true

    @Switch(title = "evergreenhud.media.concentric_art", description = "evergreenhud.media.concentric_art.description")
    var concentricArt = true

    @Slider(title = "evergreenhud.media.art_corner_radius", min = 0f, max = MediaCardLayout.ART_SIZE / 2f, step = 1f)
    var artCornerRadius = MediaCardLayout.ART_RADIUS

    @Dropdown(
        title = "evergreenhud.media.title_scroll",
        description = "evergreenhud.media.title_scroll.description",
        options = ["evergreenhud.media.title_scroll.option.loop", "evergreenhud.media.title_scroll.option.back_and_forth"],
    )
    var titleScroll = 0

    @Dropdown(
        title = "evergreenhud.media.button_style",
        description = "evergreenhud.media.button_style.description",
        options = ["evergreenhud.media.button_style.option.classic", "evergreenhud.media.button_style.option.material"],
    )
    var buttonStyle = BUTTONS_CLASSIC

    @Switch(title = "evergreenhud.media.cutout_glyph", description = "evergreenhud.media.cutout_glyph.description")
    var cutoutGlyph = false

    @Dropdown(title = "evergreenhud.media.seek_position", options = ["evergreenhud.media.seek_position.option.below", "evergreenhud.media.seek_position.option.above", "evergreenhud.media.seek_position.option.hidden"], subcategory = "evergreenhud.category.seek_bar")
    var seekPosition = SEEK_BELOW

    @Slider(title = "evergreenhud.media.seek_width", description = "evergreenhud.media.seek_width.description", min = 10f, max = 100f, step = 5f, subcategory = "evergreenhud.category.seek_bar")
    var seekWidth = 100f

    @Dropdown(title = "evergreenhud.media.seek_style", options = ["evergreenhud.media.seek_style.option.rounded", "evergreenhud.media.seek_style.option.square", "evergreenhud.media.seek_style.option.wave"], subcategory = "evergreenhud.category.seek_bar")
    var seekStyle = SEEK_ROUNDED

    @Switch(title = "evergreenhud.media.show_times", subcategory = "evergreenhud.category.seek_bar")
    var showTimes = true

    @Dropdown(
        title = "evergreenhud.media.accent_source",
        description = "evergreenhud.media.accent_source.description",
        options = ["evergreenhud.media.accent_source.option.accent_color", "evergreenhud.media.accent_source.option.album_art", "evergreenhud.media.accent_source.option.album_art_average"],
        subcategory = "evergreenhud.category.colors",
    )
    var accentSource = ACCENT_ALBUM_ART

    @Color(title = "evergreenhud.media.accent_color", description = "evergreenhud.media.accent_color.description", subcategory = "evergreenhud.category.colors")
    var accentColor = PolyColor(0xFF7CE0A8.toInt())

    @Dropdown(
        title = "evergreenhud.media.text_source",
        description = "evergreenhud.media.text_source.description",
        options = ["evergreenhud.media.text_source.option.text_color", "evergreenhud.media.text_source.option.custom", "evergreenhud.media.text_source.option.album_art", "evergreenhud.media.text_source.option.album_art_average"],
        subcategory = "evergreenhud.category.colors",
    )
    var textSource = 0

    @Color(title = "evergreenhud.media.title_color", subcategory = "evergreenhud.category.colors")
    var titleColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "evergreenhud.media.artist_color", subcategory = "evergreenhud.category.colors")
    var artistColor = PolyColor(0x99FFFFFF.toInt())

    @Color(title = "evergreenhud.media.time_color", subcategory = "evergreenhud.category.colors")
    var timeColor = PolyColor(0x99FFFFFF.toInt())

    @Slider(title = "evergreenhud.media.album_text_saturation", description = "evergreenhud.media.album_text_saturation.description", min = 0f, max = 200f, step = 5f, subcategory = "evergreenhud.category.colors")
    var albumTextSaturation = 100f

    @Slider(title = "evergreenhud.media.album_text_lightness", description = "evergreenhud.media.album_text_lightness.description", min = -100f, max = 100f, step = 5f, subcategory = "evergreenhud.category.colors")
    var albumTextLightness = 0f

    @Switch(title = "evergreenhud.media.custom_controls", subcategory = "evergreenhud.category.colors")
    var customControls = false

    @Color(title = "evergreenhud.media.control_color", subcategory = "evergreenhud.category.colors")
    var controlColor = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "evergreenhud.media.glyph_color", subcategory = "evergreenhud.category.colors")
    var glyphColor = PLAY_GLYPH.copy()

    @Switch(title = "evergreenhud.media.art_background", description = "evergreenhud.media.art_background.description", subcategory = "evergreenhud.category.background")
    var artBackground = false

    @Slider(title = "evergreenhud.media.art_background_blur", min = 0f, max = 20f, step = 1f, subcategory = "evergreenhud.category.background")
    var artBackgroundBlur = 8f

    @Slider(title = "evergreenhud.media.art_background_opacity", min = 0f, max = 100f, step = 5f, subcategory = "evergreenhud.category.background")
    var artBackgroundOpacity = 100f

    @Switch(title = "evergreenhud.media.only_in_guis", description = "evergreenhud.media.only_in_guis.description", subcategory = "evergreenhud.category.visibility")
    var onlyInGuis = false

    @Switch(title = "evergreenhud.media.pop_in", description = "evergreenhud.media.pop_in.description", subcategory = "evergreenhud.category.visibility")
    var popIn = true

    @Keybind(title = "evergreenhud.media.play_pause_key")
    var playPauseKey = mediaBind(MediaCommand.Toggle) { it.canToggle }

    @Keybind(title = "evergreenhud.media.next_key")
    var nextKey = mediaBind(MediaCommand.Next) { it.canNext }

    @Keybind(title = "evergreenhud.media.previous_key")
    var previousKey = mediaBind(MediaCommand.Previous) { it.canPrevious }

    private val _staticW = mutableFloatStateOf(0f)
    override var staticW: Float get() = _staticW.floatValue; set(v) { _staticW.floatValue = v }

    private val _staticH = mutableFloatStateOf(0f)
    override var staticH: Float get() = _staticH.floatValue; set(v) { _staticH.floatValue = v }

    private var card = mutableStateOf<MediaCardState?>(null)

    private var style = mutableStateOf<MediaCardStyle?>(null)

    private var pop = mutableFloatStateOf(1f)

    private val revision = mutableIntStateOf(0)

    @Transient
    private var popStart = 0L

    @Transient
    private var lastDrawCheck = 0L

    private var regionsShown = mutableStateOf(false)

    private var scrollOffset = mutableFloatStateOf(0f)

    @Transient
    private var updateStepNs = SCROLL_STEP_NS

    @Transient
    private var livePosition = false

    @Transient
    private var textTitle: String? = null

    @Transient
    private var textArtist: String? = null

    @Transient
    private var textClean = false

    @Transient
    private var textCase = 0

    @Transient
    private var shownTitleText = ""

    @Transient
    private var shownArtistText = ""

    @Transient
    private var measuredTitle: String? = null

    @Transient
    private var measuredArtist: String? = null

    @Transient
    private var measuredFont: String? = null

    @Transient
    private var measuredRevision = -1

    @Transient
    private var measuredTitleWidth = 0f

    @Transient
    private var measuredTextWidth = 0f

    @Transient
    private var styleDirty = true

    @Transient
    private var styleArtRadius = Float.NaN

    @Transient
    private var styleAlbum: Int? = null

    @Transient
    private var styleAccent: Int? = null

    @Transient
    private var styleTextColor = 0

    @Transient
    private var styleTextChroma = false

    @Transient
    private var styleTextChromaSpeed = Float.NaN

    @Transient
    private var regionsDeclared = false

    @Transient
    private var regionScale = Float.NaN

    @Transient
    private var regionPadLeft = Float.NaN

    @Transient
    private var regionPadTop = Float.NaN

    @Transient
    private var regionTextWidth = Float.NaN

    @Transient
    private var regionShowArt = false

    @Transient
    private var regionSeek = -1

    @Transient
    private var regionEnabled = -1

    @Transient
    private var scrollStart = 0L

    @Transient
    private var scrollTitle: String? = null

    @Transient
    private var offscreen = false

    @Transient
    private var shownPosition = 0.0

    @Transient
    private var acquired = false

    override fun defaultPosition(): Pair<Float, Float> =
        HudManager.guiScreenWidth - scaledWidth - VANILLA_EFFECTS_MARGIN to DEFAULT_Y

    override fun showByDefault(): Boolean = true

    override fun canMergeBackground(): Boolean = true

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    override fun setup() {
        super.setup()
        tree?.getProp("staticW")?.addMetadata("default", naturalWidth())
        tree?.getProp("staticH")?.addMetadata("default", naturalHeight())
        showWhen("artCornerRadius") { !concentricArt }
        for (option in listOf("titleColor", "artistColor", "timeColor")) showWhen(option, hide = true) { textSource == TEXT_CUSTOM }
        for (option in listOf("albumTextSaturation", "albumTextLightness")) showWhen(option, hide = true) { textSource == TEXT_ALBUM_ART || textSource == TEXT_ALBUM_AVERAGE }
        for (option in listOf("controlColor", "glyphColor")) showWhen(option) { customControls && (option != "glyphColor" || !cutoutGlyph) }
        for (option in listOf("artBackgroundBlur", "artBackgroundOpacity")) showWhen(option) { artBackground }
        showWhen("popIn") { onlyInGuis }
        if (!isReal) return
        val options = listOf(
            "cleanTitles", "showAlbumArt", "concentricArt", "artCornerRadius", "titleScroll", "buttonStyle", "cutoutGlyph",
            "seekPosition", "seekWidth", "seekStyle", "showTimes",
            "accentSource", "accentColor", "textSource", "titleColor", "artistColor", "timeColor",
            "albumTextSaturation", "albumTextLightness", "customControls", "controlColor", "glyphColor",
            "artBackground", "artBackgroundBlur", "artBackgroundOpacity", "onlyInGuis", "popIn",
        )
        for (option in options) {
            addCallback(option) {
                styleDirty = true
                revision.intValue++
                updateAndRecalculate()
            }
        }
        applySources()
        addCallback("sources") { applySources() }
        addCallback("preferMusicApps") { applySources() }
        if (acquired) return
        acquired = true
        HudMedia.acquire()
    }

    private fun applySources() {
        val names = sources.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        HudMedia.filter = MediaFilter(sources = names, preferMusicApps = preferMusicApps)
    }

    private fun showWhen(option: String, hide: Boolean = false, condition: () -> Boolean) {
        val off = if (hide) Property.Display.HIDDEN else Property.Display.DISABLED
        addDependency(option, null) { if (condition()) Property.Display.SHOWN else off }
    }

    override fun remove() {
        clearButtons()
        if (acquired) HudMedia.release()
        acquired = false
        shownWidth = 0f
    }

    override fun update(): Boolean {
        val now = KeyframeSync.wallMillis()
        val wasOffscreen = offscreen
        offscreen = onlyInGuis && !screenOpen()
        if (offscreen || now < popStart) popStart = now else if (wasOffscreen) popStart = maxOf(popStart, now - SCROLL_STEP_MS)
        pop.floatValue = if (onlyInGuis && popIn && !HudManager.isEditing) ((now - popStart) / POP_MS).coerceIn(0f, 1f) else 1f
        val next = read()
        if (isReal) shownWidth = if (hidden || next == null) 0f else scaledWidth
        trackTitle(next?.title, now)
        if (offscreen) {
            updateStepNs = IDLE_STEP_NS
            return false
        }
        var scrolling = false
        scrollOffset.floatValue = if (next == null) 0f else {
            measure(next)
            val textWidth = if (isStatic) cardTextWidth(next) else MediaCardLayout.MAX_TEXT_WIDTH
            scrolling = measuredTitleWidth > textWidth
            titleScrollOffset(measuredTitleWidth, textWidth, now - scrollStart, titleScroll == SCROLL_BOUNCE)
        }
        val nextStyle = next?.let(::cachedStyle)
        val changed = next != card.value || nextStyle != style.value
        card.value = next
        style.value = nextStyle
        syncButtons(next)
        updateStepNs = nextStepNs(next, changed || scrolling || pop.floatValue < 1f)
        return changed
    }

    private fun nextStepNs(state: MediaCardState?, animating: Boolean): Long {
        if (animating || HudManager.isEditing) return SCROLL_STEP_NS
        if (state == null || !livePosition || !state.playing || seekPosition == SEEK_HIDDEN) return IDLE_STEP_NS
        if (seekStyle == SEEK_WAVE) return SCROLL_STEP_NS
        return msUntilNextStep(shownPosition, state.lengthMs).coerceIn(SCROLL_STEP_MS, IDLE_STEP_MS) * NANOS_PER_MS
    }

    private fun msUntilNextStep(position: Double, lengthMs: Long): Long {
        val ms = position.toLong()
        if (lengthMs > 0L && ms >= lengthMs) return Long.MAX_VALUE
        val step = if (lengthMs > 0L) (lengthMs / SEEK_STEPS).coerceIn(1L, MAX_POSITION_STEP_MS) else 1000L
        val second = ms % 1000L
        var next = minOf(ms - second % step + step, ms - second + 1000L)
        if (lengthMs > 0L) next = minOf(next, lengthMs)
        return ceil(next - position).toLong()
    }

    private fun measure(state: MediaCardState) {
        val font = cardFont()
        val revision = FontManager.revision
        if (state.title == measuredTitle && state.artist == measuredArtist && font == measuredFont && revision == measuredRevision) return
        measuredTitle = state.title
        measuredArtist = state.artist
        measuredFont = font
        measuredRevision = revision
        measuredTitleWidth = titleWidth(state.title, font)
        measuredTextWidth = textWidth(measuredTitleWidth, state.artist, font)
    }

    private fun trackTitle(title: String?, now: Long) {
        if (title == scrollTitle) return
        scrollTitle = title
        scrollStart = now
    }

    override fun updateFrequency(): Long = if (onlyInGuis && offscreen == screenOpen()) -1L else updateStepNs

    override fun shouldShow(): Boolean {
        lastDrawCheck = System.nanoTime()
        val shown = card.value != null && (!onlyInGuis || screenOpen())
        if (shown && isReal && !effectivelyHidden) HudMedia.markDrawn()
        return shown
    }

    private fun drawn(): Boolean = isVisible.value && System.nanoTime() - lastDrawCheck < DRAWN_GRACE_NS

    private fun read(): MediaCardState? {
        val live = if (isReal) HudMedia.current else EXAMPLE
        val info = live ?: EXAMPLE.takeIf { HudManager.isEditing } ?: return null
        livePosition = info !== EXAMPLE
        val positionKnown = !info.positionEstimated || info.lengthMs > 0L
        val position = when {
            seekPosition == SEEK_HIDDEN -> 0L
            info === EXAMPLE -> info.positionMs
            positionKnown -> steppedPosition(smoothPosition(info), info)
            else -> 0L
        }
        val canSeek = info.canSeek && info.lengthMs > 0L
        shownText(info.title, info.artist)
        val title = shownTitleText
        val artist = shownArtistText
        val art = if (isReal && live != null) HudMedia.art else null
        val artAccent = when (accentSource) {
            ACCENT_ALBUM_ART -> albumColor(average = false)
            ACCENT_ALBUM_AVERAGE -> albumColor(average = true)
            else -> null
        }
        val previous = card.value
        val unchanged = previous != null && previous.title == title && previous.artist == artist && previous.playing == info.playing &&
            previous.positionMs == position && previous.lengthMs == info.lengthMs && previous.canPrevious == info.canPrevious &&
            previous.canNext == info.canNext && previous.canToggle == info.canToggle && previous.art === art && previous.artAccent == artAccent &&
            previous.canSeek == canSeek && previous.positionKnown == positionKnown
        if (unchanged) return previous
        return MediaCardState(
            title = title,
            artist = artist,
            playing = info.playing,
            positionMs = position,
            lengthMs = info.lengthMs,
            canPrevious = info.canPrevious,
            canNext = info.canNext,
            canToggle = info.canToggle,
            art = art,
            artAccent = artAccent,
            canSeek = canSeek,
            positionKnown = positionKnown,
        )
    }

    private fun shownText(title: String, artist: String) {
        val case = caseType
        if (title == textTitle && artist == textArtist && cleanTitles == textClean && case == textCase) return
        textTitle = title
        textArtist = artist
        textClean = cleanTitles
        textCase = case
        shownTitleText = applyCase(if (cleanTitles) cleanTitle(title) else title)
        shownArtistText = applyCase(artist)
    }

    private fun albumColor(average: Boolean): Int? {
        if (!isReal || HudMedia.current == null) return null
        return if (average) HudMedia.artAverage else HudMedia.artAccent
    }

    private fun cachedStyle(state: MediaCardState): MediaCardStyle {
        val radius = artRadius(cardScale)
        val album = textAlbumColor()
        val current = style.value
        val color = textColor
        val chroma = textChroma
        val chromaSpeed = textChromaSpeed
        val unchanged = isReal && !styleDirty && current != null && radius == styleArtRadius && album == styleAlbum && state.artAccent == styleAccent &&
            color == styleTextColor && chroma == styleTextChroma && chromaSpeed == styleTextChromaSpeed
        if (unchanged) return current
        styleDirty = false
        styleArtRadius = radius
        styleAlbum = album
        styleAccent = state.artAccent
        styleTextColor = color
        styleTextChroma = chroma
        styleTextChromaSpeed = chromaSpeed
        return cardStyle(state, radius, album)
    }

    private fun cardStyle(state: MediaCardState, radius: Float, album: Int?): MediaCardStyle = MediaCardStyle(
        showArt = showAlbumArt,
        showTimes = showTimes,
        seekPosition = seekPosition,
        seekWidth = seekWidth / 100f,
        seekStyle = seekStyle,
        buttonStyle = buttonStyle,
        cutoutGlyph = cutoutGlyph,
        bounce = titleScroll == SCROLL_BOUNCE,
        artRadius = radius,
        colors = cardColors(state, album),
    )

    private fun textAlbumColor(): Int? = when (textSource) {
        TEXT_ALBUM_ART -> albumColor(average = false)
        TEXT_ALBUM_AVERAGE -> albumColor(average = true)
        else -> null
    }

    private fun cardColors(state: MediaCardState, album: Int?): MediaCardColors {
        val base = album?.let { PolyColor(adjustColor(it, albumTextSaturation / 100f, albumTextLightness / 100f)) }
            ?: textPolyColor
        val custom = textSource == TEXT_CUSTOM
        val title = if (custom) titleColor else base
        return MediaCardColors(
            title = title,
            artist = if (custom) artistColor else base.multiplyAlpha(DIM_ALPHA),
            time = if (custom) timeColor else base.multiplyAlpha(DIM_ALPHA),
            controls = if (customControls) controlColor else title,
            glyph = if (customControls) glyphColor else PLAY_GLYPH,
            accent = state.artAccent?.let { PolyColor(it) } ?: accentColor,
        )
    }

    private fun steppedPosition(positionMs: Long, info: MediaInfo): Long {
        if (seekStyle == SEEK_WAVE || !info.playing) return positionMs
        return stepPosition(positionMs, info.lengthMs)
    }

    private fun smoothPosition(info: MediaInfo): Long {
        shownPosition = HudMedia.positionAt(info, KeyframeSync.wallMillis())
        return shownPosition.toLong()
    }

    private val isStatic: Boolean get() = staticWidth && staticW > 0f && staticH > 0f

    private val cardScale: Float
        get() = if (isStatic) {
            ((staticH - padTop - padBottom) / (MediaCardLayout.height(seekPosition) + 2f * MediaCardLayout.INSET)).coerceAtLeast(0.01f)
        } else {
            1f
        }

    private fun naturalWidth(): Float {
        val state = card.value ?: read() ?: return 0f
        val text = textWidth(state, cardFont())
        return padLeft + padRight + MediaCardLayout.width(showAlbumArt, text) + 2f * MediaCardLayout.INSET
    }

    private fun naturalHeight(): Float = padTop + padBottom + MediaCardLayout.height(seekPosition) + 2f * MediaCardLayout.INSET

    private fun cardTextWidth(state: MediaCardState): Float {
        if (!isStatic) {
            measure(state)
            return measuredTextWidth
        }
        val inner = (staticW - padLeft - padRight) / cardScale - 2f * MediaCardLayout.INSET
        return (inner - MediaCardLayout.textX(showAlbumArt)).coerceAtLeast(MediaCardLayout.MIN_TEXT_WIDTH)
    }

    private fun artRadius(scale: Float): Float {
        if (!concentricArt) return artCornerRadius
        if (!hasBackground()) return MediaCardLayout.ART_RADIUS
        val gap = minOf(padLeft, padTop) / scale + MediaCardLayout.INSET
        return (bgRadius / scale - gap).coerceAtLeast(0f)
    }

    private fun cardFont(): String? = if (font == Font.Minecraft) mcStyleCodes().ifEmpty { null } else getPoppinsFontName()

    private fun screenOpen(): Boolean = Platform.screen().current<Any?>() != null || HudManager.isTabListVisible

    private fun syncButtons(state: MediaCardState?) {
        if (!isReal || state == null || hidden) {
            clearButtons()
            return
        }
        val scale = cardScale
        val textWidth = cardTextWidth(state)
        val left = padLeft
        val top = padTop
        val showArt = showAlbumArt
        val seek = seekPosition
        var enabled = 0
        for (button in BUTTON_PREVIOUS..BUTTON_NEXT) if (enabled(state, button)) enabled = enabled or (1 shl button)
        if (state.canSeek && seek != SEEK_HIDDEN) enabled = enabled or SEEK_ENABLED
        if (
            regionsDeclared && scale == regionScale && left == regionPadLeft && top == regionPadTop && textWidth == regionTextWidth &&
            showArt == regionShowArt && seek == regionSeek && enabled == regionEnabled
        ) return
        regionScale = scale
        regionPadLeft = left
        regionPadTop = top
        regionTextWidth = textWidth
        regionShowArt = showArt
        regionSeek = seek
        regionEnabled = enabled
        val inset = MediaCardLayout.INSET * scale
        for (button in BUTTON_PREVIOUS..BUTTON_NEXT) {
            val bounds = MediaCardLayout.buttonBounds(button, showArt, textWidth, seek)
            val x = left + inset + bounds.left * scale
            val y = top + inset + bounds.top * scale
            val w = bounds.width * scale
            val h = bounds.height * scale
            if (enabled and (1 shl button) != 0) {
                clickRegion(BUTTON_REGIONS[button], x, y, w, h, anyScreen = true, buttons = CLICK_BUTTONS, expireAfterMillis = Long.MAX_VALUE) { activate(button) }
            } else {
                hoverRegion(BUTTON_REGIONS[button], x, y, w, h, anyScreen = true, expireAfterMillis = Long.MAX_VALUE)
            }
        }
        if (enabled and SEEK_ENABLED != 0) {
            val bounds = MediaCardLayout.seekBounds(showArt, textWidth, seek)
            clickRegion(SEEK_REGION, left + inset + bounds.left * scale, top + inset + bounds.top * scale, bounds.width * scale, bounds.height * scale, expireAfterMillis = Long.MAX_VALUE) { seekToPointer() }
        } else {
            removeClickRegion(SEEK_REGION)
        }
        if (!regionsDeclared) {
            regionsDeclared = true
            regionsShown.value = true
        }
    }

    private fun clearButtons() {
        if (!regionsDeclared) return
        regionsDeclared = false
        for (region in BUTTON_REGIONS) removeClickRegion(region)
        removeClickRegion(SEEK_REGION)
        regionsShown.value = false
    }

    private fun hoveredButton(): Int {
        if (!regionsShown.value) return -1
        var over = -1
        for (button in BUTTON_PREVIOUS..BUTTON_NEXT) if (isClickRegionHovered(BUTTON_REGIONS[button])) over = button
        return over
    }

    private fun enabled(state: MediaCardState, button: Int): Boolean = when (button) {
        BUTTON_PREVIOUS -> state.canPrevious
        BUTTON_TOGGLE -> state.canToggle
        BUTTON_NEXT -> state.canNext
        else -> false
    }

    private fun activate(button: Int) {
        val state = card.value ?: return
        if (!drawn()) return
        when (button) {
            BUTTON_PREVIOUS -> if (state.canPrevious) HudMedia.send(MediaCommand.Previous)
            BUTTON_TOGGLE -> if (state.canToggle) HudMedia.send(MediaCommand.Toggle)
            BUTTON_NEXT -> if (state.canNext) HudMedia.send(MediaCommand.Next)
        }
    }

    private fun seekToPointer() {
        val state = card.value ?: return
        val cardStyle = style.value ?: return
        if (!drawn() || !state.canSeek) return
        val pointer = ((HudInput.pointerX - x) / effectiveScale.coerceAtLeast(0.01f) - padLeft) / cardScale - MediaCardLayout.INSET
        val width = MediaCardLayout.width(showAlbumArt, cardTextWidth(state))
        val fraction = seekFraction(state, cardStyle, cardFont(), width, pointer) ?: return
        HudMedia.seek((fraction.toDouble() * state.lengthMs).toLong())
    }

    @Composable
    override fun Content() {
        revision.intValue
        val current = card.value ?: return
        val cardStyle = style.value ?: return
        val scale = cardScale
        val inset = MediaCardLayout.INSET * scale
        val textWidth = cardTextWidth(current)
        val backdrop = backdrop(current, cardStyle, scale, inset, textWidth)
        val box = if (backdrop != null) PolyModifier else hudBackground()
        val sized = if (isStatic) box.size(staticW, staticH) else box
        val modifier = sized.padding(padLeft + inset, padTop + inset, padRight + inset, padBottom + inset)
        NodeBox(modifier = modifier) {
            MediaCard(
                state = current,
                style = cardStyle,
                fontName = cardFont(),
                shadow = showShadow,
                hovered = hoveredButton(),
                // read while drawing so that a scrolling title does not recompose the card
                scrollOffset = { scrollOffset.floatValue },
                scale = scale,
                textWidth = textWidth,
                backdrop = backdrop,
                pop = pop.floatValue,
            )
        }
    }

    private fun backdrop(state: MediaCardState, cardStyle: MediaCardStyle, scale: Float, inset: Float, textWidth: Float): MediaCardBackdrop? {
        if (!artBackground && !(onlyInGuis && popIn)) return null
        val merged = if (bgMerged) mediaMergePiece(padLeft + inset, padTop + inset, scale) ?: return null else null
        if (merged != null && (!artBackground || state.art == null)) return null
        val boxW = if (isStatic) staticW else padLeft + padRight + 2f * inset + MediaCardLayout.width(cardStyle.showArt, textWidth) * scale
        val boxH = if (isStatic) staticH else padTop + padBottom + 2f * inset + MediaCardLayout.height(cardStyle.seekPosition) * scale
        val left = -(padLeft + inset) / scale
        val top = -(padTop + inset) / scale
        val showColor = merged == null && showBackground && hasBackground()
        val bounds = Rect.makeXYWH(left, top, boxW / scale, boxH / scale)
        return MediaCardBackdrop(
            bounds = bounds,
            radius = if (showColor || artBackground) bgRadius / scale else 0f,
            color = if (showColor) bgPolyColor else null,
            art = if (artBackground) state.art else null,
            artBlur = artBackgroundBlur,
            artAlpha = artBackgroundOpacity / 100f,
            artBounds = merged?.artBounds ?: bounds,
            roundedCorners = merged?.roundedCorners ?: ALL_CORNERS,
            border = borderPolyColor.takeIf { showColor && borderEnabled && borderSize > 0f && hasBorder() },
            borderSize = borderSize / scale,
        )
    }

    companion object {
        @Volatile
        internal var shownWidth = 0f

        private val BUTTON_REGIONS = listOf("media_previous", "media_toggle", "media_next")

        private const val SEEK_REGION = "media_seek"

        private const val SEEK_ENABLED = 1 shl 3

        private val CLICK_BUTTONS = setOf(HudMouseButton.Left, HudMouseButton.Right)
    }

    override fun onCloned() {
        card = mutableStateOf(null)
        style = mutableStateOf(null)
        pop = mutableFloatStateOf(1f)
        popStart = 0L
        regionsShown = mutableStateOf(false)
        scrollOffset = mutableFloatStateOf(0f)
        updateStepNs = SCROLL_STEP_NS
        livePosition = false
        textTitle = null
        textArtist = null
        textClean = false
        textCase = 0
        shownTitleText = ""
        shownArtistText = ""
        measuredTitle = null
        measuredArtist = null
        measuredFont = null
        measuredRevision = -1
        measuredTitleWidth = 0f
        measuredTextWidth = 0f
        styleDirty = true
        styleArtRadius = Float.NaN
        styleAlbum = null
        styleAccent = null
        styleTextColor = 0
        styleTextChroma = false
        styleTextChromaSpeed = Float.NaN
        regionsDeclared = false
        regionScale = Float.NaN
        regionPadLeft = Float.NaN
        regionPadTop = Float.NaN
        regionTextWidth = Float.NaN
        regionShowArt = false
        regionSeek = -1
        regionEnabled = -1
        scrollStart = 0L
        scrollTitle = null
        offscreen = false
        shownPosition = 0.0
        acquired = false
    }
}

internal fun adjustColor(argb: Int, saturation: Float, lightness: Float): Int {
    val r = (argb ushr 16 and 0xFF) / 255f
    val g = (argb ushr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f
    val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * ((g - b) / delta).mod(6f)
        max == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    val shifted = if (lightness >= 0f) l + (1f - l) * lightness else l * (1f + lightness)
    val alpha = (argb ushr 24 and 0xFF) / 255f
    return PolyColor.hsl(h, (s * saturation).coerceIn(0f, 1f), shifted.coerceIn(0f, 1f), alpha).argb
}
