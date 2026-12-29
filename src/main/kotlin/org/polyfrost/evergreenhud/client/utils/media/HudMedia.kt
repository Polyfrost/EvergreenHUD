package org.polyfrost.evergreenhud.client.utils.media

import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.mediasession.MediaCommand
import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.MediaWatcher
import org.polyfrost.mediasession.averageColor
import org.polyfrost.mediasession.lyrics.LyricsLookup
import org.polyfrost.mediasession.mediaInfo
import org.polyfrost.mediasession.vividColor
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.utils.v1.dsl.runAsync
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64
import kotlin.math.ceil

private const val BLUR_MAX_SIDE = 128

class BlurSource(val art: PolyBitmap, val width: Int, val height: Int, val pixels: FloatArray)

fun blurFactor(art: PolyBitmap): Int = ceil(maxOf(art.width, art.height) / BLUR_MAX_SIDE.toFloat()).toInt().coerceAtLeast(1)

fun blurSource(art: PolyBitmap): BlurSource {
    val factor = blurFactor(art)
    val width = (art.width / factor).coerceAtLeast(1)
    val height = (art.height / factor).coerceAtLeast(1)
    val pixels = FloatArray(width * height * 4)
    val factorX = minOf(factor, art.width)
    val factorY = minOf(factor, art.height)
    val area = factorX * factorY
    for (y in 0 until height) for (x in 0 until width) {
        val dst = (y * width + x) * 4
        for (sy in 0 until factorY) for (sx in 0 until factorX) {
            val src = ((y * factorY + sy) * art.width + x * factorX + sx) * 4
            val alpha = (art.pixels[src + 3].toInt() and 0xFF) / 255f
            for (c in 0..2) pixels[dst + c] += (art.pixels[src + c].toInt() and 0xFF) * alpha / area
            pixels[dst + 3] += alpha * 255f / area
        }
    }
    return BlurSource(art, width, height, pixels)
}

object HudMedia {
    private const val INFO_CHANNEL = "evergreenhud:media"
    private const val ART_CHANNEL = "evergreenhud:media_art"
    private const val DRAWN_GRACE_NS = 500_000_000L

    private val watcher = MediaWatcher()

    private val position = PlaybackPosition()

    val lyrics = LyricsLookup()

    var filter: MediaFilter by watcher::filter

    private var drawnHandler: EventHandler<*>? = null
    private var users = 0

    @Volatile
    private var lastDrawn = System.nanoTime() - DRAWN_GRACE_NS

    @Volatile
    private var loading: ByteArray? = null

    @Volatile
    private var loaded: LoadedArt? = null

    val current: MediaInfo? get() = if (KeyframeSync.replaying) Replayed.info() else watcher.current

    val art: PolyBitmap? get() = artwork()?.image

    val artAccent: Int? get() = artwork()?.accent

    val artAverage: Int? get() = artwork()?.average

    private fun artwork(): Artwork? = if (KeyframeSync.replaying) Replayed.art() else liveArt()

    private class Artwork(val image: PolyBitmap, val accent: Int, val average: Int?, val blurSource: BlurSource, val base64: String)

    private class LoadedArt(val bytes: ByteArray, val artwork: Artwork?)

    val artBlurSource: BlurSource? get() = artwork()?.blurSource

    @Synchronized
    fun acquire() {
        if (users++ > 0) return
        KeyframeSync.register(INFO_CHANNEL) { watcher.current?.let(::encodeInfo) }
        KeyframeSync.register(ART_CHANNEL) { liveArt()?.base64 }
        drawnHandler = eventHandler { _: TickEvent.End ->
            watcher.fastUpdates = System.nanoTime() - lastDrawn < DRAWN_GRACE_NS
            if (watcher.art == null) loaded = null
        }
        watcher.acquire()
    }

    @Synchronized
    fun release() {
        if (users == 0 || --users > 0) return
        drawnHandler?.unregister()
        drawnHandler = null
        watcher.fastUpdates = false
        watcher.release()
        loading = null
        loaded = null
    }

    fun markDrawn() {
        lastDrawn = System.nanoTime()
    }

    fun positionAt(info: MediaInfo, nowMs: Long): Double = position.at(info, nowMs)

    fun send(command: MediaCommand) {
        if (!KeyframeSync.replaying) watcher.send(command)
    }

    fun seek(positionMs: Long) {
        if (KeyframeSync.replaying) return
        position.seek(positionMs, KeyframeSync.wallMillis())
        watcher.seek(positionMs)
    }

    private fun liveArt(): Artwork? {
        val bytes = watcher.art ?: return null
        loaded?.let { if (it.bytes === bytes) return it.artwork }
        if (loading !== bytes) load(bytes)
        return null
    }

    @Synchronized
    private fun load(bytes: ByteArray) {
        if (users == 0 || loading === bytes) return
        loading = bytes
        runAsync {
            val artwork = runCatching { artwork(bytes) }.getOrNull()
            finish(bytes, artwork)
        }
    }

    @Synchronized
    private fun finish(bytes: ByteArray, artwork: Artwork?) {
        if (loading !== bytes) return
        loaded = LoadedArt(bytes, artwork)
        loading = null
    }

    private fun artwork(bytes: ByteArray): Artwork? {
        val image = PolyBitmap.decode(bytes) ?: return null
        val accent = vividColor(image.pixels, image.width, image.height)
        return Artwork(image, accent, averageColor(image.pixels), blurSource(image), Base64.getEncoder().encodeToString(bytes))
    }

    private object Replayed {
        private var infoValue: String? = null
        private var info: MediaInfo? = null
        private var artValue: String? = null
        private var art: Artwork? = null

        fun info(): MediaInfo? {
            val value = KeyframeSync.replayed(INFO_CHANNEL)
            if (value != infoValue) {
                infoValue = value
                info = value?.let { runCatching { decodeInfo(it) }.getOrNull() }
            }
            return info
        }

        fun art(): Artwork? {
            val value = KeyframeSync.replayed(ART_CHANNEL)
            if (value != artValue) {
                artValue = value
                art = value?.let { runCatching { artwork(Base64.getDecoder().decode(it)) }.getOrNull() }
            }
            return art
        }
    }

    private fun encodeInfo(info: MediaInfo): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeUTF(info.player)
            it.writeUTF(info.title)
            it.writeUTF(info.artist)
            it.writeBoolean(info.playing)
            it.writeLong(info.positionMs)
            it.writeLong(info.lengthMs)
            it.writeBoolean(info.canPrevious)
            it.writeBoolean(info.canNext)
            it.writeBoolean(info.canToggle)
            it.writeLong(info.sampledAtMs)
            it.writeDouble(info.rate)
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    private fun decodeInfo(value: String): MediaInfo = DataInputStream(ByteArrayInputStream(Base64.getDecoder().decode(value))).use {
        mediaInfo(it.readUTF()) {
            title = it.readUTF()
            artist = it.readUTF()
            playing = it.readBoolean()
            positionMs = it.readLong()
            lengthMs = it.readLong()
            canPrevious = it.readBoolean()
            canNext = it.readBoolean()
            canToggle = it.readBoolean()
            sampledAtMs = it.readLong()
            rate = it.readDouble()
        }
    }
}
