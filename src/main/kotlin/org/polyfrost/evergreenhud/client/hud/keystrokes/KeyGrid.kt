package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.utils.v1.dsl.mc

const val CPS_NONE = 0
const val CPS_SMALL = 1
const val CPS_LARGE = 2
const val CPS_ONLY = 3

const val DEFAULT_KEY_SIZE = 16f
const val DEFAULT_BAR_HEIGHT = 11f
const val DEFAULT_ROW_WIDTH = 64f

private var nextUid = 0

/** [CUSTOM] watches the key's own bind, [EMPTY] draws nothing, every other preset follows the game's key mapping */
enum class KeyPreset(val title: String) {
    FORWARD("Forward"),
    LEFT("Left"),
    BACK("Back"),
    RIGHT("Right"),
    JUMP("Jump"),
    ATTACK("Attack"),
    USE("Use"),
    SPRINT("Sprint"),
    SNEAK("Sneak"),
    CUSTOM("Custom"),
    EMPTY("Spacer");

    val isMovement: Boolean get() = this == FORWARD || this == LEFT || this == BACK || this == RIGHT

    /** Whether the key is tracked at all, spacers only take up room */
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

/** Plain annotated vars, as the config collector needs backing fields to build each key's options */
class GridKey(var preset: KeyPreset = KeyPreset.CUSTOM) {
    @Keybind(title = "Key", description = "Key this key watches.")
    var bind: OneConfigKeybind = defaultBind()

    @Text(title = "Label", description = "Text on the key. Empty uses the key's name.")
    var label = ""

    @Slider(title = "Width", description = "Width of the key.", min = 4F, max = 128F, step = 0.5F)
    var width = DEFAULT_KEY_SIZE

    @Slider(title = "Height", description = "Height of the key.", min = 4F, max = 128F, step = 0.5F)
    var height = DEFAULT_KEY_SIZE

    @Switch(title = "Fill Row", description = "Stretch to take the free space in the row.")
    var fill = false

    @Switch(title = "Line Style", description = "Draw a line instead of the key name, like a spacebar.")
    var bar = false

    @RadioButton(title = "Click Counter", description = "Show CPS on the key.", options = ["None", "Small", "Large", "Only"])
    var cps = CPS_NONE

    val uid: Int = nextUid++

    fun copy(): GridKey = GridKey(preset).also {
        it.bind = bind.copied()
        it.label = label
        it.width = width
        it.height = height
        it.fill = fill
        it.bar = bar
        it.cps = cps
    }

    companion object {
        /** A key as the editor adds it, with the size and flags its preset usually wants */
        fun of(
            preset: KeyPreset,
            fill: Boolean = false,
            bar: Boolean = false,
            width: Float = DEFAULT_KEY_SIZE,
            height: Float = DEFAULT_KEY_SIZE,
            cps: Int = CPS_NONE,
        ): GridKey =
            GridKey(preset).also {
                it.fill = fill
                it.bar = bar
                it.width = width
                it.height = height
                it.cps = cps
            }

        fun defaultFor(preset: KeyPreset): GridKey = when (preset) {
            KeyPreset.JUMP -> of(preset, fill = true, bar = true, height = DEFAULT_BAR_HEIGHT)
            KeyPreset.ATTACK, KeyPreset.USE -> of(preset, fill = true)
            else -> of(preset)
        }
    }
}

/** Plain annotated vars like [GridKey]; a static row is [width] units wide however many keys it holds */
class GridRow(keys: List<GridKey> = emptyList(), align: RowAlign = RowAlign.CENTER) {
    @Switch(title = "Static Width", description = "Give the row a fixed width instead of one that follows its keys.")
    var static = false

    @Slider(title = "Row Width", description = "Width of the row. Fill keys stretch to it.", min = 4F, max = 512F, step = 0.5F)
    var width = DEFAULT_ROW_WIDTH

    val keys: MutableList<GridKey> = mutableStateListOf<GridKey>().apply { addAll(keys) }

    var align by mutableStateOf(align)

    val uid: Int = nextUid++

    fun copy(): GridRow = GridRow(keys.map { it.copy() }, align).also {
        it.static = static
        it.width = width
    }
}

enum class RowTemplate(val title: String, val build: () -> List<GridRow>) {
    MOVEMENT("Movement", {
        listOf(
            GridRow(listOf(GridKey.of(KeyPreset.EMPTY, fill = true), GridKey.of(KeyPreset.FORWARD), GridKey.of(KeyPreset.EMPTY, fill = true))),
            GridRow(listOf(GridKey.of(KeyPreset.LEFT, fill = true), GridKey.of(KeyPreset.BACK, fill = true), GridKey.of(KeyPreset.RIGHT, fill = true))),
        )
    }),
    SPACEBAR("Spacebar", { listOf(GridRow(listOf(GridKey.defaultFor(KeyPreset.JUMP)))) }),
    MOUSE("Mouse", { listOf(GridRow(listOf(GridKey.defaultFor(KeyPreset.ATTACK), GridKey.defaultFor(KeyPreset.USE)))) }),
    SPRINT("Sprint", { listOf(GridRow(listOf(GridKey.of(KeyPreset.SPRINT, fill = true)))) }),
    SNEAK("Sneak", { listOf(GridRow(listOf(GridKey.of(KeyPreset.SNEAK, fill = true)))) }),
    CUSTOM("Custom key", { listOf(GridRow(listOf(GridKey.of(KeyPreset.CUSTOM)))) }),
    EMPTY("Empty row", { listOf(GridRow()) })
}

class KeyGridModel {
    var rows: MutableList<GridRow> = mutableStateListOf<GridRow>().apply { addAll(KeyGridCodec.defaultRows()) }
        private set

    var revision by mutableStateOf(0)
        private set

    var persist: (String) -> Unit = {}

    private var encoded = ""

    fun sync(data: String) {
        if (data === encoded) return
        if (data != encoded) {
            rows = mutableStateListOf<GridRow>().apply { addAll(KeyGridCodec.decode(data)) }
            revision++
        }
        encoded = data
    }

    fun replace(next: List<GridRow>) {
        rows = mutableStateListOf<GridRow>().apply { addAll(next) }
        changed()
    }

    fun changed() {
        encoded = KeyGridCodec.encode(rows)
        revision++
        persist(encoded)
    }

    fun deepCopy(): KeyGridModel = KeyGridModel().also { it.sync(KeyGridCodec.encode(rows)) }

    fun allKeys(): List<GridKey> = rows.flatMap { it.keys }

    fun hasBar(): Boolean = rows.any { row -> row.keys.any { it.bar } }

    fun hasJump(): Boolean = rows.any { row -> row.keys.any { it.preset == KeyPreset.JUMP } }

    fun hasMovement(): Boolean = rows.any { row -> row.keys.any { it.preset.isMovement } }
}
