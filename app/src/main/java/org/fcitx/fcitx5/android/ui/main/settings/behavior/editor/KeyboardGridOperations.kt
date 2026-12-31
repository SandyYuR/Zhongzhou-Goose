/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.editor

import org.fcitx.fcitx5.android.ui.main.settings.behavior.utils.LayoutJsonUtils
import org.fcitx.fcitx5.android.ui.main.settings.behavior.utils.LayoutJsonUtils.gridInt

/** Geometry operations for an explicit grid section in the layout editor. */
internal object KeyboardGridOperations {
    /** Each slot owns a source key index, or -1 for an empty slot. */
    fun owners(keys: List<Map<String, Any?>>): IntArray? {
        if (keys.size !in 1..512 || !LayoutJsonUtils.isGridRow(keys)) return null
        val settings = KeyboardGridSettings.from(keys.first()) ?: return null
        val columns = settings.columns
        val rows = settings.rows
        val slots = IntArray(columns * rows) { -1 }
        keys.forEachIndexed { index, key ->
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
        }
        return slots
    }

    /** Move to an empty cell or swap anchors. Reject collisions before changing the draft. */
    fun planDrop(
        keys: List<Map<String, Any?>>,
        index: Int,
        column: Int,
        row: Int
    ): List<MutableMap<String, Any?>>? {
        val source = keys.getOrNull(index) ?: return null
        val settings = KeyboardGridSettings.from(source) ?: return null
        if (column !in 0 until settings.columns || row !in 0 until settings.rows) return null
        val target = owners(keys)?.get(row * settings.columns + column) ?: return null
        val planned = keys.map { it.toMutableMap() }
        if (target >= 0 && target != index) {
            planned[index]["column"] = keys[target]["column"]
            planned[index]["row"] = keys[target]["row"]
            planned[target]["column"] = source["column"]
            planned[target]["row"] = source["row"]
        } else {
            planned[index]["column"] = column
            planned[index]["row"] = row
        }
        return planned.takeIf { owners(it) != null }
    }
}
