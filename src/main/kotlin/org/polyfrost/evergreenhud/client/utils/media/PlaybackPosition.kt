package org.polyfrost.evergreenhud.client.utils.media

import org.polyfrost.mediasession.MediaInfo
import kotlin.math.exp

private const val SNAP_AHEAD_MS = 1_500.0
private const val SNAP_BEHIND_MS = 1_000.0
private const val MIN_SNAP_SCALE = 0.1
private const val AHEAD_SMOOTHING_MS = 250.0
private const val BEHIND_SMOOTHING_MS = 150.0
private const val STALE_MS = 1_000L
private const val SEEK_HOLD_MS = 1_500L

class PlaybackPosition {
    private var shown = 0.0
    private var shownAt = 0L
    private var soughtAt = 0L
    private var session = ""
    private var title = ""
    private var artist = ""

    fun seek(positionMs: Long, nowMs: Long) {
        shown = positionMs.toDouble()
        shownAt = nowMs
        soughtAt = nowMs
    }

    fun at(info: MediaInfo, nowMs: Long): Double {
        val target = info.positionAt(nowMs).toDouble()
        val sameTrack = info.session == session && info.title == title && info.artist == artist
        val snap = !sameTrack || nowMs - shownAt > STALE_MS
        val elapsed = (nowMs - shownAt).coerceIn(0L, STALE_MS).toDouble()
        val advancing = info.playing && info.rate > 0.0
        val predicted = if (advancing) shown + elapsed * info.rate else shown
        val error = target - predicted
        val near = error > -SNAP_BEHIND_MS * info.rate.coerceIn(MIN_SNAP_SCALE, 1.0) && error < SNAP_AHEAD_MS
        if (snap || nowMs - soughtAt > SEEK_HOLD_MS || near && info.sampledAtMs > soughtAt) soughtAt = 0L
        shown = when {
            snap -> target

            soughtAt != 0L -> predicted

            !advancing || !near -> target

            else -> {
                val smoothing = if (error < 0.0) BEHIND_SMOOTHING_MS else AHEAD_SMOOTHING_MS
                maxOf(predicted + error * (1.0 - exp(-elapsed / smoothing)), shown)
            }
        }
        if (info.lengthMs > 0L) shown = shown.coerceAtMost(info.lengthMs.toDouble())
        shownAt = nowMs
        session = info.session
        title = info.title
        artist = info.artist
        return shown
    }
}
