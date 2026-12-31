/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.editor

import org.fcitx.fcitx5.android.ui.main.settings.behavior.utils.LayoutJsonUtils
import org.fcitx.fcitx5.android.ui.main.settings.behavior.utils.LayoutJsonUtils.gridInt

/** Geometry operations for an explicit grid section in the layout editor. */
internal object KeyboardGridOperations {
    data class Cell(val column: Int, val row: Int, val columnSpan: Int, val rowSpan: Int) {
        fun at(anchor: Cell) = copy(column = anchor.column, row = anchor.row)

        fun overlaps(other: Cell) = column < other.column + other.columnSpan && other.column < column + columnSpan &&
            row < other.row + other.rowSpan && other.row < row + rowSpan
    }

    /** Snapshot once per drag. Hovering only checks the two affected rectangles. */
    class Grid(val settings: KeyboardGridSettings, val cells: List<Cell>, val owners: IntArray) {
        fun owner(column: Int, row: Int) = owners[row * settings.columns + column]

        fun dropAt(index: Int, column: Int, row: Int): Cell? {
            val source = cells.getOrNull(index) ?: return null
            if (column !in 0 until settings.columns || row !in 0 until settings.rows) return null
            val target = owner(column, row)
            // A long press anywhere inside the original key must leave it in place.
            if (target == index) return null
            val other = cells.getOrNull(target)
            val moved = if (other == null) source.copy(column = column, row = row) else source.at(other)
            if (!fits(moved, index, target)) return null
            if (other != null) {
                val swapped = other.at(source)
                if (moved.overlaps(swapped) || !fits(swapped, index, target)) return null
            }
            return moved
        }

        private fun fits(cell: Cell, source: Int, target: Int): Boolean {
            if (cell.column + cell.columnSpan > settings.columns || cell.row + cell.rowSpan > settings.rows) return false
            for (y in cell.row until cell.row + cell.rowSpan) {
                for (x in cell.column until cell.column + cell.columnSpan) {
                    val occupied = owner(x, y)
                    if (occupied >= 0 && occupied != source && occupied != target) return false
                }
            }
            return true
        }
    }

    /** Each slot owns a source key index, or -1 for an empty slot. */
    fun owners(keys: List<Map<String, Any?>>): IntArray? = grid(keys)?.owners

    fun grid(keys: List<Map<String, Any?>>): Grid? {
        if (keys.size !in 1..512 || !LayoutJsonUtils.isGridRow(keys)) return null
        val settings = KeyboardGridSettings.from(keys.first()) ?: return null
        val columns = settings.columns
        val rows = settings.rows
        val slots = IntArray(columns * rows) { -1 }
        val cells = keys.mapIndexed { index, key ->
            if (KeyboardGridSettings.from(key)?.rowHeights != settings.rowHeights) return null
            val column = gridInt(key, "column") ?: return null
            val row = gridInt(key, "row") ?: return null
            // isGridRow has already rejected malformed explicit spans.
            val width = gridInt(key, "columnSpan") ?: 1
            val height = gridInt(key, "rowSpan") ?: 1
            if (width !in 1..columns || height !in 1..rows ||
                column !in 0..columns - width || row !in 0..rows - height
            ) return null
            for (y in row until row + height) {
                for (x in column until column + width) {
                    val offset = y * columns + x
                    if (slots[offset] != -1) return null
                    slots[offset] = index
                }
            }
            Cell(column, row, width, height)
        }
        return Grid(settings, cells, slots)
    }

    /** Move to an empty cell or swap anchors. Reject collisions before changing the draft. */
    fun planDrop(
        keys: List<Map<String, Any?>>,
        index: Int,
        column: Int,
        row: Int
    ): List<MutableMap<String, Any?>>? {
        val grid = grid(keys) ?: return null
        val moved = grid.dropAt(index, column, row) ?: return null
        val target = grid.owner(column, row)
        val planned = keys.map { it.toMutableMap() }
        planned[index]["column"] = moved.column
        planned[index]["row"] = moved.row
        if (target >= 0) {
            planned[target]["column"] = keys[index]["column"]
            planned[target]["row"] = keys[index]["row"]
        }
        return planned
    }
}
