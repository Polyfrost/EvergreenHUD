package org.polyfrost.evergreenhud.client.hud.armor

import org.polyfrost.evergreenhud.client.hud.item.HOTBAR_LAST_PIXEL
import org.polyfrost.evergreenhud.client.hud.item.HotbarSeams

private const val EDGE_TOLERANCE = 0.25f

internal fun drawnRect(box: FloatArray, applied: HotbarSeams, border: Float): FloatArray = floatArrayOf(
    box[0] - if (applied.cutLeft) border else 0f,
    box[1] - if (applied.cutTop) border else 0f,
    box[2],
    box[3],
)

internal fun seams(nominalSelf: FloatArray, nominalOthers: List<FloatArray>, px: Float): HotbarSeams {
    val tolerance = EDGE_TOLERANCE * px

    fun covered(col: Int, row: Int): Boolean {
        val cx = nominalSelf[0] + (col + 0.5f) * px
        val cy = nominalSelf[1] + (row + 0.5f) * px
        return nominalOthers.any {
            cx > it[0] - tolerance && cx < it[0] + it[2] + tolerance &&
                cy > it[1] - tolerance && cy < it[1] + it[3] + tolerance
        }
    }

    fun open(col: Int, row: Int): Boolean {
        val dx = when (col) {
            0 -> -1
            HOTBAR_LAST_PIXEL -> 1
            else -> 0
        }
        val dy = when (row) {
            0 -> -1
            HOTBAR_LAST_PIXEL -> 1
            else -> 0
        }
        return when {
            dx != 0 && dy != 0 -> covered(col + dx, row) && covered(col, row + dy) && covered(col + dx, row + dy)
            dy == 0 -> covered(col + dx, row) && covered(col + dx, row - 1) && covered(col + dx, row + 1)
            else -> covered(col, row + dy) && covered(col - 1, row + dy) && covered(col + 1, row + dy)
        }
    }

    fun mask(range: IntRange, isOpen: (Int) -> Boolean): Int =
        range.fold(0) { mask, i -> if (isOpen(i)) mask or (1 shl i) else mask }

    return HotbarSeams(
        openTop = mask(0..HOTBAR_LAST_PIXEL) { open(it, 0) },
        openBottom = mask(0..HOTBAR_LAST_PIXEL) { open(it, HOTBAR_LAST_PIXEL) },
        openLeft = mask(1 until HOTBAR_LAST_PIXEL) { open(0, it) },
        openRight = mask(1 until HOTBAR_LAST_PIXEL) { open(HOTBAR_LAST_PIXEL, it) },
        cutTop = (0..HOTBAR_LAST_PIXEL).all { covered(it, -1) },
        cutBottom = (0..HOTBAR_LAST_PIXEL).all { covered(it, HOTBAR_LAST_PIXEL + 1) },
        cutLeft = (0..HOTBAR_LAST_PIXEL).all { covered(-1, it) },
        cutRight = (0..HOTBAR_LAST_PIXEL).all { covered(HOTBAR_LAST_PIXEL + 1, it) },
    )
}
