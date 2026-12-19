package org.polyfrost.evergreenhud.client.hud.keystrokes

class PlacedKey(val key: GridKey, val x: Float, val y: Float, val w: Float, val h: Float)

class GridLayout(val w: Float, val h: Float, val keys: List<PlacedKey>)

/**
 * Places [rows] as key rectangles, snapping every size and position through [q].
 *
 * Fill keys absorb the slack in their row, otherwise the row is aligned within the grid, and keys shrink evenly when their row can't hold them.
 *
 * A positive [fixedW] is the width the whole grid fills, and [minW] only stops the grid from being narrower.
 */
fun layoutGrid(
    rows: List<GridRow>,
    padX: Float,
    padY: Float,
    gap: Float,
    q: (Float) -> Float,
    fixedW: Float = 0f,
    minW: Float = 0f,
): GridLayout {
    val active = rows.filter { it.keys.isNotEmpty() }
    if (active.isEmpty()) return GridLayout(0f, 0f, emptyList())

    val widths = active.map { row -> FloatArray(row.keys.size) { q(row.keys[it].width + padX) } }
    val rowWidths = FloatArray(active.size)
    val heights = FloatArray(active.size)
    var width = 0f
    var height = 0f
    active.forEachIndexed { i, row ->
        val gaps = gap * (row.keys.size - 1)
        val keysW = widths[i].sum()
        var limit = if (row.static) q(row.width) else Float.MAX_VALUE
        if (fixedW > 0f) limit = minOf(limit, fixedW)
        if (gaps + keysW > limit) {
            val factor = ((limit - gaps) / keysW).coerceAtLeast(0f)
            for (k in widths[i].indices) widths[i][k] = q(widths[i][k] * factor)
        }
        rowWidths[i] = if (row.static) minOf(limit, q(row.width)) else gaps + widths[i].sum()
        heights[i] = row.keys.maxOf { q(it.height + padY) }
        width = maxOf(width, rowWidths[i])
        height += heights[i]
    }
    width = if (fixedW > 0f) fixedW else maxOf(width, minW)
    height += gap * (active.size - 1)

    val placed = ArrayList<PlacedKey>()
    var y = 0f
    active.forEachIndexed { i, row ->
        val inner = if (row.static) rowWidths[i] else width
        val extra = (inner - widths[i].sum() - gap * (row.keys.size - 1)).coerceAtLeast(0f)
        val fillCount = row.keys.count { it.fill }
        val slack = width - inner
        val blockX = when (row.align) {
            RowAlign.LEFT -> 0f
            RowAlign.CENTER -> q(slack / 2f)
            RowAlign.RIGHT -> slack
        }
        var x = blockX + if (fillCount > 0) 0f else when (row.align) {
            RowAlign.LEFT -> 0f
            RowAlign.CENTER -> q(extra / 2f)
            RowAlign.RIGHT -> extra
        }
        var fillIdx = 0
        row.keys.forEachIndexed { k, key ->
            var w = widths[i][k]
            val h = q(key.height + padY)
            if (key.fill && fillCount > 0) {
                w += q(extra * (fillIdx + 1) / fillCount) - q(extra * fillIdx / fillCount)
                fillIdx++
            }
            placed += PlacedKey(key, x, y + q((heights[i] - h) / 2f), w, h)
            x += w + gap
        }
        y += heights[i] + gap
    }
    return GridLayout(width, height, placed)
}
