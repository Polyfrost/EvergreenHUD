@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.runtime.Composable
import com.mojang.blaze3d.platform.InputConstants
//? if = 1.8.9
//import org.polyfrost.oneconfig.internal.legacy.KeyCodes
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import net.minecraft.client.KeyMapping
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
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
import org.polyfrost.evergreenhud.client.utils.withAlphaScaled
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.DraggableList
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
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
import kotlin.math.min
import kotlin.math.roundToInt

private const val KEY = 16f
private const val CPS_SCALE = 0.5f
private const val DEFAULT_GAP = 2f
private const val LINE_GAP = 1f
private const val DEFAULT_SPACE_H = 11f
private const val DEFAULT_SPACE_LINE_W = 11f
private const val DEFAULT_SPACE_LINE_H = 1f
private const val FONT = 8f

private const val CPS_NONE = 0
private const val CPS_SMALL = 1
private const val CPS_LARGE = 2
private const val CPS_ONLY = 3

private const val ROW_MOVEMENT = "Movement"
private const val ROW_SPACEBAR = "Spacebar"
private const val ROW_MOUSE = "Mouse"
private const val ROW_SPRINT = "Sprint"
private const val ROW_SNEAK = "Sneak"

private const val MODE_NORMAL = 0
private const val MODE_CUSTOM = 1

private const val UNKNOWN_KEY = "?"

private const val JUMP_PULSE_NS = 75_000_000L
private const val JUMP_IDLE_NS = 1_000_000_000L

private const val JUMP_HOLD_BACKDATE_NS = 100_000_000L

private const val UP = "▲"
private const val DOWN = "▼"
private const val LEFT = "◀"
private const val RIGHT = "▶"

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

    @Switch(title = "Show Each Jump", description = "While the spacebar is held, flash it once per jump instead of keeping it lit.")
    var jumpPulse = false

    @Switch(title = "Per-Tick Updates", description = "Update keys once per game tick instead of in real time.")
    var perTick = false

    @Slider(title = "Background Fade In (ms)", description = "Background fade time when pressed.", min = 0F, max = 500F, step = 1F)
    var bgFadeInMs = 75f

    @Slider(title = "Background Fade Out (ms)", description = "Background fade time when released.", min = 0F, max = 500F, step = 1F)
    var bgFadeOutMs = 75f

    @Slider(title = "Text Fade In (ms)", description = "Text fade time when pressed.", min = 0F, max = 250F, step = 1F)
    var textFadeInMs = 0f

    @Slider(title = "Text Fade Out (ms)", description = "Text fade time when released.", min = 0F, max = 250F, step = 1F)
    var textFadeOutMs = 0f

    @Switch(title = "Ripple", description = "On each press, the pressed key color spreads out from the center over the background fade in time. It stays while the key is held, then fades out over the background fade out time.")
    var ripple = false

    @Slider(title = "Key Corner Radius", description = "Corner radius of each key.", min = 0F, max = 16F, step = 0.5F, subcategory = "Colors")
    var keyRadius = 4f

    @Color(title = "Unpressed Key Color", description = "Key fill while not held.", subcategory = "Colors")
    var unpressedBg = PolyColor(0x80000000.toInt())

    @Color(title = "Unpressed Text Color", subcategory = "Colors")
    var unpressedText = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "Pressed Key Color", description = "Key fill while held.", subcategory = "Colors")
    var pressedBg = PolyColor(0xFFFFFFFF.toInt())

    @Color(title = "Pressed Text Color", subcategory = "Colors")
    var pressedText = PolyColor(0xFF000000.toInt())

    private val isCustom: Boolean get() = mode == MODE_CUSTOM

    private val showJump: Boolean get() = !isCustom && ROW_SPACEBAR in rows

    private val showClicks: Boolean get() = !isCustom && ROW_MOUSE in rows

    @Transient
    private var keys = KeyState()

    @Transient
    private var handlers: ArrayList<EventHandler<*>> = ArrayList(2)

    init {
        showBackground = false
    }

    override fun hasBackground(): Boolean = false

    override fun defaultPosition(): Pair<Float, Float> = 0f to 0f

    override fun onCloned() {
        customBind = customBind.copyWith(customBind.keyCodes?.copyOf(), customBind.mouseBtns?.copyOf(), customBind.mods)
        keys = KeyState()
        handlers = ArrayList(2)
    }

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.addHudSchema()
    }

    override fun migrateLoaded(saved: Tree): Boolean = migrateHudSchema(saved) { from ->
        if (from < SCHEMA_CONTENT_SCALE) migrateContentScale { keyRadius /= it }
    }

    override fun setup() {
        super.setup()
        if (isReal) {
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
            for (option in listOf(
                "mode", "rows", "arrows", "cpsMode", "keyGap", "spaceH", "spaceLineW", "spaceLineH", "keyRadius",
                "customBind", "customLabel", "customWidth", "customHeight",
            )) {
                addCallback(option) {
                    keys.rev.value++
                    keys.dirty = true
                }
            }
            addCallback("unpressedText") { pushTextToDesigner() }
            pushTextToDesigner()
            handlers.add(eventHandler { (btn, state): MouseInputEvent ->
                when (state) {
                    1 -> {
                        keys.downMouse.add(btn)
                        onClick { it.matchesMouseButton(btn) }
                    }

                    0 -> keys.downMouse.remove(btn)
                }
            })
            handlers.add(eventHandler { (key, _, state): KeyInputEvent ->
                when (state) {
                    1 -> {
                        keys.downKeys.add(key)
                        if (key != 0) onClick { it.matchesKeyCode(key) }
                    }

                    0 -> keys.downKeys.remove(key)
                }
            })
        }
    }

    override fun remove() {
        for (handler in handlers) handler.unregister()
        handlers.clear()
        keys.attackClicks.clear()
        keys.useClicks.clear()
    }

    private fun pushTextToDesigner() {
        textPolyColor = unpressedText
    }

    private fun pullTextFromDesigner(): Boolean {
        if (textColor == unpressedText.rawArgb && textChroma == unpressedText.chroma && textChromaSpeed == unpressedText.chromaSpeed) return false
        unpressedText = textPolyColor
        keys.rev.value++
        return true
    }

    private inline fun onClick(matches: (KeyMapping) -> Boolean) {
        if (!showClicks || cpsMode == CPS_NONE) return
        val o = mc.options ?: return
        val now = System.nanoTime()
        if (matches(o.keyAttack)) keys.attackClicks.add(now)
        if (matches(o.keyUse)) keys.useClicks.add(now)
    }

    override fun update(): Boolean {
        val o = mc.options ?: return false
        val now = System.nanoTime()
        val dtMs = (now - keys.lastNanos).coerceAtLeast(0L) / 1_000_000f
        keys.lastNanos = now
        var changed = pullTextFromDesigner() || keys.dirty
        keys.dirty = false
        fun step(cur: Float, target: Float, inMs: Float, outMs: Float): Float = when {
            cur < target -> (cur + if (inMs <= 0f) 1f else dtMs / inMs).coerceAtMost(target)
            cur > target -> (cur - if (outMs <= 0f) 1f else dtMs / outMs).coerceAtLeast(target)
            else -> cur
        }
        fun pollRipple(fade: KeyFade, pressed: Boolean) {
            if (pressed && !fade.held) {
                fade.rippleSize.floatValue = 0f
                fade.rippleAlpha.floatValue = 1f
                changed = true
            }
            fade.held = pressed
            if (fade.rippleAlpha.floatValue <= 0f) return
            if (pressed && fade.rippleSize.floatValue >= 1f) return
            if (fade.rippleSize.floatValue < 1f) fade.rippleSize.floatValue = step(fade.rippleSize.floatValue, 1f, bgFadeInMs, 0f)
            if (!pressed) fade.rippleAlpha.floatValue = step(fade.rippleAlpha.floatValue, 0f, 0f, bgFadeOutMs)
            changed = true
        }
        fun pollTo(fade: KeyFade, target: Float) {
            if (ripple) {
                pollRipple(fade, target >= 1f)
            } else {
                fade.held = false
                fade.rippleAlpha.floatValue = 0f
            }
            val bg = step(fade.bg.floatValue, target, bgFadeInMs, bgFadeOutMs)
            val text = step(fade.text.floatValue, target, textFadeInMs, textFadeOutMs)
            if (bg != fade.bg.floatValue || text != fade.text.floatValue) {
                fade.bg.floatValue = bg
                fade.text.floatValue = text
                changed = true
            }
        }

        if (isCustom) {
            if (screenOpen()) {
                keys.downKeys.clear()
                keys.downMouse.clear()
            }
            pollTo(keys.custom, if (customBind.test(keys.downKeys, keys.downMouse, heldMods())) 1f else 0f)
            return changed
        }

        val mappings = keys.mappings ?: arrayOf(o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyAttack, o.keyUse, o.keySprint, o.keyShift).also { keys.mappings = it }
        var rebound = false
        for (i in mappings.indices) {
            //~ if = 1.8.9 '.saveString()' -> '.keyCode'
            val bound: Any = mappings[i].saveString()
            if (keys.bound[i] != bound) {
                keys.bound[i] = bound
                rebound = true
            }
        }
        if (rebound) {
            keys.rev.value++
            changed = true
        }

        fun poll(state: KeyFade, key: KeyMapping) = pollTo(state, if (isReal && if (perTick) key.isDown else key.isHeld()) 1f else 0f)
        poll(keys.forward, o.keyUp)
        poll(keys.left, o.keyLeft)
        poll(keys.back, o.keyDown)
        poll(keys.right, o.keyRight)
        if (jumpPulse) pollTo(keys.jump, if (isReal && jumpShown(o.keyJump, now)) 1f else 0f) else poll(keys.jump, o.keyJump)
        poll(keys.attack, o.keyAttack)
        poll(keys.use, o.keyUse)
        poll(keys.sprint, o.keySprint)
        poll(keys.sneak, o.keyShift)
        if (showClicks && cpsMode != CPS_NONE) {
            fun pollCps(clicks: ArrayList<Long>, cps: MutableState<Int>) {
                clicks.fastRemoveIfReversed { now - it > 1_000_000_000 }
                if (cps.value != clicks.size) {
                    cps.value = clicks.size
                    changed = true
                }
            }
            pollCps(keys.attackClicks, keys.attackCps)
            pollCps(keys.useClicks, keys.useCps)
        }
        return changed
    }

    private fun jumpShown(key: KeyMapping, now: Long): Boolean {
        val held = if (perTick) key.isDown else key.isHeld()
        if (!held) {
            keys.jumpWasHeld = false
            return false
        }
        if (!keys.jumpWasHeld) {
            keys.jumpWasHeld = true
            keys.jumpHeldSince = now - JUMP_HOLD_BACKDATE_NS
        }
        val last = LocalJump.lastNanos
        val since = now - last
        return last - keys.jumpHeldSince < 0 || since < JUMP_PULSE_NS || since > JUMP_IDLE_NS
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

    private fun customBindLabel(): String {
        if (!customBind.isBound) return UNKNOWN_KEY
        val single = customBind.mods == KeyModifiers.NONE &&
            customBind.mouseBtns?.isNotEmpty() != true &&
            customBind.keyCodes?.size == 1
        if (single) arrowLabel(customBind.keyCodes!![0])?.let { return it }
        return customBind.displayName()
    }

    @Composable
    override fun Content() {
        keys.rev.value
        val o = mc.options ?: return
        val px = keys.px.value
        fun q(v: Float) = if (px > 0f) (v * px).roundToInt() / px else v
        val keyW = q(KEY + padLeft + padRight)
        val keyH = q(KEY + padTop + padBottom)
        val gap = q(keyGap)
        val rowW = keyW * 3 + gap * 2
        val clickW = q((rowW - gap) / 2f)
        val clickW2 = rowW - gap - clickW
        val spaceKeyH = q(spaceH + padTop + padBottom)
        val useArrows = arrows && font == Font.Minecraft

        if (isCustom) {
            Key(
                customLabel.ifBlank { customBindLabel() },
                keys.custom,
                q(customWidth + padLeft + padRight),
                q(customHeight + padTop + padBottom),
            )
            return
        }

        NodeColumn(gap = gap) {
            for (row in rows) when (row) {
                ROW_MOVEMENT -> {
                    NodeBox(modifier = PolyModifier.size(rowW, keyH)) {
                        Key(if (useArrows) UP else o.keyUp.label(), keys.forward, keyW, keyH, PolyAlign.Center)
                    }
                    NodeRow(gap = gap) {
                        Key(if (useArrows) LEFT else o.keyLeft.label(), keys.left, keyW, keyH)
                        Key(if (useArrows) DOWN else o.keyDown.label(), keys.back, keyW, keyH)
                        Key(if (useArrows) RIGHT else o.keyRight.label(), keys.right, keyW, keyH)
                    }
                }

                ROW_SPACEBAR -> SpaceKey(keys.jump, rowW, spaceKeyH)

                ROW_MOUSE -> NodeRow(gap = gap) {
                    ClickKey(o.keyAttack.label(), keys.attack, keys.attackCps.value, clickW, keyH)
                    ClickKey(o.keyUse.label(), keys.use, keys.useCps.value, clickW2, keyH)
                }

                ROW_SPRINT -> Key(o.keySprint.label(), keys.sprint, rowW, keyH)

                ROW_SNEAK -> Key(o.keyShift.label(), keys.sneak, rowW, keyH)
            }
        }
    }

    private fun blend(unpressed: PolyColor, pressed: PolyColor, progress: Float): PolyColor = when {
        progress <= 0f -> unpressed
        progress >= 1f -> pressed
        else -> unpressed.lerp(pressed, progress)
    }

    private fun keyFg(progress: Float): PolyColor = blend(unpressedText, pressedText, progress)

    private fun keyBg(progress: Float): PolyColor = blend(unpressedBg, pressedBg, progress)

    private fun keyModifier(w: Float, h: Float, align: PolyAlign? = null): PolyModifier {
        var mod = PolyModifier.size(w, h)
        if (align != null) mod = mod.align(align)
        return mod
    }

    @Composable
    private fun KeyBackground(progress: KeyFade, w: Float, h: Float) {
        keys.rev.value
        val useRipple = ripple
        val color = if (useRipple) unpressedBg else keyBg(progress.bg.floatValue)
        val size = progress.rippleSize.floatValue
        val rippleColor = pressedBg.withAlphaScaled(progress.rippleAlpha.floatValue)
        val showRipple = useRipple && progress.rippleAlpha.floatValue > 0f && size > 0f
        val radius = keyRadius.coerceAtLeast(0f)
        if (color.alpha == 0 && !showRipple) return
        NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
            deviceTransform()?.get(0)?.let { if (it > 0f && abs(it - keys.px.value) > 1e-3f) keys.px.value = it }
            val r = snappedRect(x, y, cw, ch)
            if (color.alpha != 0) rect(r[0], r[1], r[2], r[3], color, radius)
            if (showRipple) {
                val rw = cw * size
                val rh = ch * size
                val half = min(rw, rh) / 2f
                val ir = snappedRect(x + (cw - rw) / 2f, y + (ch - rh) / 2f, rw, rh)
                rect(ir[0], ir[1], ir[2], ir[3], rippleColor, min(half, half + (radius - half) * size))
            }
        }
    }

    @Composable
    private fun ClickKey(label: String, progress: KeyFade, cps: Int, w: Float, h: Float) {
        keys.rev.value
        when (cpsMode) {
            CPS_SMALL -> Key(label, progress, w, h, sub = "$cps CPS")
            CPS_LARGE -> Key(if (cps > 0) cps.toString() else label, progress, w, h)
	        CPS_ONLY -> Key(cps.toString(), progress, w, h)
            else -> Key(label, progress, w, h)
        }
    }

    @Composable
    private fun Key(label: String, progress: KeyFade, w: Float, h: Float, align: PolyAlign? = null, sub: String? = null) {
        keys.rev.value
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = keyModifier(w, h, align).clip(keyRadius.coerceAtLeast(0f))) {
            KeyBackground(progress, w, h)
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
    private fun SpaceKey(progress: KeyFade, w: Float, h: Float) {
        keys.rev.value
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = keyModifier(w, h)) {
            KeyBackground(progress, w, h)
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

private class KeyFade {
    val bg = mutableFloatStateOf(0f)
    val text = mutableFloatStateOf(0f)
    val rippleSize = mutableFloatStateOf(0f)
    val rippleAlpha = mutableFloatStateOf(0f)
    var held = false
}

private class KeyState {
    val forward = KeyFade()
    val left = KeyFade()
    val back = KeyFade()
    val right = KeyFade()
    val jump = KeyFade()
    val attack = KeyFade()
    val use = KeyFade()
    val sprint = KeyFade()
    val sneak = KeyFade()
    val attackCps = mutableStateOf(0)
    val useCps = mutableStateOf(0)
    val attackClicks = ArrayList<Long>(20)
    val useClicks = ArrayList<Long>(20)

    val downKeys = HashSet<Int>()
    val downMouse = HashSet<Int>()

    val custom = KeyFade()

    var jumpWasHeld = false
    var jumpHeldSince = 0L

    var mappings: Array<KeyMapping>? = null
    val bound = arrayOfNulls<Any>(8)

    val rev = mutableStateOf(0)

    val px = mutableStateOf(0f)

    var dirty = false

    var lastNanos = System.nanoTime()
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
