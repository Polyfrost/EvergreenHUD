package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.client.utils.shaders.ShaderMod
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import kotlin.time.Duration.Companion.seconds

private const val ZIP = ".zip"
private const val PREVIEW_MOD = "Iris"
private const val PREVIEW_PACK = "Evergreen Shaders v2.1"

class ShaderHud : CachedTextHud(
    id = "shaders.json",
    title = "Shaders",
    category = Category.INFO,
    prefix = "Shaders: ",
) {
    @Text(title = "evergreenhud.shader.no_shaders_text", description = "evergreenhud.shader.no_shaders_text.description")
    var noShadersText = "None"

    @Switch(title = "evergreenhud.shader.hide_when_disabled", description = "evergreenhud.shader.hide_when_disabled.description")
    var hideWhenDisabled = false

    @Switch(title = "evergreenhud.shader.hide_extension", description = "evergreenhud.shader.hide_extension.description")
    var hideExtension = true

    @Switch(title = "evergreenhud.shader.show_shader_mod", description = "evergreenhud.shader.show_shader_mod.description")
    var showShaderMod = false

    override val defaultText: String by ::noShadersText

    private var hasPack = false

    override fun setup() {
        super.setup()

        if (isReal) {
            updateWhenChanged("noShadersText")
            updateWhenChanged("hideWhenDisabled")
            updateWhenChanged("hideExtension")
            updateWhenChanged("showShaderMod")
        }
    }

    override fun getText(): String {
        if (!isReal) {
            hasPack = true
            return if (showShaderMod) "$PREVIEW_MOD: $PREVIEW_PACK" else PREVIEW_PACK
        }
        val mod = ShaderMod.active
        val pack = mod?.packName()

        hasPack = pack != null
        if (mod == null || pack == null) return defaultText

        val name = if (hideExtension && pack.endsWith(ZIP, ignoreCase = true)) pack.dropLast(ZIP.length) else pack
        return if (showShaderMod) "${mod.displayName}: $name" else name
    }

    override fun updateFrequency(): Long = 1.seconds.inWholeNanoseconds

    override fun showsLive(): Boolean = !hideWhenDisabled || hasPack
}
