@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.config

import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudStyles
import org.polyfrost.oneconfig.api.hud.v1.Weight
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi

object GlobalConfig : Config(
    "evergreenhud.json",
    "assets/evergreenhud/evergreenhud.svg",
    "EvergreenHUD",
    Category.HUD,
) {

    @Dropdown(title = "evergreenhud.global.font", subcategory = "evergreenhud.category.text")
    var font = Font.Minecraft

    @Color(title = "evergreenhud.global.text_color", subcategory = "evergreenhud.category.text")
    var textColor = PolyColor(0xFFFFFFFF.toInt())

    @Slider(title = "evergreenhud.global.text_scale", min = 0.5f, max = 4f, step = 0.1f, subcategory = "evergreenhud.category.text")
    var textScale = 1f

    @Dropdown(title = "evergreenhud.global.text_weight", subcategory = "evergreenhud.category.text")
    var textWeight = Weight.Regular

    @Dropdown(title = "evergreenhud.global.case_type", options = ["evergreenhud.global.case_type.option.normal", "evergreenhud.global.case_type.option.uppercase", "evergreenhud.global.case_type.option.lowercase"], subcategory = "evergreenhud.category.text")
    var caseType = 0

    @Switch(title = "evergreenhud.global.text_bold", subcategory = "evergreenhud.category.text")
    var textBold = false

    @Switch(title = "evergreenhud.global.text_italic", subcategory = "evergreenhud.category.text")
    var textItalic = false

    @Switch(title = "evergreenhud.global.text_underline", subcategory = "evergreenhud.category.text")
    var textUnderline = false

    @Switch(title = "evergreenhud.global.show_background", subcategory = "evergreenhud.category.background")
    var showBackground = true

    @Color(title = "evergreenhud.global.bg_color", subcategory = "evergreenhud.category.background")
    var bgColor = PolyColor(0x80000000.toInt())

    @Slider(title = "evergreenhud.global.bg_radius", min = 0f, max = 20f, step = 1f, subcategory = "evergreenhud.category.background")
    var bgRadius = 4f

    @Switch(title = "evergreenhud.global.show_shadow", subcategory = "evergreenhud.category.shadow")
    var showShadow = false

    @Color(title = "evergreenhud.global.shadow_color", subcategory = "evergreenhud.category.shadow")
    var shadowColor = PolyColor(0x40000000)

    @Slider(title = "evergreenhud.global.shadow_offset_x", min = -10f, max = 10f, step = 0.5f, subcategory = "evergreenhud.category.shadow")
    var shadowOffsetX = 2f

    @Slider(title = "evergreenhud.global.shadow_offset_y", min = -10f, max = 10f, step = 0.5f, subcategory = "evergreenhud.category.shadow")
    var shadowOffsetY = 2f

    @Slider(title = "evergreenhud.global.pad_top", min = 0f, max = 32f, step = 1f, subcategory = "evergreenhud.category.layout_and_scale")
    var padTop = 4f

    @Slider(title = "evergreenhud.global.pad_bottom", min = 0f, max = 32f, step = 1f, subcategory = "evergreenhud.category.layout_and_scale")
    var padBottom = 4f

    @Slider(title = "evergreenhud.global.pad_left", min = 0f, max = 32f, step = 1f, subcategory = "evergreenhud.category.layout_and_scale")
    var padLeft = 4f

    @Slider(title = "evergreenhud.global.pad_right", min = 0f, max = 32f, step = 1f, subcategory = "evergreenhud.category.layout_and_scale")
    var padRight = 4f

    @Switch(
        title = "evergreenhud.global.use_gui_scale",
        description = "evergreenhud.global.use_gui_scale.description",
        subcategory = "evergreenhud.category.layout_and_scale",
    )
    var useGuiScale = true

    @Slider(title = "evergreenhud.global.custom_scale", min = 0.5f, max = 4f, step = 0.05f, subcategory = "evergreenhud.category.layout_and_scale")
    var customScale = 1f

    private val appliers: Map<String, (Hud) -> Unit> = linkedMapOf(
        "font" to { h -> h.font = font },
        "textColor" to { h -> h.textPolyColor = textColor },
        "textScale" to { h -> h.textScale = textScale },
        "textWeight" to { h -> h.textWeight = textWeight },
        "caseType" to { h -> h.caseType = caseType },
        "textBold" to { h -> h.textBold = textBold },
        "textItalic" to { h -> h.textItalic = textItalic },
        "textUnderline" to { h -> h.textUnderline = textUnderline },
        "showBackground" to { h ->
            if (h.hasBackground()) {
                h.showBackground = showBackground
            }
        },
        "bgColor" to { h ->
            if (h.hasBackground()) {
                h.bgPolyColor = bgColor
            }
        },
        "bgRadius" to { h -> if (h.hasBackground()) h.bgRadius = bgRadius },
        "showShadow" to { h -> h.showShadow = showShadow },
        "shadowColor" to { h ->
            h.shadowPolyColor = shadowColor
        },
        "shadowOffsetX" to { h -> h.shadowOffsetX = shadowOffsetX },
        "shadowOffsetY" to { h -> h.shadowOffsetY = shadowOffsetY },
        "padTop" to { h -> h.padTop = padTop },
        "padBottom" to { h -> h.padBottom = padBottom },
        "padLeft" to { h -> h.padLeft = padLeft },
        "padRight" to { h -> h.padRight = padRight },
        "useGuiScale" to { h -> h.useGuiScale = useGuiScale },
        "customScale" to { h -> h.customScale = customScale },
    )

    override fun initialize(byConfigManager: Boolean) {
        super.initialize(byConfigManager)
        if (tree == null) return

        addDependency("bgColor", "showBackground")
        addDependency("bgRadius", "showBackground")
        addDependency("shadowColor", "showShadow")
        addDependency("shadowOffsetX", "showShadow")
        addDependency("shadowOffsetY", "showShadow")
        addDependency("customScale", "useGuiScale") {
            if (useGuiScale) Property.Display.DISABLED else Property.Display.SHOWN
        }

        for ((option, apply) in appliers) {
            addCallback(option) { _: Any? ->
                broadcast(apply)
                false
            }
        }
    }

    private fun broadcast(apply: (Hud) -> Unit) = HudStyles.applyToAll(id, apply)
}
