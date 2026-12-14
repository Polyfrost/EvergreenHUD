@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client.config

import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.hud.v1.Font
import org.polyfrost.oneconfig.api.hud.v1.HudStyles
import org.polyfrost.oneconfig.api.hud.v1.Weight
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi

object GlobalConfig : Config(
    "evergreenhud.json",
    "assets/evergreenhud/evergreenhud.svg",
    "EvergreenHUD",
    Category.HUD,
) {

    @Dropdown(title = "Font", subcategory = "Text")
    var font = Font.Minecraft

    @Color(title = "Text Color", subcategory = "Text")
    var textColor = PolyColor(0xFFFFFFFF.toInt())

    @Slider(title = "Text Scale", min = 0.5f, max = 4f, step = 0.1f, subcategory = "Text")
    var textScale = 1f

    @Dropdown(title = "Weight", subcategory = "Text")
    var textWeight = Weight.Regular

    @Dropdown(title = "Case", options = ["Normal", "UPPERCASE", "lowercase"], subcategory = "Text")
    var caseType = 0

    @Switch(title = "Bold", subcategory = "Text")
    var textBold = false

    @Switch(title = "Italic", subcategory = "Text")
    var textItalic = false

    @Switch(title = "Underline", subcategory = "Text")
    var textUnderline = false

    @Switch(title = "Show Background", subcategory = "Background")
    var showBackground = true

    @Color(title = "Background Color", subcategory = "Background")
    var bgColor = PolyColor(0x80000000.toInt())

    @Slider(title = "Corner Radius", min = 0f, max = 20f, step = 1f, subcategory = "Background")
    var bgRadius = 4f

    @Switch(title = "Show Shadow", subcategory = "Shadow")
    var showShadow = false

    @Color(title = "Shadow Color", subcategory = "Shadow")
    var shadowColor = PolyColor(0x40000000)

    @Slider(title = "Shadow Offset X", min = -10f, max = 10f, step = 0.5f, subcategory = "Shadow")
    var shadowOffsetX = 2f

    @Slider(title = "Shadow Offset Y", min = -10f, max = 10f, step = 0.5f, subcategory = "Shadow")
    var shadowOffsetY = 2f

    @Slider(title = "Padding Top", min = 0f, max = 32f, step = 1f, subcategory = "Layout & Scale")
    var padTop = 4f

    @Slider(title = "Padding Bottom", min = 0f, max = 32f, step = 1f, subcategory = "Layout & Scale")
    var padBottom = 4f

    @Slider(title = "Padding Left", min = 0f, max = 32f, step = 1f, subcategory = "Layout & Scale")
    var padLeft = 4f

    @Slider(title = "Padding Right", min = 0f, max = 32f, step = 1f, subcategory = "Layout & Scale")
    var padRight = 4f

    @Switch(
        title = "Use GUI Scale",
        description = "Scale HUDs with Minecraft's GUI scale. Turn this off to use a custom scale.",
        subcategory = "Layout & Scale",
    )
    var useGuiScale = true

    @Slider(title = "Custom Scale", min = 0.5f, max = 4f, step = 0.05f, subcategory = "Layout & Scale")
    var customScale = 1f

    private val styleOptions = listOf(
        "font", "textColor", "textScale", "textWeight", "caseType", "textBold", "textItalic", "textUnderline",
        "showBackground", "bgColor", "bgRadius", "showShadow", "shadowColor", "shadowOffsetX", "shadowOffsetY",
        "padTop", "padBottom", "padLeft", "padRight", "useGuiScale", "customScale",
    )

    override fun initialize(byConfigManager: Boolean) {
        super.initialize(byConfigManager)
        if (tree == null) return

        addDependency("bgColor", "showBackground")
        addDependency("bgRadius", "showBackground")
        addDependency("shadowColor", "showShadow")
        addDependency("shadowOffsetX", "showShadow")
        addDependency("shadowOffsetY", "showShadow")
        addDependency("customScale", "Use GUI Scale") {
            if (useGuiScale) Property.Display.DISABLED else Property.Display.SHOWN
        }

        for (option in styleOptions) {
            addCallback(option) { _: Any? ->
                pushDefaults()
                false
            }
        }
    }

    override fun onInitialized(tree: Tree) {
        super.onInitialized(tree)
        pushDefaults()
    }

    private fun pushDefaults() = HudStyles.setDefault(id, toHudStyle())

    private fun toHudStyle() = HudStyles.getDefault(id).copy(
        font = font,
        textColor = textColor,
        textScale = textScale,
        textWeight = textWeight,
        caseType = caseType,
        textBold = textBold,
        textItalic = textItalic,
        textUnderline = textUnderline,
        background = showBackground,
        backgroundColor = bgColor,
        radius = bgRadius,
        shadow = showShadow,
        shadowColor = shadowColor,
        shadowOffsetX = shadowOffsetX,
        shadowOffsetY = shadowOffsetY,
        paddingTop = padTop,
        paddingBottom = padBottom,
        paddingLeft = padLeft,
        paddingRight = padRight,
        useGuiScale = useGuiScale,
        scale = customScale,
    )
}
