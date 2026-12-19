package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync

internal class KeyFade {
    val bg = mutableFloatStateOf(0f)
    val text = mutableFloatStateOf(0f)
}

/** Per-key fade, click-rate and jump-pulse state. */
internal class KeyRuntime {
    val fade = KeyFade()
    val clicks = ArrayList<Long>(20)
    val cps = mutableIntStateOf(0)

    /** The key's binding as last seen, to notice rebinds. */
    var bound: Any? = null

    var jumpWasHeld = false
    var jumpHeldSince = 0L
}

internal class KeyState {
    val downKeys = HashSet<Int>()
    val downMouse = HashSet<Int>()

    val rev = mutableStateOf(0)

    val px = mutableStateOf(0f)

    var dirty = false

    var lastNanos = KeyframeSync.nanoTime()

    var seenRevision = -1

    val runtime = HashMap<Int, KeyRuntime>()

    val presses = PressLatch()

    var interactiveCount = 0

    private var liveCps = IntArray(16)

    fun of(key: GridKey): KeyRuntime = runtime.getOrPut(key.uid) { KeyRuntime() }

    fun liveCps(index: Int, value: Int) {
        if (index >= liveCps.size) liveCps = liveCps.copyOf(index + 16)
        liveCps[index] = value
    }

    /** Drops runtime state for keys no longer in the grid. */
    fun retain(keys: List<GridKey>) {
        if (runtime.isEmpty()) return
        val uids = keys.mapTo(HashSet()) { it.uid }
        runtime.keys.retainAll(uids)
    }

    /** Samples the pressed-key mask followed by each key's live CPS, in grid order. */
    fun playbackSample(): String = buildString {
        append(presses.sample())
        for (i in 0 until interactiveCount) append(',').append(liveCps[i])
    }
}
