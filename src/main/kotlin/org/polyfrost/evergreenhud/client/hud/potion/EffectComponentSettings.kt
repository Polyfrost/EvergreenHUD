package org.polyfrost.evergreenhud.client.hud.potion

import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.copy
import org.polyfrost.oneconfig.api.config.v1.annotations.Color
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.MultiSelectDropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Option
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.RangeNumberList
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import java.lang.reflect.Field
import java.util.Objects

const val OVERRIDDEN_OPTIONS = "overriddenOptions"
const val SEPARATE_FORMATTING = "separateFormatting"
const val EFFECT_PLACEHOLDER = "#effect"

private const val MAX_DURATION_SECONDS = 16_777_216F
private const val MAX_AMPLIFIER = 255F

class EffectComponentSettings : EffectComponentValues {
    @OverrideOptions(
        title = "Overridden Options",
        description = "Options this override changes. Anything not listed falls through to the next matching override, then Global.",
        subcategory = "Overrides",
    )
    var overriddenOptions = emptyArray<String>()

    @Switch(
        title = "evergreenhud.effect_settings.separate_formatting",
        description = "evergreenhud.effect_settings.separate_formatting.description",
        subcategory = "evergreenhud.category.formatting",
    )
    var separateFormatting = false

    @Switch(title = "evergreenhud.effect_settings.icon_enabled", subcategory = "evergreenhud.category.icon")
    override var iconEnabled = true

    @Switch(title = "evergreenhud.effect_settings.icon_blink", subcategory = "evergreenhud.category.icon")
    override var iconBlink = true

    @Slider(title = "evergreenhud.effect_settings.icon_spacing", description = "evergreenhud.effect_settings.icon_spacing.description", subcategory = "evergreenhud.category.icon", min = 0F, max = 10F, step = 1F)
    override var iconSpacing = 3f

    @Switch(title = "evergreenhud.effect_settings.name_enabled", subcategory = "evergreenhud.category.name")
    override var nameEnabled = true

    @Text(title = "evergreenhud.effect_settings.custom_name", description = "evergreenhud.effect_settings.custom_name.description", subcategory = "evergreenhud.category.name")
    override var customName = EFFECT_PLACEHOLDER

    @Switch(title = "evergreenhud.effect_settings.name_blink", subcategory = "evergreenhud.category.name")
    override var nameBlink = true

    @Color(title = "evergreenhud.effect_settings.name_color", subcategory = "evergreenhud.category.name")
    override var nameColor = PolyColor.rgba(255, 255, 255, 255)

    @Switch(title = "evergreenhud.effect_settings.show_amplifier", subcategory = "evergreenhud.category.name")
    override var showAmplifier = true

    @RadioButton(title = "evergreenhud.effect_settings.amplifier_style", options = ["evergreenhud.effect_settings.amplifier_style.option.roman", "evergreenhud.effect_settings.amplifier_style.option.arabic"], subcategory = "evergreenhud.category.name")
    override var amplifierStyle = ROMAN

    @RadioButton(title = "evergreenhud.effect_settings.case_type", options = ["evergreenhud.effect_settings.case_type.option.aa", "evergreenhud.effect_settings.case_type.option.aa_2", "evergreenhud.effect_settings.case_type.option.aa_3"], subcategory = "evergreenhud.category.name")
    override var caseType = 0

    @MultiSelectDropdown(title = "evergreenhud.effect_settings.name_formatting", options = ["evergreenhud.effect_settings.name_formatting.option.bold", "evergreenhud.effect_settings.name_formatting.option.italic", "evergreenhud.effect_settings.name_formatting.option.underline"], subcategory = "evergreenhud.category.name")
    override var nameFormatting = booleanArrayOf(false, false, false)

    @Switch(title = "evergreenhud.effect_settings.duration_enabled", subcategory = "evergreenhud.category.duration")
    override var durationEnabled = true

    @Switch(title = "evergreenhud.effect_settings.duration_blink", subcategory = "evergreenhud.category.duration")
    override var durationBlink = true

    @Color(title = "evergreenhud.effect_settings.duration_color", subcategory = "evergreenhud.category.duration")
    override var durationColor = PolyColor.rgba(255, 255, 255, 255)

    @MultiSelectDropdown(title = "evergreenhud.effect_settings.duration_formatting", options = ["evergreenhud.effect_settings.duration_formatting.option.bold", "evergreenhud.effect_settings.duration_formatting.option.italic", "evergreenhud.effect_settings.duration_formatting.option.underline"], subcategory = "evergreenhud.category.duration")
    override var durationFormatting = booleanArrayOf(false, false, false)

    @Switch(title = "evergreenhud.effect_settings.show_effects", subcategory = "evergreenhud.category.filtering")
    override var showEffects = true

    @MultiSelectDropdown(title = "evergreenhud.effect_settings.ambient_filter", subcategory = "evergreenhud.category.filtering", options = ["evergreenhud.effect_settings.ambient_filter.option.show_all_ambient", "evergreenhud.effect_settings.ambient_filter.option.show_all_nonambient"])
    override var ambientFilter = booleanArrayOf(true, true)

    @MultiSelectDropdown(title = "evergreenhud.effect_settings.category_filter", subcategory = "evergreenhud.category.filtering", options = ["evergreenhud.effect_settings.category_filter.option.show_all_beneficial", "evergreenhud.effect_settings.category_filter.option.show_all_neutral", "evergreenhud.effect_settings.category_filter.option.show_all_harmful"])
    override var categoryFilter = booleanArrayOf(true, true, true)

    @MultiSelectDropdown(title = "evergreenhud.effect_settings.permanent_effects", subcategory = "evergreenhud.category.filtering", options = ["evergreenhud.effect_settings.permanent_effects.option.show_all_permanent", "evergreenhud.effect_settings.permanent_effects.option.show_all_finite"])
    override var permanentEffects = booleanArrayOf(true, true)

    @RangeNumberList(
        title = "evergreenhud.effect_settings.duration_range",
        description = "evergreenhud.effect_settings.duration_range.description",
        subcategory = "evergreenhud.category.filtering",
        min = 0F,
        max = MAX_DURATION_SECONDS,
        reorderable = false,
        addText = "evergreenhud.effect_settings.duration_range.add_text",
    )
    override var durationRange = floatArrayOf()

    @RangeNumberList(
        title = "evergreenhud.effect_settings.amplifier_range",
        description = "evergreenhud.effect_settings.amplifier_range.description",
        subcategory = "evergreenhud.category.filtering",
        min = 0F,
        max = MAX_AMPLIFIER,
        reorderable = false,
        addText = "evergreenhud.effect_settings.amplifier_range.add_text",
    )
    override var amplifierRange = floatArrayOf()

    @Slider(title = "evergreenhud.effect_settings.blink_threshold", subcategory = "evergreenhud.category.blinking", min = 0F, max = 60F, step = 1F)
    override var blinkThreshold = 10f

    fun copyFrom(other: EffectComponentSettings) {
        overriddenOptions = other.overriddenOptions.copyOf()
        separateFormatting = other.separateFormatting
        for (field in LEAF_FIELDS) copyField(field, other)
    }

    fun copyField(name: String, from: EffectComponentSettings) {
        val field = fieldsByName[name] ?: return
        field.set(this, when (val value = field.get(from)) {
            is BooleanArray -> value.copyOf()
            is FloatArray -> value.copyOf()
            is PolyColor -> value.copy()
            else -> value
        })
    }

    fun matches(name: String, other: EffectComponentSettings): Boolean {
        val field = fieldsByName[name] ?: return true
        return Objects.deepEquals(field.get(this), field.get(other))
    }

    fun isDefault(): Boolean = overriddenOptions.isEmpty() && separateFormatting == DEFAULTS.separateFormatting && LEAF_FIELDS.all { matches(it, DEFAULTS) }

    companion object {
        val DEFAULTS = EffectComponentSettings()

        private val fieldsByName: Map<String, Field> by lazy {
            EffectComponentSettings::class.java.declaredFields
                .filter { field ->
                    field.name != OVERRIDDEN_OPTIONS && field.name != SEPARATE_FORMATTING && field.declaredAnnotations.any { ann ->
                        ann.annotationClass.java.isAnnotationPresent(Option::class.java)
                    }
                }
                .onEach { it.isAccessible = true }
                .associateBy { it.name }
        }

        val LEAF_FIELDS: List<String> by lazy { fieldsByName.keys.toList() }

        val FORMATTING_FIELDS = setOf("nameFormatting", "durationFormatting")

        val COLOR_FIELDS = setOf("nameColor", "durationColor")
    }
}
