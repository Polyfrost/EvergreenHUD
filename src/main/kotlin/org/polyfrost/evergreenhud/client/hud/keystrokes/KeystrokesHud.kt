@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.runtime.Composable
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import com.mojang.blaze3d.platform.InputConstants
//? if = 1.8.9
//import org.polyfrost.oneconfig.internal.legacy.KeyCodes
import net.minecraft.client.KeyMapping
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeText
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.clip
import org.polyfrost.compose.composables.margin
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.snappedRect
import org.polyfrost.evergreenhud.client.utils.SCHEMA_CONTENT_SCALE
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STYLE_CARDS
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.migrateContentScale
import org.polyfrost.evergreenhud.client.utils.migrateHudSchema
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.evergreenhud.client.utils.fastRemoveIfReversed
import org.polyfrost.evergreenhud.client.utils.isHeld
import org.polyfrost.evergreenhud.client.utils.matchesKeyCode
import org.polyfrost.evergreenhud.client.utils.matchesMouseButton
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.DraggableList
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.config.v1.serialize.adapter.impl.PolyColorAdapter
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.KeyInputEvent
import org.polyfrost.oneconfig.api.event.v1.events.MouseInputEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeyModifiers
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindMetadata
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import kotlin.experimental.or
import kotlin.math.abs
import kotlin.math.roundToInt

private const val KEY = 16f
private const val CPS_SCALE = 0.5f
private const val DEFAULT_GAP = 2f
private const val LINE_GAP = 1f
private const val DEFAULT_SPACE_H = 11f
private const val DEFAULT_SPACE_LINE_W = 11f
private const val DEFAULT_SPACE_LINE_H = 1f
private const val FONT = 8f

private const val UNKNOWN_KEY = "?"

private const val JUMP_PULSE_NS = 75_000_000L
private const val JUMP_IDLE_NS = 1_000_000_000L

private const val JUMP_HOLD_BACKDATE_NS = 100_000_000L

private const val REPLAYED_KEYS = 31

private const val UP = "▲"
private const val DOWN = "▼"
private const val LEFT = "◀"
private const val RIGHT = "▶"

private val LAYOUT_OPTIONS = listOf("mode", "rows", "cpsMode", "spaceH", "customBind", "customLabel", "customWidth", "customHeight")

private val ARROW_CODES = intArrayOf(InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT)

private const val UP_SHORT = "Up"
private const val DOWN_SHORT = "Down"
private const val LEFT_SHORT = "Left"
private const val RIGHT_SHORT = "Right"

class KeystrokesHud : Hud(
    id = "keystrokes.json",
    title = "Keystrokes",
    category = Category.INFO,
) {
    override val searchTags: List<String>
        get() = listOf("wasd", "keys", "inputs")

    @RadioButton(
        title = "Mode",
        description = "Normal draws the movement layout. Custom draws one key of your choice.",
        options = ["Normal", "Custom"],
    )
    var mode = MODE_NORMAL

    @DraggableList(
        title = "Rows",
        description = "Rows to show, and their order.",
        checkable = true,
        options = [ROW_MOVEMENT, ROW_SPACEBAR, ROW_MOUSE, ROW_SPRINT, ROW_SNEAK],
    )
    var rows = arrayOf(ROW_MOVEMENT, ROW_SPACEBAR, ROW_MOUSE)

    @Keybind(title = "Key", description = "Key this HUD watches.")
    var customBind: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_G).build()

    @Text(title = "Key Label", description = "Text on the key. Empty uses the key's name.")
    var customLabel = ""

    @Slider(title = "Key Width", description = "Width of the key.", min = 8F, max = 96F, step = 1F)
    var customWidth = KEY

    @Slider(title = "Key Height", description = "Height of the key.", min = 8F, max = 96F, step = 1F)
    var customHeight = KEY

    @Switch(title = "Arrows", description = "Use arrows instead of key names.")
    var arrows = false

    @RadioButton(
        title = "Click Counter",
        description = "Show CPS on the mouse keys.",
        options = ["None", "Small", "Large", "Only"],
    )
    var cpsMode = CPS_NONE

    @Slider(title = "Key Spacing", description = "Gap between keys.", min = 0F, max = 10F, step = 0.5F)
    var keyGap = DEFAULT_GAP

    @Slider(title = "Spacebar Height", description = "Height of the spacebar.", min = 4F, max = 24F, step = 0.5F)
    var spaceH = DEFAULT_SPACE_H

    @Slider(title = "Spacebar Line Width", description = "Length of the spacebar line.", min = 1F, max = 48F, step = 0.5F)
    var spaceLineW = DEFAULT_SPACE_LINE_W

    @Slider(title = "Spacebar Line Thickness", description = "Thickness of the spacebar line.", min = 0.5F, max = 6F, step = 0.5F)
    var spaceLineH = DEFAULT_SPACE_LINE_H

    @Switch(title = "Show Each Jump", description = "While a jump key is held, flash it once per jump instead of keeping it lit.")
    var jumpPulse = false

    @Switch(title = "Per-Tick Updates", description = "Update keys once per game tick instead of in real time.")
    var perTick = false

    @Slider(title = "Background Fade In (ms)", description = "Background fade time when pressed.", min = 0F, max = 250F, step = 1F)
    var bgFadeInMs = 75f

    @Slider(title = "Background Fade Out (ms)", description = "Background fade time when released.", min = 0F, max = 250F, step = 1F)
    var bgFadeOutMs = 75f

    @Slider(title = "Text Fade In (ms)", description = "Text fade time when pressed.", min = 0F, max = 250F, step = 1F)
    var textFadeInMs = 0f

    @Slider(title = "Text Fade Out (ms)", description = "Text fade time when released.", min = 0F, max = 250F, step = 1F)
    var textFadeOutMs = 0f

    @Color(title = "Pressed Key Color", description = "Key fill while held.", subcategory = "Colors")
    var pressedBg = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "Pressed Text Color", subcategory = "Colors")
    var pressedText = PolyColor(0xFF000000.toInt())

    private val isCustom: Boolean get() = mode == MODE_CUSTOM

    private val showJump: Boolean get() = !isCustom && ROW_SPACEBAR in rows

    private val showClicks: Boolean get() = !isCustom && ROW_MOUSE in rows

    @Transient
    private var grid = KeyGridModel()

    @Transient
    private var gridBuilt = false

    @Transient
    private var keys = KeyState()

    @Transient
    private var handlers: ArrayList<EventHandler<*>> = ArrayList(2)

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun onCloned() {
        rows = rows.copyOf()
        grid = KeyGridModel()
        rebuildGrid()
        customBind = customBind.copied()
        keys = KeyState()
        handlers = ArrayList(2)
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_STYLE_CARDS) moveKeyStylesToCards(saved)
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale()
    }

    private fun moveKeyStylesToCards(saved: Tree) {
        fun color(name: String, fallback: Int): PolyColor {
            val raw = saved.getProp(name)?.get() ?: return PolyColor(fallback)
            return raw as? PolyColor ?: runCatching { PolyColorAdapter().deserialize(raw) }.getOrNull() ?: PolyColor(fallback)
        }
        bgPolyColor = color("unpressedBg", 0x80000000.toInt())
        textPolyColor = color("unpressedText", 0xFFFFFFFF.toInt())
        bgRadius = saved.getProp("keyRadius")?.getAs<Number?>()?.toFloat() ?: 4f
        showBackground = true
        borderEnabled = false
        for (old in listOf("unpressedBg", "unpressedText", "keyRadius")) tree?.remove(old)
    }

    override fun setup() {
        super.setup()
        rebuildGrid()
        if (isReal) {
            KeyframeSync.channel(this, "keys")?.let { id -> KeyframeSync.register(keys, id, KeyState::playbackSample) }
            tree?.getProp("customBind")?.addMetadata(KeybindMetadata.NO_MIRROR, true)
            KeybindManager.unregister(customBind)
            addDependency("arrows", null) {
                if (isCustom || font != Font.Minecraft) Property.Display.DISABLED else Property.Display.SHOWN
            }
            addDependency("cpsMode", null) {
                if (showClicks) Property.Display.SHOWN else Property.Display.DISABLED
            }
            for (option in listOf("spaceH", "spaceLineW", "spaceLineH", "jumpPulse")) {
                addDependency(option, null) {
                    if (showJump) Property.Display.SHOWN else Property.Display.DISABLED
                }
            }
            addDependency("rows", null) {
                if (isCustom) Property.Display.HIDDEN else Property.Display.SHOWN
            }
            addDependency("keyGap", null) {
                if (isCustom) Property.Display.DISABLED else Property.Display.SHOWN
            }
            for (option in listOf("customBind", "customLabel", "customWidth", "customHeight")) {
                addDependency(option, null) {
                    if (isCustom) Property.Display.SHOWN else Property.Display.DISABLED
                }
            }
            for (option in LAYOUT_OPTIONS) {
                addCallback(option) {
                    rebuildGrid()
                    keys.rev.value++
                    keys.dirty = true
                }
            }
            for (option in listOf("arrows", "keyGap", "spaceLineW", "spaceLineH")) {
                addCallback(option) {
                    keys.rev.value++
                    keys.dirty = true
                }
            }

            handlers.add(eventHandler { (btn, state): MouseInputEvent ->
                when (state) {
                    1 -> {
                        keys.downMouse.add(btn)
                        onClick { key, mapping -> mapping?.matchesMouseButton(btn) ?: (key.bind.mouseBtns?.contains(btn) == true) }
                    }

                    0 -> keys.downMouse.remove(btn)
                }
            })
            handlers.add(eventHandler { (key, _, state): KeyInputEvent ->
                when (state) {
                    1 -> {
                        keys.downKeys.add(key)
                        if (key != 0) onClick { k, mapping -> mapping?.matchesKeyCode(key) ?: (k.bind.keyCodes?.contains(key) == true) }
                    }

                    0 -> keys.downKeys.remove(key)
                }
            })
        }
    }

    private fun rebuildGrid() {
        grid.replace(LegacyLayout.rows(mode, rows, customBind, customLabel, customWidth, customHeight, cpsMode, spaceH))
        gridBuilt = true
    }

    override fun remove() {
        for (handler in handlers) handler.unregister()
        handlers.clear()
        keys.runtime.clear()
    }

    private inline fun onClick(matches: (GridKey, KeyMapping?) -> Boolean) {
        val now = System.nanoTime()
        val mods = heldMods()
        for (r in 0 until grid.rows.size) {
            val row = grid.rows[r].keys
            for (k in 0 until row.size) {
                val key = row[k]
                if (key.cps != CPS_NONE && key.preset.isInteractive && countsClick(key, mods, matches)) keys.of(key).clicks.add(now)
            }
        }
    }

    private inline fun countsClick(key: GridKey, mods: Byte, matches: (GridKey, KeyMapping?) -> Boolean): Boolean {
        val mapping = key.preset.mapping()
        if (!matches(key, mapping)) return false
        return mapping != null || key.bind.test(keys.downKeys, keys.downMouse, mods)
    }

    override fun update(): Boolean {
        if (mc.options == null) return false
        if (!gridBuilt) rebuildGrid()
        val now = System.nanoTime()
        val frameNow = KeyframeSync.nanoTime()
        val dtMs = (frameNow - keys.lastNanos).coerceAtLeast(0L) / 1_000_000f
        keys.lastNanos = frameNow
        val replayed = KeyframeSync.replayed(KeyframeSync.channel(this, "keys"))?.split(',')
        val replayedMask = replayed?.getOrNull(0)?.toIntOrNull()
        var liveMask = 0
        fun pressed(index: Int, live: Boolean): Float {
            val replayable = index < REPLAYED_KEYS
            if (live && replayable) liveMask = liveMask or (1 shl index)
            return if (replayedMask != null && replayable) {
                if (replayedMask shr index and 1 == 1) 1f else 0f
            } else if (live) 1f else 0f
        }
        var changed = keys.dirty
        keys.dirty = false
        if (grid.revision != keys.seenRevision) {
            keys.seenRevision = grid.revision
            keys.retain(grid.allKeys())
            keys.rev.value++
            changed = true
        }
        fun step(cur: Float, target: Float, inMs: Float, outMs: Float): Float = when {
            cur < target -> (cur + if (inMs <= 0f) 1f else dtMs / inMs).coerceAtMost(target)
            cur > target -> (cur - if (outMs <= 0f) 1f else dtMs / outMs).coerceAtLeast(target)
            else -> cur
        }
        fun pollTo(fade: KeyFade, target: Float) {
            val bg = step(fade.bg.floatValue, target, bgFadeInMs, bgFadeOutMs)
            val text = step(fade.text.floatValue, target, textFadeInMs, textFadeOutMs)
            if (bg != fade.bg.floatValue || text != fade.text.floatValue) {
                fade.bg.floatValue = bg
                fade.text.floatValue = text
                changed = true
            }
        }

        val screen = screenOpen()
        val mods = heldMods()
        var index = 0
        var rebound = false
        for (r in 0 until grid.rows.size) {
            val row = grid.rows[r].keys
            for (k in 0 until row.size) {
                val key = row[k]
                if (!key.preset.isInteractive) continue
                val rt = keys.of(key)
                val mapping = key.preset.mapping()
                if (mapping != null) {
                    //~ if = 1.8.9 '.saveString()' -> '.keyCode'
                    val bound: Any = mapping.saveString()
                    if (rt.bound != bound) {
                        rt.bound = bound
                        rebound = true
                    }
                }
                val live = when {
                    !isReal -> false
                    mapping == null -> !screen && key.bind.test(keys.downKeys, keys.downMouse, mods)
                    jumpPulse && key.preset == KeyPreset.JUMP -> jumpShown(rt, mapping, now)
                    else -> if (perTick) mapping.isDown else mapping.isHeld()
                }
                pollTo(rt.fade, pressed(index, live))
                if (key.cps != CPS_NONE) {
                    rt.clicks.fastRemoveIfReversed { now - it > 1_000_000_000 }
                    val shown = replayed?.getOrNull(1 + index)?.toIntOrNull() ?: rt.clicks.size
                    if (rt.cps.intValue != shown) {
                        rt.cps.intValue = shown
                        changed = true
                    }
                    keys.liveCps(index, rt.clicks.size)
                } else {
                    keys.liveCps(index, 0)
                }
                index++
            }
        }
        keys.interactiveCount = index
        keys.presses.live = liveMask
        if (rebound) {
            keys.rev.value++
            changed = true
        }
        return changed
    }

    private fun jumpShown(rt: KeyRuntime, key: KeyMapping, now: Long): Boolean {
        val held = if (perTick) key.isDown else key.isHeld()
        if (!held) {
            rt.jumpWasHeld = false
            return false
        }
        if (!rt.jumpWasHeld) {
            rt.jumpWasHeld = true
            rt.jumpHeldSince = now - JUMP_HOLD_BACKDATE_NS
        }
        val last = LocalJump.lastNanos
        val since = now - last
        return last - rt.jumpHeldSince < 0 || since < JUMP_PULSE_NS || since > JUMP_IDLE_NS
    }

    private fun screenOpen(): Boolean = Platform.screen().current<Any?>() != null

    private fun heldMods(): Byte {
        val k = Platform.compatibility().keys()
        var mods = KeyModifiers.NONE
        fun add(a: Int, b: Int, flag: Byte) {
            if (a in keys.downKeys || b in keys.downKeys) mods = (mods or flag)
        }
        add(k.keyLeftShift, k.keyRightShift, KeyModifiers.SHIFT)
        add(k.keyLeftControl, k.keyRightControl, KeyModifiers.CTRL)
        add(k.keyLeftAlt, k.keyRightAlt, KeyModifiers.ALT)
        add(k.keyLeftSuper, k.keyRightSuper, KeyModifiers.META)
        return mods
    }

    private fun customBindLabel(bind: OneConfigKeybind): String {
        if (!bind.isBound) return UNKNOWN_KEY
        val single = bind.mods == KeyModifiers.NONE &&
            bind.mouseBtns?.isNotEmpty() != true &&
            bind.keyCodes?.size == 1
        if (single) arrowLabel(bind.keyCodes!![0])?.let { return it }
        return bind.displayName()
    }

    @Composable
    private fun autoLabel(key: GridKey, useArrows: Boolean): String = when (key.preset) {
        KeyPreset.FORWARD -> if (useArrows) UP else key.preset.mapping()?.label() ?: UNKNOWN_KEY
        KeyPreset.LEFT -> if (useArrows) LEFT else key.preset.mapping()?.label() ?: UNKNOWN_KEY
        KeyPreset.BACK -> if (useArrows) DOWN else key.preset.mapping()?.label() ?: UNKNOWN_KEY
        KeyPreset.RIGHT -> if (useArrows) RIGHT else key.preset.mapping()?.label() ?: UNKNOWN_KEY
        KeyPreset.CUSTOM -> customBindLabel(key.bind)
        else -> key.preset.mapping()?.label() ?: UNKNOWN_KEY
    }

    @Composable
    override fun Content() {
        keys.rev.value
        if (mc.options == null) return
        val px = keys.px.value
        fun q(v: Float) = if (px > 0f) (v * px).roundToInt() / px else v
        val useArrows = arrows && font == Font.Minecraft
        val fixed = staticWidth && staticW > 0f && staticH > 0f
        val keyGapQ = q(keyGap)
        val normalW = if (isCustom) 0f else 3 * q(KEY + padLeft + padRight) + 2 * keyGapQ
        val layout = layoutGrid(grid.rows, padLeft + padRight, padTop + padBottom, keyGapQ, ::q, if (fixed) q(staticW) else 0f, normalW)

        NodeBox(modifier = PolyModifier.size(if (fixed) staticW else layout.w, if (fixed) staticH else layout.h)) {
            NodeBox(modifier = PolyModifier.size(layout.w, layout.h).align(if (fixed) alignment else PolyAlign.TopLeft)) {
                for (placed in layout.keys) {
                    val key = placed.key
                    if (!key.preset.isInteractive) continue
                    val rt = keys.of(key)
                    val mod = PolyModifier.size(placed.w, placed.h).align(PolyAlign.TopLeft).margin(placed.x, placed.y, 0f, 0f)
                    val label = key.label.ifBlank { autoLabel(key, useArrows) }
                    val cps = rt.cps.intValue
                    when {
                        key.bar -> SpaceKey(rt.fade, placed.w, placed.h, mod)
                        key.cps == CPS_SMALL -> Key(label, rt.fade, placed.w, placed.h, mod, sub = "$cps CPS")
                        key.cps == CPS_LARGE -> Key(if (cps > 0) cps.toString() else label, rt.fade, placed.w, placed.h, mod)
                        key.cps == CPS_ONLY -> Key(cps.toString(), rt.fade, placed.w, placed.h, mod)
                        else -> Key(label, rt.fade, placed.w, placed.h, mod)
                    }
                }
            }
        }
    }

    private fun blend(unpressed: PolyColor, pressed: PolyColor, progress: Float): PolyColor = when {
        progress <= 0f -> unpressed
        progress >= 1f -> pressed
        else -> unpressed.lerp(pressed, progress)
    }

    private fun keyFg(progress: Float): PolyColor = blend(textPolyColor, pressedText, progress)

    private fun keyBg(progress: Float): PolyColor =
        blend(if (showBackground) bgPolyColor else PolyColor(pressedBg.rawArgb and 0x00FFFFFF), pressedBg, progress)

    @Composable
    private fun KeyBackground(progress: Float, w: Float, h: Float) {
        keys.rev.value
        val color = keyBg(progress)
        val radius = bgRadius.coerceAtLeast(0f)
        val stroke = if (showBackground && borderEnabled) borderSize else 0f
        val strokeColor = borderPolyColor
        if (color.alpha == 0 && (stroke <= 0f || strokeColor.alpha == 0)) return
        NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
            deviceTransform()?.get(0)?.let { if (it > 0f && abs(it - keys.px.value) > 1e-3f) keys.px.value = it }
            val r = snappedRect(x, y, cw, ch)
            rect(r[0], r[1], r[2], r[3], color, radius)
            if (stroke > 0f) {
                val half = stroke / 2f
                rectStroke(r[0] + half, r[1] + half, r[2] - stroke, r[3] - stroke, strokeColor, stroke, (radius - half).coerceAtLeast(0f))
            }
        }
    }

    @Composable
    private fun Key(label: String, progress: KeyFade, w: Float, h: Float, modifier: PolyModifier, sub: String? = null) {
        keys.rev.value
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = modifier.clip(bgRadius.coerceAtLeast(0f))) {
            KeyBackground(progress.bg.floatValue, w, h)
            val subScale = textScale * CPS_SCALE
            if (font == Font.Minecraft) {
                val lineH = McFontQueue.measureTextHeight(textScale)
                val lineGap = LINE_GAP * textScale
                val totalH = if (sub == null) lineH else lineH + lineGap + McFontQueue.measureTextHeight(subScale)
                val topPad = ((h - totalH) / 2f + textScale).coerceIn(0f, (h - totalH).coerceAtLeast(0f))
                McLine(label, fg, w, topPad, textScale)
                if (sub != null) McLine(sub, fg, w, topPad + lineH + lineGap, subScale)
            } else if (sub == null) {
                KeyText(label, fg, textScale)
            } else {
                NodeColumn(gap = LINE_GAP * textScale, modifier = PolyModifier.align(PolyAlign.Center)) {
                    KeyText(label, fg, textScale)
                    KeyText(sub, fg, subScale)
                }
            }
        }
    }

    @Composable
    private fun McLine(raw: String, color: PolyColor, w: Float, topPad: Float, scale: Float) {
        val text = applyCase(raw)
        val visibleW = (McFontQueue.measureTextWidth(text, scale) - scale).coerceAtLeast(0f)
        val leftPad = ((w - visibleW) / 2f).coerceAtLeast(0f)
        NodeMcText(
            text,
            color = color,
            shadow = showShadow,
            scale = scale,
            modifier = PolyModifier.align(PolyAlign.TopLeft).margin(leftPad, topPad, 0f, 0f),
        )
    }

    @Composable
    private fun KeyText(raw: String, color: PolyColor, scale: Float) {
        val text = applyCase(raw)
        NodeText(
            text,
            color = color,
            fontSize = FONT * scale,
            font = getPoppinsFontName(),
            modifier = PolyModifier.align(PolyAlign.Center),
        )
    }

    @Composable
    private fun SpaceKey(progress: KeyFade, w: Float, h: Float, modifier: PolyModifier) {
        keys.rev.value
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = modifier) {
            KeyBackground(progress.bg.floatValue, w, h)
            NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
                val half = spaceLineW / 2f
                val cx = x + cw / 2f
                val cy = y + ch / 2f - 0.5f
                if (showShadow && font == Font.Minecraft) {
                    line(cx - half + 1f, cy + 1f, cx + half + 1f, cy + 1f, fg.darken(0.75f), spaceLineH)
                }
                line(cx - half, cy, cx + half, cy, fg, spaceLineH)
            }
        }
    }

    private fun KeyMapping.label(): String {
        when {
            matchesMouseButton(InputConstants.MOUSE_BUTTON_LEFT) -> return "LMB"
            matchesMouseButton(InputConstants.MOUSE_BUTTON_RIGHT) -> return "RMB"
            matchesMouseButton(InputConstants.MOUSE_BUTTON_MIDDLE) -> return "MMB"
        }
        for (code in ARROW_CODES) {
            if (matchesKeyCode(code)) return arrowLabel(code) ?: break
        }
        //~ if = 1.8.9 'translatedKeyMessage.string' -> 'KeyCodes.fromLegacy(keyCode).displayName.string'
        return translatedKeyMessage.string
    }

    private fun arrowLabel(code: Int): String? {
        val glyphs = font == Font.Minecraft
        return when (code) {
            InputConstants.KEY_UP -> if (glyphs) UP else UP_SHORT
            InputConstants.KEY_DOWN -> if (glyphs) DOWN else DOWN_SHORT
            InputConstants.KEY_LEFT -> if (glyphs) LEFT else LEFT_SHORT
            InputConstants.KEY_RIGHT -> if (glyphs) RIGHT else RIGHT_SHORT
            else -> null
        }
    }
}

/**
 * Keyframe samples once per tick. A sample is the keys held now plus keys pressed since the last sample,
 * so taps shorter than a tick are kept and releases are not delayed.
 */
internal class PressLatch {
    var live = 0
        set(value) {
            pressed = pressed or (value and field.inv())
            field = value
        }

    private var pressed = 0

    fun sample(): Int = (live or pressed).also { pressed = 0 }
}

object LocalJump {
    @JvmStatic
    var lastNanos = System.nanoTime() - JUMP_IDLE_NS
        private set

    @JvmStatic
    fun onJump(entity: Any) {
        if (entity === mc.player) lastNanos = System.nanoTime()
    }
}
