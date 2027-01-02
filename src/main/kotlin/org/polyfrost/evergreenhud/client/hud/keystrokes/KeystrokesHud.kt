@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.hud.keystrokes

import androidx.compose.runtime.Composable
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import com.mojang.blaze3d.platform.InputConstants
//? if = 1.8.9
//import org.polyfrost.oneconfig.internal.legacy.KeyCodes
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import org.polyfrost.evergreenhud.client.utils.SCHEMA_STYLE_CARDS
import org.polyfrost.evergreenhud.client.utils.addHudSchema
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.evergreenhud.client.utils.mcStyled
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

private const val CPS_NONE = 0
private const val CUSTOM_BIT = 9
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
    var customBind: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_G).inScreens().build()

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

    @Switch(title = "Show Keys In Menus", description = "Light up keys pressed while chat or a menu is open.")
    var keysInMenus = false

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
    private var keys = KeyState()

    @Transient
    private var handlers: ArrayList<EventHandler<*>> = ArrayList(2)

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
        if (isReal) {
            KeyframeSync.channel(this, "keys")?.let { id -> KeyframeSync.register(this, id) { it.playbackSample() } }
            tree?.getProp("customBind")?.addMetadata(KeybindMetadata.NO_MIRROR, true)
            KeybindManager.unregister(customBind)
            addDependency("arrows", null) {
                if (isCustom) Property.Display.DISABLED else Property.Display.SHOWN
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
                "mode", "rows", "arrows", "cpsMode", "keyGap", "spaceH", "spaceLineW", "spaceLineH",
                "customBind", "customLabel", "customWidth", "customHeight",
            )) {
                addCallback(option) {
                    keys.rev.intValue++
                    keys.dirty = true
                }
            }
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
                    1 -> if (key != 0) {
                        keys.downKeys.add(key)
                        onClick { it.matchesKeyCode(key) }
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

    private inline fun onClick(matches: (KeyMapping) -> Boolean) {
        if (!showClicks || cpsMode == CPS_NONE) return
        val o = mc.options ?: return
        val now = System.nanoTime()
        if (matches(o.keyAttack)) addClick(keys.attackClicks, now)
        if (matches(o.keyUse)) addClick(keys.useClicks, now)
    }

    // update does not run while the HUD is hidden, so old clicks are dropped here too
    private fun addClick(clicks: ArrayList<Long>, now: Long) {
        dropOldClicks(clicks, now)
        clicks.add(now)
    }

    private fun dropOldClicks(clicks: ArrayList<Long>, now: Long) {
        clicks.fastRemoveIfReversed { now - it > 1_000_000_000 }
    }

    override fun update(): Boolean {
        val o = mc.options ?: return false
        val now = System.nanoTime()
        val frameNow = KeyframeSync.nanoTime()
        val dtMs = (frameNow - keys.lastNanos).coerceAtLeast(0L) / 1_000_000f
        keys.lastNanos = frameNow
        val replayed = KeyframeSync.replayed(this, "keys")?.split(',')
        val replayedMask = replayed?.getOrNull(0)?.toIntOrNull()
        val liveMask = readKeys(now)
        val shownMask = replayedMask ?: liveMask
        var changed = keys.dirty
        keys.dirty = false
        fun step(cur: Float, target: Float, inMs: Float, outMs: Float): Float = when {
            cur < target -> (cur + if (inMs <= 0f) 1f else dtMs / inMs).coerceAtMost(target)
            cur > target -> (cur - if (outMs <= 0f) 1f else dtMs / outMs).coerceAtLeast(target)
            else -> cur
        }
        fun poll(fade: KeyFade, bit: Int) {
            val target = (shownMask shr bit and 1).toFloat()
            val bg = step(fade.bg.floatValue, target, bgFadeInMs, bgFadeOutMs)
            val text = step(fade.text.floatValue, target, textFadeInMs, textFadeOutMs)
            if (bg != fade.bg.floatValue || text != fade.text.floatValue) {
                fade.bg.floatValue = bg
                fade.text.floatValue = text
                changed = true
            }
        }

        if (isCustom) {
            poll(keys.custom, CUSTOM_BIT)
            recordLive(liveMask)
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
            keys.rev.intValue++
            changed = true
        }

        poll(keys.forward, 0)
        poll(keys.left, 1)
        poll(keys.back, 2)
        poll(keys.right, 3)
        poll(keys.jump, 4)
        poll(keys.attack, 5)
        poll(keys.use, 6)
        poll(keys.sprint, 7)
        poll(keys.sneak, 8)
        if (showClicks && cpsMode != CPS_NONE) {
            fun pollCps(clicks: ArrayList<Long>, cps: MutableIntState, replayedCps: Int?) {
                dropOldClicks(clicks, now)
                val shown = replayedCps ?: clicks.size
                if (cps.intValue != shown) {
                    cps.intValue = shown
                    changed = true
                }
            }
            pollCps(keys.attackClicks, keys.attackCps, replayed?.getOrNull(1)?.toIntOrNull())
            pollCps(keys.useClicks, keys.useCps, replayed?.getOrNull(2)?.toIntOrNull())
        }
        recordLive(liveMask)
        return changed
    }

    /** The held keys, one bit per key. Recordings store these bits, so their order can't change. */
    private fun readKeys(now: Long): Int {
        if (isCustom) {
            if (!keysInMenus && screenOpen()) {
                keys.downKeys.clear()
                keys.downMouse.clear()
            }
            return if (customBind.test(keys.downKeys, keys.downMouse, heldMods())) 1 shl CUSTOM_BIT else 0
        }
        val o = mc.options ?: return 0
        if (!isReal) return 0
        var mask = 0
        if (held(o.keyUp)) mask = mask or (1 shl 0)
        if (held(o.keyLeft)) mask = mask or (1 shl 1)
        if (held(o.keyDown)) mask = mask or (1 shl 2)
        if (held(o.keyRight)) mask = mask or (1 shl 3)
        val jumping = if (jumpPulse) jumpShown(o.keyJump, now) else held(o.keyJump)
        if (jumping) mask = mask or (1 shl 4)
        if (held(o.keyAttack)) mask = mask or (1 shl 5)
        if (held(o.keyUse)) mask = mask or (1 shl 6)
        if (held(o.keySprint)) mask = mask or (1 shl 7)
        if (held(o.keyShift)) mask = mask or (1 shl 8)
        return mask
    }

    // update does not run while the HUD is hidden, so the keys and clicks are read again here
    private fun playbackSample(): String {
        val now = System.nanoTime()
        keys.presses.live = readKeys(now)
        dropOldClicks(keys.attackClicks, now)
        dropOldClicks(keys.useClicks, now)
        return "${keys.presses.sample()},${keys.attackClicks.size},${keys.useClicks.size}"
    }

    private fun recordLive(mask: Int) {
        if (mask == keys.presses.live) return
        keys.presses.live = mask
        KeyframeSync.write(this, "keys")
    }

    private fun held(key: KeyMapping): Boolean {
        if (screenOpen()) {
            if (!keysInMenus) return key.isDown
            //? if = 1.8.9 {
            /*return key.isHeld()
            *///?} else
            return key.isDown || keys.downKeys.any { key.matchesKeyCode(it) } || keys.downMouse.any { key.matchesMouseButton(it) }
        }
        return if (perTick) key.isDown else key.isHeld()
    }

    private fun jumpShown(key: KeyMapping, now: Long): Boolean {
        if (!held(key)) {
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
        val code = customBind.keyCodes?.singleOrNull()
        if (code != null && customBind.mods == KeyModifiers.NONE && customBind.mouseBtns?.isNotEmpty() != true) {
            arrowLabel(code)?.let { return it }
        }
        return customBind.displayName()
    }

    @Composable
    override fun Content() {
        keys.rev.intValue
        val o = mc.options ?: return
        val px = keys.px.floatValue
        fun q(v: Float) = if (px > 0f) (v * px).roundToInt() / px else v
        val keyW = q(KEY + padLeft + padRight)
        val keyH = q(KEY + padTop + padBottom)
        val gap = q(keyGap)
        val rowW = keyW * 3 + gap * 2
        val clickW = q((rowW - gap) / 2f)
        val clickW2 = rowW - gap - clickW
        val spaceKeyH = q(spaceH + padTop + padBottom)
        val useArrows = arrows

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
                    ClickKey(o.keyAttack.label(), keys.attack, keys.attackCps.intValue, clickW, keyH)
                    ClickKey(o.keyUse.label(), keys.use, keys.useCps.intValue, clickW2, keyH)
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

    private fun keyFg(progress: Float): PolyColor = blend(textPolyColor, pressedText, progress)

    private fun textShadow(fg: PolyColor): PolyColor = shadowPolyColor.multiplyAlpha(fg.alphaF)

    private fun keyBg(progress: Float): PolyColor =
        blend(if (showBackground) bgPolyColor else PolyColor(pressedBg.rawArgb and 0x00FFFFFF), pressedBg, progress)

    private fun keyModifier(w: Float, h: Float, align: PolyAlign? = null): PolyModifier {
        var mod = PolyModifier.size(w, h)
        if (align != null) mod = mod.align(align)
        return mod
    }

    @Composable
    private fun KeyBackground(progress: KeyFade, w: Float, h: Float) {
        keys.rev.intValue
        val radius = bgRadius.coerceAtLeast(0f)
        val stroke = if (showBackground && borderEnabled) borderSize else 0f
        val strokeColor = borderPolyColor
        NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
            // read here so that a fade only redraws the key instead of recomposing it every frame
            val color = keyBg(progress.bg.floatValue)
            if (color.alpha == 0 && (stroke <= 0f || strokeColor.alpha == 0)) return@NodeCanvas
            deviceTransform()?.get(0)?.let { if (it > 0f && abs(it - keys.px.floatValue) > 1e-3f) keys.px.floatValue = it }
            val r = snappedRect(x, y, cw, ch)
            rect(r[0], r[1], r[2], r[3], color, radius)
            if (stroke > 0f) {
                val half = stroke / 2f
                rectStroke(r[0] + half, r[1] + half, r[2] - stroke, r[3] - stroke, strokeColor, stroke, (radius - half).coerceAtLeast(0f))
            }
        }
    }

    @Composable
    private fun ClickKey(label: String, progress: KeyFade, cps: Int, w: Float, h: Float) {
        keys.rev.intValue
        when (cpsMode) {
            CPS_SMALL -> Key(label, progress, w, h, sub = "$cps CPS")
            CPS_LARGE -> Key(if (cps > 0) cps.toString() else label, progress, w, h)
            CPS_ONLY -> Key(cps.toString(), progress, w, h)
            else -> Key(label, progress, w, h)
        }
    }

    @Composable
    private fun Key(label: String, progress: KeyFade, w: Float, h: Float, align: PolyAlign? = null, sub: String? = null) {
        keys.rev.intValue
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = keyModifier(w, h, align).clip(bgRadius.coerceAtLeast(0f))) {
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
        val text = mcStyled(applyCase(raw))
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
            shadow = showShadow,
            shadowColor = textShadow(color),
            shadowOffset = shadowOffsetX,
            font = getPoppinsFontName(),
            modifier = PolyModifier.align(PolyAlign.Center),
        )
    }

    @Composable
    private fun SpaceKey(progress: KeyFade, w: Float, h: Float) {
        keys.rev.intValue
        val fg = keyFg(progress.text.floatValue)
        val mcFont = font == Font.Minecraft
        val shadow = if (!showShadow) null else if (mcFont) fg.darken(0.75f) else textShadow(fg)
        val shadowOffset = if (mcFont) 1f else shadowOffsetX
        NodeBox(modifier = keyModifier(w, h)) {
            KeyBackground(progress, w, h)
            NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
                val half = spaceLineW / 2f
                val key = snappedRect(x, y, cw, ch)
                val cx = key[0] + key[2] / 2f
                val cy = key[1] + key[3] / 2f
                if (shadow != null) {
                    line(cx - half + shadowOffset, cy + shadowOffset, cx + half + shadowOffset, cy + shadowOffset, shadow, spaceLineH)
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

    private fun arrowLabel(code: Int): String? = when (code) {
        InputConstants.KEY_UP -> UP
        InputConstants.KEY_DOWN -> DOWN
        InputConstants.KEY_LEFT -> LEFT
        InputConstants.KEY_RIGHT -> RIGHT
        else -> null
    }
}

private class KeyFade {
    val bg = mutableFloatStateOf(0f)
    val text = mutableFloatStateOf(0f)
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
    val attackCps = mutableIntStateOf(0)
    val useCps = mutableIntStateOf(0)
    val attackClicks = ArrayList<Long>(20)
    val useClicks = ArrayList<Long>(20)

    val downKeys = HashSet<Int>()
    val downMouse = HashSet<Int>()

    val custom = KeyFade()

    var jumpWasHeld = false
    var jumpHeldSince = 0L

    var mappings: Array<KeyMapping>? = null
    val bound = arrayOfNulls<Any>(8)

    val rev = mutableIntStateOf(0)

    val px = mutableFloatStateOf(0f)

    var dirty = false

    var lastNanos = KeyframeSync.nanoTime()

    val presses = PressLatch()
}

/**
 * Keyframe samples once per tick, and older versions of it only then. A sample is the keys held now plus keys pressed since the last sample,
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
