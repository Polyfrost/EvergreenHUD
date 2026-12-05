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
import org.polyfrost.compose.composables.margin
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.mc.McFontQueue
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.compose.render.snappedRect
import org.polyfrost.evergreenhud.client.utils.applyCase
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.evergreenhud.client.utils.fastRemoveIfReversed
import org.polyfrost.evergreenhud.client.utils.isHeld
import org.polyfrost.evergreenhud.client.utils.matchesKeyCode
import org.polyfrost.evergreenhud.client.utils.matchesMouseButton
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.DraggableList
import org.polyfrost.oneconfig.api.config.v1.annotations.Include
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
private const val ROW_EXTRA = "Extra Key"

private const val MODE_NORMAL = 0
private const val MODE_SINGLE = 1
private const val MODE_CUSTOM = 2

private const val UNKNOWN_KEY = "?"

private const val JUMP_PULSE_NS = 75_000_000L
private const val JUMP_IDLE_NS = 1_000_000_000L

private const val JUMP_HOLD_BACKDATE_NS = 100_000_000L

private const val UP = "▲"
private const val DOWN = "▼"
private const val LEFT = "◀"
private const val RIGHT = "▶"

private val ARROW_CODES = intArrayOf(InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT)

private val LABEL_OPTIONS = listOf(
    "forwardLabel", "leftLabel", "backLabel", "rightLabel", "attackLabel", "useLabel", "sprintLabel", "sneakLabel",
)

private val BIND_OPTIONS = listOf(
    "forwardBind", "leftBind", "backBind", "rightBind", "jumpBind", "attackBind", "useBind", "sprintBind", "sneakBind",
)

private val SINGLE_KEY_OPTIONS = listOf("customBind", "customLabel")

private const val UP_SHORT = "Up"
private const val DOWN_SHORT = "Down"
private const val LEFT_SHORT = "Left"
private const val RIGHT_SHORT = "Right"

class KeystrokesHud : Hud(
    id = "keystrokes.json",
    title = "Keystrokes",
    category = Category.INFO,
) {
    @RadioButton(
        title = "Mode",
        description = "Normal draws the movement layout. Single Key draws one key of your choice. Custom draws the movement layout with keys you pick.",
        options = ["Normal", "Single Key", "Custom"],
    )
    var mode = MODE_NORMAL

    @DraggableList(
        title = "Rows",
        description = "Rows to show, and their order.",
        checkable = true,
        options = [ROW_MOVEMENT, ROW_SPACEBAR, ROW_MOUSE, ROW_SPRINT, ROW_SNEAK, ROW_EXTRA],
    )
    var rows = arrayOf(ROW_MOVEMENT, ROW_SPACEBAR, ROW_MOUSE)

    @Keybind(title = "Key", description = "Key shown in Single Key mode and in the Extra Key row.")
    var customBind: OneConfigKeybind = KeybindHelper.builder().key(InputConstants.KEY_G).build()

    @Text(title = "Key Label", description = "Text on the key. Empty uses the key's name.")
    var customLabel = ""

    @Keybind(title = "Forward Key", description = "Key shown in the forward slot. Unbound uses your forward control.", subcategory = "Custom Keys")
    var forwardBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Left Key", description = "Key shown in the left slot. Unbound uses your left control.", subcategory = "Custom Keys")
    var leftBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Back Key", description = "Key shown in the back slot. Unbound uses your back control.", subcategory = "Custom Keys")
    var backBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Right Key", description = "Key shown in the right slot. Unbound uses your right control.", subcategory = "Custom Keys")
    var rightBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Spacebar Key", description = "Key shown on the spacebar. Unbound uses your jump control.", subcategory = "Custom Keys")
    var jumpBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Attack Key", description = "Key shown in the attack slot. Unbound uses your attack control.", subcategory = "Custom Keys")
    var attackBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Use Key", description = "Key shown in the use slot. Unbound uses your use control.", subcategory = "Custom Keys")
    var useBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Sprint Key", description = "Key shown in the sprint row. Unbound uses your sprint control.", subcategory = "Custom Keys")
    var sprintBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Keybind(title = "Sneak Key", description = "Key shown in the sneak row. Unbound uses your sneak control.", subcategory = "Custom Keys")
    var sneakBind: OneConfigKeybind = KeybindHelper.builder().build()

    @Include
    var keystrokesVersion = 0

    @Slider(title = "Key Width", description = "Width of each key.", min = 8F, max = 96F, step = 1F)
    var customWidth = KEY

    @Slider(title = "Key Height", description = "Height of each key.", min = 8F, max = 96F, step = 1F)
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

    @Slider(title = "Background Fade In (ms)", description = "Background fade time when pressed.", min = 0F, max = 250F, step = 1F)
    var bgFadeInMs = 75f

    @Slider(title = "Background Fade Out (ms)", description = "Background fade time when released.", min = 0F, max = 250F, step = 1F)
    var bgFadeOutMs = 75f

    @Slider(title = "Text Fade In (ms)", description = "Text fade time when pressed.", min = 0F, max = 250F, step = 1F)
    var textFadeInMs = 0f

    @Slider(title = "Text Fade Out (ms)", description = "Text fade time when released.", min = 0F, max = 250F, step = 1F)
    var textFadeOutMs = 0f

    @Text(title = "Forward Label", description = "Text on the forward key. Empty uses the key's name.", subcategory = "Key Labels")
    var forwardLabel = ""

    @Text(title = "Left Label", description = "Text on the left key. Empty uses the key's name.", subcategory = "Key Labels")
    var leftLabel = ""

    @Text(title = "Back Label", description = "Text on the back key. Empty uses the key's name.", subcategory = "Key Labels")
    var backLabel = ""

    @Text(title = "Right Label", description = "Text on the right key. Empty uses the key's name.", subcategory = "Key Labels")
    var rightLabel = ""

    @Text(title = "Attack Label", description = "Text on the attack key. Empty uses the key's name.", subcategory = "Key Labels")
    var attackLabel = ""

    @Text(title = "Use Label", description = "Text on the use key. Empty uses the key's name.", subcategory = "Key Labels")
    var useLabel = ""

    @Text(title = "Sprint Label", description = "Text on the sprint key. Empty uses the key's name.", subcategory = "Key Labels")
    var sprintLabel = ""

    @Text(title = "Sneak Label", description = "Text on the sneak key. Empty uses the key's name.", subcategory = "Key Labels")
    var sneakLabel = ""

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

    private val isSingle: Boolean get() = mode == MODE_SINGLE

    private val isCustom: Boolean get() = mode == MODE_CUSTOM

    private val showJump: Boolean get() = !isSingle && ROW_SPACEBAR in rows

    private val showClicks: Boolean get() = !isSingle && ROW_MOUSE in rows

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
        customBind = customBind.copied()
        forwardBind = forwardBind.copied()
        leftBind = leftBind.copied()
        backBind = backBind.copied()
        rightBind = rightBind.copied()
        jumpBind = jumpBind.copied()
        attackBind = attackBind.copied()
        useBind = useBind.copied()
        sprintBind = sprintBind.copied()
        sneakBind = sneakBind.copied()
        keys = KeyState()
        handlers = ArrayList(2)
    }

    override fun setup() {
        super.setup()
        if (isReal) {
            if (keystrokesVersion < 1) {
                if (!isSingle) {
                    customWidth = KEY
                    customHeight = KEY
                }
                keystrokesVersion = 1
                getProperty("keystrokesVersion").removeMetadata("default")
            }
            tree?.getProp("customBind")?.addMetadata(KeybindMetadata.NO_MIRROR, true)
            KeybindManager.unregister(customBind)
            for (option in BIND_OPTIONS) tree?.getProp(option)?.addMetadata(KeybindMetadata.NO_MIRROR, true)
            for (bind in slotBinds()) KeybindManager.unregister(bind)
            addDependency("arrows", null) {
                if (isSingle || font != Font.Minecraft) Property.Display.DISABLED else Property.Display.SHOWN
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
                if (isSingle) Property.Display.HIDDEN else Property.Display.SHOWN
            }
            addDependency("keyGap", null) {
                if (isSingle) Property.Display.DISABLED else Property.Display.SHOWN
            }
            for (option in LABEL_OPTIONS) {
                addDependency(option, null) {
                    if (isSingle) Property.Display.HIDDEN else Property.Display.SHOWN
                }
            }
            for (option in BIND_OPTIONS) {
                addDependency(option, null) {
                    if (isCustom) Property.Display.SHOWN else Property.Display.HIDDEN
                }
            }
            for (option in listOf("customBind", "customLabel")) {
                addDependency(option, null) {
                    if (isSingle || ROW_EXTRA in rows) Property.Display.SHOWN else Property.Display.DISABLED
                }
            }
            for (option in listOf(
                "mode", "rows", "arrows", "cpsMode", "keyGap", "spaceH", "spaceLineW", "spaceLineH", "keyRadius",
                "customWidth", "customHeight",
            ) + SINGLE_KEY_OPTIONS + LABEL_OPTIONS + BIND_OPTIONS) {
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
                        onClick({ it.matchesMouseButton(btn) }) { it.mouseBtns?.contains(btn) == true }
                    }

                    0 -> keys.downMouse.remove(btn)
                }
            })
            handlers.add(eventHandler { (key, _, state): KeyInputEvent ->
                when (state) {
                    1 -> {
                        keys.downKeys.add(key)
                        if (key != 0) onClick({ it.matchesKeyCode(key) }) { it.keyCodes?.contains(key) == true }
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

    private inline fun onClick(matchesKey: (KeyMapping) -> Boolean, matchesBind: (OneConfigKeybind) -> Boolean) {
        if (!showClicks || cpsMode == CPS_NONE) return
        val o = mc.options ?: return
        val now = System.nanoTime()
        val mods = heldMods()
        if (if (isCustom && attackBind.isBound) matchesBind(attackBind) && attackBind.test(keys.downKeys, keys.downMouse, mods) else matchesKey(o.keyAttack)) keys.attackClicks.add(now)
        if (if (isCustom && useBind.isBound) matchesBind(useBind) && useBind.test(keys.downKeys, keys.downMouse, mods) else matchesKey(o.keyUse)) keys.useClicks.add(now)
    }

    private fun slotBinds(): List<OneConfigKeybind> =
        listOf(forwardBind, leftBind, backBind, rightBind, jumpBind, attackBind, useBind, sprintBind, sneakBind)

    override fun update(): Boolean {
        val o = mc.options ?: return false
        val now = System.nanoTime()
        val dtMs = (now - keys.lastNanos).coerceAtLeast(0L) / 1_000_000f
        keys.lastNanos = now
        var changed = pullTextFromDesigner() || keys.dirty
        keys.dirty = false
        if (keys.mappingRev != KeyMappingRevision.value) {
            keys.mappingRev = KeyMappingRevision.value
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

        if (screenOpen()) {
            keys.downKeys.clear()
            keys.downMouse.clear()
        }
        val mods = heldMods()
        fun bindHeld(bind: OneConfigKeybind) = bind.test(keys.downKeys, keys.downMouse, mods)
        if (isSingle) {
            pollTo(keys.custom, if (bindHeld(customBind)) 1f else 0f)
            return changed
        }

        fun held(bind: OneConfigKeybind, key: KeyMapping) =
            isReal && if (isCustom && bind.isBound) bindHeld(bind) else if (perTick) key.isDown else key.isHeld()
        fun poll(state: KeyFade, bind: OneConfigKeybind, key: KeyMapping) = pollTo(state, if (held(bind, key)) 1f else 0f)
        poll(keys.forward, forwardBind, o.keyUp)
        poll(keys.left, leftBind, o.keyLeft)
        poll(keys.back, backBind, o.keyDown)
        poll(keys.right, rightBind, o.keyRight)
        if (jumpPulse) pollTo(keys.jump, if (jumpShown(held(jumpBind, o.keyJump), now)) 1f else 0f) else poll(keys.jump, jumpBind, o.keyJump)
        poll(keys.attack, attackBind, o.keyAttack)
        poll(keys.use, useBind, o.keyUse)
        poll(keys.sprint, sprintBind, o.keySprint)
        poll(keys.sneak, sneakBind, o.keyShift)
        if (ROW_EXTRA in rows) pollTo(keys.custom, if (isReal && bindHeld(customBind)) 1f else 0f)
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

    private fun jumpShown(held: Boolean, now: Long): Boolean {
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

    private fun bindLabel(bind: OneConfigKeybind): String {
        if (!bind.isBound) return UNKNOWN_KEY
        if (bind.mods == KeyModifiers.NONE && bind.keyCodes?.isNotEmpty() != true && bind.mouseBtns?.size == 1) {
            when (bind.mouseBtns!![0]) {
                InputConstants.MOUSE_BUTTON_LEFT -> return "LMB"
                InputConstants.MOUSE_BUTTON_RIGHT -> return "RMB"
                InputConstants.MOUSE_BUTTON_MIDDLE -> return "MMB"
            }
        }
        val single = bind.mods == KeyModifiers.NONE &&
            bind.mouseBtns?.isNotEmpty() != true &&
            bind.keyCodes?.size == 1
        if (single) arrowLabel(bind.keyCodes!![0])?.let { return it }
        return bind.displayName()
    }

    private inline fun slotLabel(label: String, bind: OneConfigKeybind, fallback: () -> String): String =
        label.ifBlank { if (isCustom && bind.isBound) bindLabel(bind) else fallback() }

    @Composable
    override fun Content() {
        keys.rev.value
        val o = mc.options ?: return
        val s = textScale.coerceAtLeast(0.01f)
        val px = keys.px.value
        fun q(v: Float) = if (px > 0f) (v * px).roundToInt() / px else v
        val keyW = q(customWidth * s + padLeft + padRight)
        val keyH = q(customHeight * s + padTop + padBottom)
        val gap = q(keyGap * s)
        val rowW = keyW * 3 + gap * 2
        val clickW = q((rowW - gap) / 2f)
        val clickW2 = rowW - gap - clickW
        val spaceKeyH = q(spaceH * s + padTop + padBottom)
        val useArrows = arrows && font == Font.Minecraft

        if (isSingle) {
            Key(
                customLabel.ifBlank { bindLabel(customBind) },
                keys.custom,
                keyW,
                keyH,
            )
            return
        }

        NodeColumn(gap = gap) {
            for (row in rows) when (row) {
                ROW_MOVEMENT -> {
                    NodeBox(modifier = PolyModifier.size(rowW, keyH)) {
                        Key(slotLabel(forwardLabel, forwardBind) { if (useArrows) UP else o.keyUp.label() }, keys.forward, keyW, keyH, PolyAlign.Center)
                    }
                    NodeRow(gap = gap) {
                        Key(slotLabel(leftLabel, leftBind) { if (useArrows) LEFT else o.keyLeft.label() }, keys.left, keyW, keyH)
                        Key(slotLabel(backLabel, backBind) { if (useArrows) DOWN else o.keyDown.label() }, keys.back, keyW, keyH)
                        Key(slotLabel(rightLabel, rightBind) { if (useArrows) RIGHT else o.keyRight.label() }, keys.right, keyW, keyH)
                    }
                }

                ROW_SPACEBAR -> SpaceKey(keys.jump, rowW, spaceKeyH)

                ROW_MOUSE -> NodeRow(gap = gap) {
                    ClickKey(slotLabel(attackLabel, attackBind) { o.keyAttack.label() }, keys.attack, keys.attackCps.value, clickW, keyH)
                    ClickKey(slotLabel(useLabel, useBind) { o.keyUse.label() }, keys.use, keys.useCps.value, clickW2, keyH)
                }

                ROW_SPRINT -> Key(slotLabel(sprintLabel, sprintBind) { o.keySprint.label() }, keys.sprint, rowW, keyH)

                ROW_SNEAK -> Key(slotLabel(sneakLabel, sneakBind) { o.keyShift.label() }, keys.sneak, rowW, keyH)

                ROW_EXTRA -> Key(customLabel.ifBlank { bindLabel(customBind) }, keys.custom, rowW, keyH)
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
    private fun KeyBackground(progress: Float, w: Float, h: Float) {
        keys.rev.value
        val color = keyBg(progress)
        val radius = keyRadius
        if (color.alpha == 0) return
        NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
            deviceTransform()?.get(0)?.let { if (it > 0f && abs(it - keys.px.value) > 1e-3f) keys.px.value = it }
            val r = snappedRect(x, y, cw, ch)
            rect(r[0], r[1], r[2], r[3], color, radius.coerceAtLeast(0f))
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
        NodeBox(modifier = keyModifier(w, h, align)) {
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
    private fun SpaceKey(progress: KeyFade, w: Float, h: Float) {
        keys.rev.value
        val fg = keyFg(progress.text.floatValue)
        NodeBox(modifier = keyModifier(w, h)) {
            KeyBackground(progress.bg.floatValue, w, h)
            NodeCanvas(PolyModifier.size(w, h)) { x, y, cw, ch ->
                val s = textScale
                val half = spaceLineW * s / 2f
                val thickness = spaceLineH * s
                val cx = x + cw / 2f
                val cy = y + ch / 2f - 0.5f * s
                if (showShadow && font == Font.Minecraft) {
                    line(cx - half + s, cy + s, cx + half + s, cy + s, fg.darken(0.75f), thickness)
                }
                line(cx - half, cy, cx + half, cy, fg, thickness)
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

    val rev = mutableStateOf(0)

    val px = mutableStateOf(0f)

    var dirty = false

    var mappingRev = KeyMappingRevision.value

    var lastNanos = System.nanoTime()
}

private fun OneConfigKeybind.copied(): OneConfigKeybind = copyWith(keyCodes?.copyOf(), mouseBtns?.copyOf(), mods)

object LocalJump {
    @JvmStatic
    var lastNanos = System.nanoTime() - JUMP_IDLE_NS
        private set

    @JvmStatic
    fun onJump(entity: Any) {
        if (entity === mc.player) lastNanos = System.nanoTime()
    }
}

object KeyMappingRevision {
    @JvmStatic
    var value = 0
        private set

    @JvmStatic
    fun bump() {
        value++
    }
}
