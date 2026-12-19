package org.polyfrost.evergreenhud.client.hud.keystrokes

import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind

const val MODE_NORMAL = 0
const val MODE_CUSTOM = 1

const val ROW_MOVEMENT = "Movement"
const val ROW_SPACEBAR = "Spacebar"
const val ROW_MOUSE = "Mouse"
const val ROW_SPRINT = "Sprint"
const val ROW_SNEAK = "Sneak"

private const val SPACEBAR_FALLBACK_HEIGHT = 11f

/** Turns the mode, row checklist and single-key settings into grid rows. */
object LegacyLayout {
    fun rows(
        mode: Int,
        rows: Array<String>,
        bind: OneConfigKeybind,
        label: String,
        width: Float,
        height: Float,
        cpsMode: Int,
        spaceH: Float = SPACEBAR_FALLBACK_HEIGHT,
    ): List<GridRow> {
        if (mode == MODE_CUSTOM) {
            val key = GridKey.of(KeyPreset.CUSTOM, width = width, height = height)
            key.bind = bind.copied()
            key.label = label
            return listOf(GridRow(listOf(key)))
        }
        return rows.flatMap { name ->
            when (name) {
                ROW_MOVEMENT -> movement()
                ROW_SPACEBAR -> listOf(single(GridKey.of(KeyPreset.JUMP, fill = true, bar = true, height = spaceH)))
                ROW_MOUSE -> listOf(GridRow(listOf(
                    GridKey.of(KeyPreset.ATTACK, fill = true, cps = cpsMode),
                    GridKey.of(KeyPreset.USE, fill = true, cps = cpsMode),
                )))
                ROW_SPRINT -> listOf(single(GridKey.of(KeyPreset.SPRINT, fill = true)))
                ROW_SNEAK -> listOf(single(GridKey.of(KeyPreset.SNEAK, fill = true)))
                else -> emptyList()
            }
        }
    }

    private fun single(key: GridKey) = GridRow(listOf(key))

    private fun movement() = listOf(
        GridRow(listOf(GridKey.of(KeyPreset.EMPTY, fill = true), GridKey.of(KeyPreset.FORWARD), GridKey.of(KeyPreset.EMPTY, fill = true))),
        GridRow(listOf(
            GridKey.of(KeyPreset.LEFT, fill = true),
            GridKey.of(KeyPreset.BACK, fill = true),
            GridKey.of(KeyPreset.RIGHT, fill = true),
        )),
    )
}
