package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_BENEFICIAL
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_HARMFUL
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_NEUTRAL
import org.polyfrost.evergreenhud.client.hud.potion.EffectFacts
import org.polyfrost.evergreenhud.client.hud.potion.SortKey
import org.polyfrost.evergreenhud.client.hud.potion.SortRule
import org.polyfrost.evergreenhud.client.hud.potion.SortRulesModel
import org.polyfrost.evergreenhud.client.hud.potion.SortSubject

class SortRulesMigrationTest {
    private val ids = mapOf("Speed" to "minecraft:speed", "Strength" to "minecraft:strength")

    private fun migrate(vararg old: String) = SortRulesModel.migrate(arrayOf(*old), ids::get)

    private fun summary(rules: List<SortRule>) = rules.map { Triple(it.key, it.flipped, it.values) }

    @Test
    fun consecutiveCategoriesMergeIntoOneListRule() {
        val rules = migrate("Beneficial Effects", "Harmful Effects")

        assertEquals(listOf(Triple(SortKey.CATEGORY, false, listOf(CATEGORY_BENEFICIAL, CATEGORY_HARMFUL))), summary(rules))
    }

    @Test
    fun consecutiveEffectTitlesMergeIntoOneListRule() {
        val rules = migrate("Speed", "Strength", "Unknown effect")

        assertEquals(listOf(Triple(SortKey.EFFECTS, false, listOf("minecraft:speed", "minecraft:strength"))), summary(rules))
    }

    @Test
    fun anotherRuleBetweenEntriesStartsANewListRule() {
        val rules = migrate("Beneficial Effects", "Name", "Harmful Effects")

        assertEquals(
            listOf(
                Triple(SortKey.CATEGORY, false, listOf(CATEGORY_BENEFICIAL)),
                Triple(SortKey.NAME, false, emptyList<String>()),
                Triple(SortKey.CATEGORY, false, listOf(CATEGORY_HARMFUL)),
            ),
            summary(rules),
        )
    }

    @Test
    fun ambientSortsNonAmbientEffectsFirstLikeTheOldList() {
        val effects = listOf(
            effect("ambient", CATEGORY_BENEFICIAL, amplifier = 0, ambient = true),
            effect("plain", CATEGORY_BENEFICIAL, amplifier = 0),
        )

        assertEquals(listOf("plain", "ambient"), sorted(migrate("Ambient Effects"), effects).map { it.name })
    }

    @Test
    fun migratedListOrdersEffectsLikeTheOldOne() {
        val rules = migrate("Beneficial Effects", "Harmful Effects", "Amplifier")
        val effects = listOf(
            effect("a", CATEGORY_NEUTRAL, amplifier = 0),
            effect("b", CATEGORY_HARMFUL, amplifier = 2),
            effect("c", CATEGORY_BENEFICIAL, amplifier = 1),
            effect("d", CATEGORY_BENEFICIAL, amplifier = 3),
            effect("e", CATEGORY_HARMFUL, amplifier = 0),
        )

        assertEquals(listOf("d", "c", "b", "e", "a"), sorted(rules, effects).map { it.name })
    }

    private fun sorted(rules: List<SortRule>, effects: List<SortSubject>) = SortRulesModel().apply { replace(rules) }.sort(effects) { it }

    private fun effect(name: String, category: String, amplifier: Int, ambient: Boolean = false) =
        SortSubject(EffectFacts("minecraft:$name", category, ambient, amplifier = amplifier), name, duration = 100, amplifier = amplifier)
}
