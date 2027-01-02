package org.polyfrost.evergreenhud.client.hud.keystrokes

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import java.util.concurrent.atomic.AtomicInteger

const val CPS_NONE = 0
const val CPS_SMALL = 1
const val CPS_LARGE = 2
const val CPS_ONLY = 3

const val DEFAULT_KEY_SIZE = 16f
const val DEFAULT_ROW_WIDTH = 64f

private val nextUid = AtomicInteger()

/** What a key watches. [CUSTOM] uses the key's own bind, [EMPTY] only takes up room and every other preset follows its game control. */
enum class KeyPreset {
    FORWARD,
    LEFT,
    BACK,
    RIGHT,
    JUMP,
    ATTACK,
    USE,
    SPRINT,
    SNEAK,
    CUSTOM,
    EMPTY;

    val isInteractive: Boolean get() = this != EMPTY

    fun mapping(): KeyMapping? {
        val o = mc.options ?: return null
        return when (this) {
            FORWARD -> o.keyUp
            LEFT -> o.keyLeft
            BACK -> o.keyDown
            RIGHT -> o.keyRight
            JUMP -> o.keyJump
            ATTACK -> o.keyAttack
            USE -> o.keyUse
            SPRINT -> o.keySprint
            SNEAK -> o.keyShift
            CUSTOM, EMPTY -> null
        }
    }
}

enum class RowAlign { LEFT, CENTER, RIGHT }

internal fun OneConfigKeybind.copied(): OneConfigKeybind = copyWith(keyCodes?.copyOf(), mouseBtns?.copyOf(), mods)

internal fun defaultBind(): OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_G).build()

/** One key of the grid, sized in unscaled HUD units before padding. A [fill] key takes the free space in its row and a [bar] key draws a line instead of its label. */
class GridKey(var preset: KeyPreset = KeyPreset.CUSTOM) {
    var bind: OneConfigKeybind = defaultBind()

    /** Text on the key; blank means the key names itself. */
    var label = ""

    var width = DEFAULT_KEY_SIZE

    var height = DEFAULT_KEY_SIZE

    var fill = false

    var bar = false

    var cps = CPS_NONE

    /** Identifies the key across layout rebuilds so its fade and click state survives. */
    val uid: Int = nextUid.getAndIncrement()

    companion object {
        fun of(
            preset: KeyPreset,
            fill: Boolean = false,
            bar: Boolean = false,
            width: Float = DEFAULT_KEY_SIZE,
            height: Float = DEFAULT_KEY_SIZE,
            cps: Int = CPS_NONE,
        ): GridKey = GridKey(preset).also {
            it.fill = fill
            it.bar = bar
            it.width = width
            it.height = height
            it.cps = cps
        }
    }
}

/** A static row is [width] units wide however many keys it holds; other rows are as wide as their keys. */
class GridRow(keys: List<GridKey> = emptyList(), var align: RowAlign = RowAlign.CENTER) {
    var static = false

    var width = DEFAULT_ROW_WIDTH

    val keys: MutableList<GridKey> = ArrayList(keys)
}

class KeyGridModel {
    var rows: List<GridRow> = emptyList()
        private set

    /** Bumped on every [replace], so readers can tell when to drop state for keys that are gone. */
    var revision = 0
        private set

    fun replace(next: List<GridRow>) {
        rows = next
        revision++
    }

    fun allKeys(): List<GridKey> = rows.flatMap { it.keys }
}
