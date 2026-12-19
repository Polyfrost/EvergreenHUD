package org.polyfrost.evergreenhud.test

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.evergreenhud.client.hud.potion.AMBIENT
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_BENEFICIAL
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_HARMFUL
import org.polyfrost.evergreenhud.client.hud.potion.CATEGORY_NEUTRAL
import org.polyfrost.evergreenhud.client.hud.potion.EffectCatalog
import org.polyfrost.evergreenhud.client.hud.potion.EffectComponentSettings
import org.polyfrost.evergreenhud.client.hud.potion.FilterMigration
import org.polyfrost.evergreenhud.client.hud.potion.OverrideCondition
import org.polyfrost.evergreenhud.client.hud.potion.OverrideCondition.Type
import org.polyfrost.evergreenhud.client.hud.potion.OverrideGroup
import org.polyfrost.evergreenhud.client.hud.potion.OverrideRule
import org.polyfrost.evergreenhud.client.hud.potion.PERMANENT

class FilterMigrationTest {
    private fun entry(path: String, category: String) = EffectCatalog.Entry("minecraft:$path", path, path, category)

    private val catalog = listOf(
        entry("speed", CATEGORY_BENEFICIAL),
        entry("glowing", CATEGORY_NEUTRAL),
        entry("poison", CATEGORY_HARMFUL),
        entry("weakness", CATEGORY_HARMFUL),
        entry("hunger", CATEGORY_HARMFUL),
    )

    private val catalogWithoutNeutral = listOf(
        entry("speed", CATEGORY_BENEFICIAL),
        entry("poison", CATEGORY_HARMFUL),
        entry("weakness", CATEGORY_HARMFUL),
    )

    private fun groupFor(name: String, effect: String, vararg overridden: String, configure: EffectComponentSettings.() -> Unit) = OverrideGroup(
        name = name,
        rules = listOf(OverrideRule(listOf(OverrideCondition(Type.EFFECT, listOf("minecraft:$effect"))))),
        settings = EffectComponentSettings().apply {
            overriddenOptions = arrayOf(*overridden)
            configure()
        },
    )

    private fun visibleBefore(groups: List<OverrideGroup>, global: EffectComponentSettings, catalog: List<EffectCatalog.Entry>) =
        FilterMigration.factSpace(catalog).map { FilterMigration.legacyVisible(it, groups, global) }

    private fun visibleAfter(groups: List<OverrideGroup>, global: EffectComponentSettings, catalog: List<EffectCatalog.Entry>) =
        FilterMigration.factSpace(catalog).map { FilterMigration.visible(it, groups, global) }

    private fun conditionsOf(group: OverrideGroup) = group.rules.map { rule -> rule.conditions.map { it.type to it.values } }

    private fun assertHidesWhatFiltersHid(
        groups: List<OverrideGroup>,
        global: EffectComponentSettings,
        catalog: List<EffectCatalog.Entry>,
    ): List<OverrideGroup> {
        val before = visibleBefore(groups, global, catalog)
        val migrated = FilterMigration.run(groups, global, catalog)
        assertEquals(before, visibleAfter(migrated, global, catalog))
        return migrated
    }

    @Test
    fun untickedGlobalBoxBecomesOneReadableHideGroup() {
        val global = EffectComponentSettings().apply { ambientFilter = booleanArrayOf(false, true) }

        val migrated = assertHidesWhatFiltersHid(emptyList(), global, catalog)

        assertEquals(listOf("Hide ambient effects"), migrated.map { it.name })
        assertEquals(listOf(listOf(Type.AMBIENT to listOf(AMBIENT))), conditionsOf(migrated.single()))
        assertArrayEquals(booleanArrayOf(true, true), global.ambientFilter)
    }

    @Test
    fun tickedBoxesAddNoGroups() {
        assertEquals(emptyList<OverrideGroup>(), assertHidesWhatFiltersHid(emptyList(), EffectComponentSettings(), catalog))
    }

    @Test
    fun groupOverridingAFilterGetsItsOwnHideGroup() {
        val speed = groupFor("Speed", "speed", "ambientFilter") { ambientFilter = booleanArrayOf(false, true) }

        val migrated = assertHidesWhatFiltersHid(listOf(speed), EffectComponentSettings(), catalog)

        assertEquals(listOf("Speed: hide ambient effects"), migrated.map { it.name })
        assertEquals(
            listOf(listOf(Type.EFFECT to listOf("minecraft:speed"), Type.AMBIENT to listOf(AMBIENT))),
            conditionsOf(migrated.single()),
        )
    }

    @Test
    fun effectsShieldedByAnEarlierGroupGetOneExactGroup() {
        val global = EffectComponentSettings().apply { permanentEffects = booleanArrayOf(false, true) }
        val speed = groupFor("Speed", "speed", "permanentEffects") { permanentEffects = booleanArrayOf(true, true) }

        val migrated = assertHidesWhatFiltersHid(listOf(speed), global, catalog)

        assertEquals(listOf("Hidden by old filters"), migrated.map { it.name })
        assertEquals(
            listOf(listOf(Type.CATEGORY to listOf(CATEGORY_NEUTRAL, CATEGORY_HARMFUL), Type.DURATION to listOf(PERMANENT))),
            conditionsOf(migrated.single()),
        )
    }

    @Test
    fun mostOfACategoryIsDescribedAsTheCategoryMinusItsExceptions() {
        val global = EffectComponentSettings().apply { categoryFilter = booleanArrayOf(true, true, false) }
        val poison = groupFor("Poison", "poison", "categoryFilter") { categoryFilter = booleanArrayOf(true, true, true) }

        val migrated = assertHidesWhatFiltersHid(listOf(poison), global, catalog)

        assertEquals(listOf("Hidden by old filters"), migrated.map { it.name })
        val conditions = migrated.single().rules.single().conditions
        assertEquals(listOf(Type.CATEGORY, Type.EFFECT), conditions.map { it.type })
        assertEquals(listOf(CATEGORY_HARMFUL), conditions[0].values)
        assertEquals(listOf("minecraft:poison"), conditions[1].values)
        assertTrue(conditions[1].negated)
    }

    @Test
    fun halfOfACategoryIsNamedByEffect() {
        val global = EffectComponentSettings().apply { categoryFilter = booleanArrayOf(true, true, false) }
        val poison = groupFor("Poison", "poison", "categoryFilter") { categoryFilter = booleanArrayOf(true, true, true) }

        val migrated = assertHidesWhatFiltersHid(listOf(poison), global, catalogWithoutNeutral)

        assertEquals(listOf(listOf(Type.EFFECT to listOf("minecraft:weakness"))), conditionsOf(migrated.single()))
    }

    @Test
    fun categoryMissingFromTheCatalogIsNeverNamed() {
        val global = EffectComponentSettings().apply { categoryFilter = booleanArrayOf(true, false, false) }

        val migrated = assertHidesWhatFiltersHid(emptyList(), global, catalogWithoutNeutral)

        assertEquals(listOf(listOf(Type.CATEGORY to listOf(CATEGORY_HARMFUL))), conditionsOf(migrated.single()))
    }

    @Test
    fun unTickingOnlyAMissingCategoryAddsNoGroups() {
        val global = EffectComponentSettings().apply { categoryFilter = booleanArrayOf(true, false, true) }

        assertEquals(emptyList<OverrideGroup>(), assertHidesWhatFiltersHid(emptyList(), global, catalogWithoutNeutral))
    }

    @Test
    fun unTickingEveryPresentCategoryHidesEverything() {
        val global = EffectComponentSettings().apply { categoryFilter = booleanArrayOf(false, true, false) }

        val migrated = assertHidesWhatFiltersHid(emptyList(), global, catalogWithoutNeutral)

        assertTrue(visibleAfter(migrated, global, catalogWithoutNeutral).none { it })
    }
}
