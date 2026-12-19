package app.kompakt.apps.ui

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The grid's measurements for a page [width] × [height] dp, all in dp (names in sp at a text size of 1).
 * Nothing here depends on the apps, so the grid keeps one shape however many there are: each app stays where the
 * hand expects it.
 */
data class GridSpec(
    val columns: Int,
    val rows: Int,
    /** Across one column, and down one row. */
    val cellWidth: Float,
    val rowHeight: Float,
    /** The icon's tile, edge to edge. */
    val tile: Float,
    /** The name's size in sp, or 0 with names off. */
    val nameSize: Float,
    /** White between the tile and its name's line, or 0 with names off. */
    val nameGap: Float = 0f,
) {
    val perPage get() = columns * rows
    fun pages(apps: Int) = maxOf(1, (apps + perPage - 1) / perPage)
}

/** Room each side of the grid. */
const val GRID_SIDE = 6f

/**
 * How far under its tile a name's capitals sit, as a share of the tile: Mudita's app screen leaves 15 dp under a
 * 68 dp tile (20 px under 90, measured from App Layout's Preview on the phone).
 */
const val NAME_UNDER = 0.22f

/** The smallest tile a fixed number of rows may shrink the icons to: still well over Android's 48 dp to touch with the name. */
const val MIN_TILE = 40f

/**
 * [columns] across a [width] × [height] page. Tiles are about two thirds of a column (Mudita's own app screen: 80 dp
 * tiles 106 dp apart), a little bigger without names; names shrink with the columns, from the app screen's 18 sp.
 * As many rows as fit with room between them, then the rows share what's left, so the grid fills the page.
 * [fontScale] is the phone's text size, which makes names taller.
 */
fun gridSpec(width: Float, height: Float, columns: Int, names: Boolean, fontScale: Float = 1f, rows: Int? = null): GridSpec {
    val cell = (width - 2 * GRID_SIDE) / columns
    val wide = minOf(cell * (if (names) 0.62f else 0.72f), 84f).roundToInt().toFloat()
    val nameSize = if (!names) 0f else when (columns) { 3 -> 18f; 4 -> 15f; 5 -> 13f; else -> 11.5f }
    // Lato's line is about 1.22 of its size; 4 dp between tile and name.
    val name = if (names) 4f + nameSize * fontScale * 1.22f else 0f
    // At least this much white between one row and the next.
    val gap = when (columns) { 3 -> 20f; 4 -> 16f; 5 -> 12f; else -> 10f }
    val fill = maxOf(1, floor(height / (wide + name + gap)).toInt())
    // A number of rows chosen in Settings, as many as still leave a tile of [MIN_TILE]; more rows than fill the page
    // make the tiles smaller, fewer leave more white between the rows.
    val count = rows?.coerceIn(1, maxRows(width, height, columns, names, fontScale)) ?: fill
    val rowHeight = height / count
    // Up to as many rows as fill the page the tile is the column's; past that it shrinks to fit the row.
    val tile = if (count <= fill) wide else minOf(wide, floor(rowHeight - name - gap)).coerceAtLeast(minOf(MIN_TILE, wide))
    // The name sits under its tile as Mudita's does, where the row can spare it: a line of Lato has about 0.27 of its
    // size above its capitals already, and the rows keep the white between them that they were counted with. The
    // number of rows never depends on this, so no app changes its place.
    val line = nameSize * fontScale
    val nameGap = if (!names) 0f else minOf(tile * NAME_UNDER - line * 0.27f, rowHeight - tile - line * 1.22f - gap).coerceAtLeast(4f)
    return GridSpec(columns, count, cell, rowHeight, tile, nameSize, nameGap)
}

/** The most rows [gridSpec] allows across [columns]: as many as fill the page, or more while a tile stays [MIN_TILE]. */
fun maxRows(width: Float, height: Float, columns: Int, names: Boolean, fontScale: Float = 1f): Int {
    val auto = gridSpec(width, height, columns, names, fontScale)
    val fill = auto.rows
    val name = if (auto.nameSize > 0f) 4f + auto.nameSize * fontScale * 1.22f else 0f
    // Six across with names already has tiles under [MIN_TILE]: there the rows may not make them smaller still.
    val gap = when (columns) { 3 -> 20f; 4 -> 16f; 5 -> 12f; else -> 10f }
    var n = fill
    while (height / (n + 1) - name - gap >= minOf(MIN_TILE, auto.tile)) n++
    return n
}
