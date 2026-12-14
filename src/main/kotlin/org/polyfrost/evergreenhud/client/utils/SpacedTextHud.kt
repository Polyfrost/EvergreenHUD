package org.polyfrost.evergreenhud.client.utils

import org.polyfrost.oneconfig.api.config.v1.Properties.ktProperty
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.hud.v1.TextHud
import java.util.function.Supplier

abstract class SpacedTextHud(
    id: String,
    title: String,
    category: Category,
    prefix: String,
    suffix: String = "",
) : TextHud(id, title, category, prefix, suffix) {

    private val defaultPrefix = prefix
    private val defaultSuffix = suffix

    private var spacingMigrated = false

    protected open val legacySuffixes: Map<String, String> get() = emptyMap()

    override fun addToSerialized(tree: Tree) {
        super.addToSerialized(tree)
        tree.set(
            "spacingMigrated",
            ktProperty(this::spacingMigrated)
                .addDisplayCondition(Supplier { Property.Display.HIDDEN })
        )
    }

    override fun setup() {
        super.setup()
        if (isReal) migrateSpacing()
    }

    private fun migrateSpacing() {
        if (spacingMigrated) return
        spacingMigrated = true

        var changed = false

        if (defaultPrefix.endsWith(' ') && prefix == defaultPrefix.dropLast(1)) {
            prefix = defaultPrefix
            changed = true
        }

        val suffixes = buildMap {
            if (defaultSuffix.startsWith(' ')) put(defaultSuffix.substring(1), defaultSuffix)
            putAll(legacySuffixes)
        }
        suffixes[suffix]?.let {
            suffix = it
            changed = true
        }

        save()
        if (changed) updateAndRecalculate()
    }

    /**
     * Links the `formatPreset` dropdown to the `formatString` text field, which stays the saved source of truth.
     * [formats] lines up with the dropdown options, whose extra last option is Custom and shows the text field.
     * A saved string that matches no preset lands on Custom.
     */
    protected fun linkFormatPresets(vararg formats: String) {
        val preset = getProperty("formatPreset")
        val format = getProperty("formatString")
        val custom = formats.size
        var current = formats.indexOf(format.getAs<String>()).takeIf { it >= 0 } ?: custom
        var lastCustom: String? = null
        preset.setAsSilently(current)
        addCallback("formatPreset") { i: Int ->
            if (current == custom) lastCustom = format.getAs<String>()
            if (i < custom) format.setAs(formats[i]) else lastCustom?.let { format.setAs(it) }
            current = i
            false
        }
        hideIf("formatString") { preset.getAs<Int>() != custom }
    }
}
