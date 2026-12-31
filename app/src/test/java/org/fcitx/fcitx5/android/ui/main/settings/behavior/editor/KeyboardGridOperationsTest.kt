/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyboardGridOperationsTest {
    private fun key(column: Int, row: Int = 0, columnSpan: Int = 1, rowSpan: Int = 1) = mutableMapOf<String, Any?>(
        "type" to "MacroKey", "gridColumns" to 4, "gridRows" to 3,
        "gridRowHeights" to listOf(1f, 2f, 1f), "column" to column, "row" to row,
        "columnSpan" to columnSpan, "rowSpan" to rowSpan
    )

    @Test fun ownersKeepSpansInRowMajorGridAndRejectOverlapsOrBadNumbers() {
        val keys = listOf(key(0, rowSpan = 2), key(1, columnSpan = 2))
        assertEquals(0, KeyboardGridOperations.owners(keys)!![0])
        assertEquals(0, KeyboardGridOperations.owners(keys)!![4])
        assertEquals(1, KeyboardGridOperations.owners(keys)!![1])
        assertEquals(-1, KeyboardGridOperations.owners(keys)!![3])
        assertNull(KeyboardGridOperations.owners(listOf(key(0), key(0))))
        assertNull(KeyboardGridOperations.owners(listOf(key(0).apply { put("column", Long.MAX_VALUE) })))
    }

    @Test fun dropSwapsKeysMovesToEmptySpaceAndLeavesInvalidInputsUntouched() {
        val original = listOf(key(0, rowSpan = 2), key(1, columnSpan = 2))
        val moved = KeyboardGridOperations.planDrop(original, 0, 3, 1)!!
        assertEquals(3, moved[0]["column"])
        assertEquals(1, moved[0]["row"])
        assertEquals(0, original[0]["column"])
        val sameSpan = listOf(key(0), key(1))
        val swapped = KeyboardGridOperations.planDrop(sameSpan, 0, 1, 0)!!
        assertEquals(1, swapped[0]["column"])
        assertEquals(0, swapped[1]["column"])
        assertNull(KeyboardGridOperations.planDrop(original, 0, 3, 2))
        assertNull(KeyboardGridOperations.planDrop(original, 0, 1, 0))
        assertNull(KeyboardGridOperations.planDrop(original, 1, -1, 0))
        assertEquals(0, original[0]["column"])
        assertEquals(1, original[1]["column"])
    }

    @Test fun dragUsesTheEntireSourceAndTargetAndChecksBothSwappedRectangles() {
        val original = listOf(key(0, rowSpan = 2), key(2, columnSpan = 2), key(3, 1))
        val grid = requireNotNull(KeyboardGridOperations.grid(original))
        assertNull(grid.dropAt(0, 0, 1)) // Second cell of the source.
        assertEquals(KeyboardGridOperations.Cell(2, 0, 1, 2), grid.dropAt(0, 3, 0))
        val swapped = requireNotNull(KeyboardGridOperations.planDrop(original, 0, 3, 0))
        assertEquals(listOf(1, 1, 0, -1, -1, -1, 0, 2, -1, -1, -1, -1),
            KeyboardGridOperations.owners(swapped)?.toList())
        assertNull(grid.dropAt(2, 2, 0)) // The wide key would cross the right edge.
        assertNull(grid.dropAt(1, 2, 1)) // The empty anchor is beside an occupied slot.
        val adjacent = listOf(key(0), key(1, columnSpan = 2))
        assertNull(KeyboardGridOperations.planDrop(adjacent, 0, 2, 0)) // The swapped keys would overlap each other.
    }

    @Test fun copiedKeyKeepsItsSpanAndMovesToTheFirstEmptyCompleteRectangle() {
        val settings = KeyboardGridSettings.from(key(0, rowSpan = 2))!!
        val keys = listOf(key(0, rowSpan = 2), key(1, columnSpan = 2))
        val copy = settings.copyIntoEmpty(keys, 0)!!
        assertEquals(3, copy["column"])
        assertEquals(0, copy["row"])
        assertEquals(2, copy["rowSpan"])
        assertNull(settings.copyIntoEmpty(listOf(key(0, rowSpan = 3, columnSpan = 4)), 0))
        val wide = KeyboardGridSettings(128, 5)
        val atLimit = List(512) { wide.keyAt(it % 128, it / 128) }
        assertNull(wide.copyIntoEmpty(atLimit, 0))
    }

    @Test fun addingToAReloadedGridWithDefaultTrackHeightsKeepsItsGeometry() {
        val settings = KeyboardGridSettings(3, 2)
        val first = settings.keyAt(0, 0).apply { remove("gridRowHeights") }
        val keys = listOf(first, settings.keyAt(0, 1))
        val copy = requireNotNull(settings.copyIntoEmpty(keys, 1))
        assertEquals(listOf(0, 2, -1, 1, -1, -1), KeyboardGridOperations.owners(keys + copy)?.toList())
    }

    @Test fun movementAndCopyRejectMixedOrdinaryAndGridRows() {
        val ordinary = mutableMapOf<String, Any?>("type" to "SpaceKey")
        val grid = key(0)
        assertNull(LayoutKeyOperations.move(
            listOf(mutableListOf(ordinary), mutableListOf(grid)),
            EditorKeyPosition(0, 0), EditorKeyPosition(1, 0)
        ))
        assertNull(KeyboardGridOperations.owners(listOf(grid, ordinary)))
    }
}
