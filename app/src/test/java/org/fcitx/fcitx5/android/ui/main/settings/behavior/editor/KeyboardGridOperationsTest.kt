/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun dropSwapsKeysResizesWhenNeededAndLeavesInvalidInputsUntouched() {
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
        assertNull(KeyboardGridOperations.planDrop(original, 1, -1, 0))
        assertEquals(0, original[0]["column"])
        assertEquals(1, original[1]["column"])

        val resized = KeyboardGridOperations.planDrop(
            listOf(key(0), key(1, columnSpan = 2)), 0, 2, 0
        )!!
        assertEquals(1, resized[0]["column"])
        assertEquals(2, resized[0]["columnSpan"])
        assertEquals(0, resized[1]["column"])
        assertEquals(1, resized[1]["columnSpan"])
    }

    @Test fun dragUsesTheEntireSourceAndTargetAndChecksBothSwappedRectangles() {
        val original = listOf(key(0, rowSpan = 2), key(2, columnSpan = 2), key(3, 1))
        val grid = requireNotNull(KeyboardGridOperations.grid(original))
        val swap = GridDropZone.CENTER
        assertTrue(requireNotNull(grid.placements(0, 0, 1, swap)).isEmpty()) // Second cell of the source.
        assertEquals(KeyboardGridOperations.Cell(2, 0, 1, 2), grid.placements(0, 3, 0, swap)?.get(0))
        val swapped = requireNotNull(KeyboardGridOperations.planDrop(original, 0, 3, 0, swap))
        assertEquals(listOf(1, 1, 0, -1, -1, -1, 0, 2, -1, -1, -1, -1),
            KeyboardGridOperations.owners(swapped)?.toList())
        assertEquals(KeyboardGridOperations.Cell(2, 0, 2, 1), grid.placements(2, 2, 0, swap)?.get(2))
        // An empty anchor can still push a neighbour beyond the configured width.
        val pushed = requireNotNull(grid.moved(1, 2, 1, GridDropZone.CENTER))
        assertTrue(pushed.overflow)
        assertEquals(2, pushed.owner(4, 1))
        assertNull(pushed.applyTo(original))
    }

    @Test fun centerInsertsInDragDirectionUnlessExchangeWasExplicitlySelected() {
        val keys = listOf(key(0), key(1), key(2), key(3))
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val forward = grid.zoneAt(0, 2, 0, 0.5f, swap = false)
        assertEquals(GridDropZone.RIGHT, forward)
        val moved = KeyboardGridOperations.planDrop(keys, 0, 2, 0, forward)!!
        assertEquals(listOf(2, 0, 1, 3), moved.map { it["column"] })
        assertEquals(listOf(0, 1, 2, 3), keys.map { it["column"] })

        val backward = grid.zoneAt(3, 1, 0, 0.5f, swap = false)
        assertEquals(GridDropZone.LEFT, backward)
        val before = KeyboardGridOperations.planDrop(keys, 3, 1, 0, backward)!!
        assertEquals(listOf(0, 2, 3, 1), before.map { it["column"] })
        val swap = grid.zoneAt(0, 2, 0, 0.5f, swap = true)
        assertEquals(GridDropZone.CENTER, swap)
        assertEquals(listOf(2, 1, 0, 3), grid.moved(0, 2, 0, swap)?.cells?.map { it.column })
        assertEquals(GridDropZone.LEFT, grid.zoneAt(0, 2, 0, 0.05f, swap = false))
        assertEquals(GridDropZone.RIGHT, grid.zoneAt(3, 1, 0, 0.95f, swap = false))
    }

    @Test fun alphabetInsertionKeepsTheUnlabeledGestureKeysInTheirOriginalCells() {
        val settings = KeyboardGridSettings(16, 3)
        fun letter(column: Int, label: String) = settings.keyAt(column, 0).apply {
            put("columnSpan", 3)
            put("rowSpan", 3)
            put("label", label)
        }
        val keys = buildList {
            addAll(listOf(letter(0, "Q"), letter(4, "W"), letter(8, "E"), letter(12, "R")))
            for (row in 0..2) for (column in 3..15 step 4) {
                add(settings.keyAt(column, row).apply { put("tap", column) })
            }
        }
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val moved = KeyboardGridOperations.planDrop(keys, 0, 8, 0, GridDropZone.RIGHT)!!

        assertEquals(listOf(8, 0, 4, 12), moved.take(4).map { it["column"] })
        assertEquals(listOf("Q", "W", "E", "R"), moved.take(4).map { it["label"] })
        assertEquals(keys.drop(4), moved.drop(4))
        // The three separate gesture keys after E are one insertion boundary for a letter.
        for (row in 0..2) {
            for (x in listOf(0.05f, 0.5f, 0.95f)) {
                val zone = grid.zoneAt(0, 11, row, x, swap = false)
                assertEquals(moved, grid.moved(0, 11, row, zone)?.applyTo(keys))
            }
        }
    }

    private fun numpadWithTallReturn(): List<MutableMap<String, Any?>> {
        val settings = KeyboardGridSettings(5, 4)
        return buildList {
            for (row in 0..3) for (column in 0..4) {
                if (column == 4 && row > 1) continue
                add(settings.keyAt(column, row))
            }
            add(settings.keyAt(4, 2).apply {
                put("type", "ReturnKey")
                put("rowSpan", 2)
            })
        }
    }

    @Test fun numpadReturnPushesNineAndDecimalTogetherAndLeavesOtherKeysInPlace() {
        val keys = numpadWithTallReturn()
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val enter = keys.lastIndex
        val nine = grid.owner(3, 2)
        val decimal = grid.owner(3, 3)
        val changes = requireNotNull(grid.placements(enter, 3, 2, GridDropZone.LEFT))
        assertEquals(setOf(enter, nine, decimal), changes.keys)
        assertEquals(KeyboardGridOperations.Cell(3, 2, 1, 2), changes[enter])
        assertEquals(KeyboardGridOperations.Cell(4, 2, 1, 1), changes[nine])
        assertEquals(KeyboardGridOperations.Cell(4, 3, 1, 1), changes[decimal])
        val moved = requireNotNull(grid.moved(enter, 3, 2, GridDropZone.LEFT))
        assertEquals(grid.cells.mapIndexed { i, cell -> changes[i] ?: cell }, moved.cells)
        assertFalse(moved.overflow)
    }

    @Test fun returningSixToItsVacancyPullsNineAndTheTallReturnBackInsideTheNumpad() {
        val keys = numpadWithTallReturn()
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val six = grid.owner(3, 1)
        val nine = grid.owner(3, 2)
        val enter = grid.owner(4, 2)
        val zone = grid.zoneAt(six, 3, 2, 0.5f, swap = false)
        val pending = requireNotNull(grid.moved(six, 3, 2, zone))
        assertTrue(pending.overflow)
        assertNull(pending.applyTo(keys))
        assertEquals(-1, pending.owner(3, 1))
        assertEquals(six, pending.owner(3, 2))
        assertEquals(nine, pending.owner(4, 2))
        assertEquals(enter, pending.owner(5, 2))
        assertEquals(enter, pending.owner(5, 3))

        val resolved = requireNotNull(pending.moved(six, 3, 1, GridDropZone.CENTER))
        assertFalse(resolved.overflow)
        assertEquals(keys, resolved.applyTo(keys))
    }

    @Test fun returningAWideKeyWithinItsRowClearsOverflowAndPreservesTheOriginalGap() {
        val settings = KeyboardGridSettings(4, 1)
        val keys = listOf(settings.keyAt(0, 0).apply { put("columnSpan", 2) }, settings.keyAt(3, 0))
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val pending = requireNotNull(grid.moved(0, 2, 0, GridDropZone.CENTER))
        assertTrue(pending.overflow)
        assertNull(pending.applyTo(keys))
        assertEquals(listOf(-1, -1, 0, 0, 1), pending.owners.toList())

        val resolved = requireNotNull(pending.moved(0, 0, 0, GridDropZone.CENTER))
        assertFalse(resolved.overflow)
        assertEquals(listOf(0, 0, -1, 1), resolved.owners.toList())
        assertEquals(keys, resolved.applyTo(keys))
    }

    @Test fun wideSpacePushesOnlyTheTwoKeysBeforeItOnTheBottomRow() {
        val settings = KeyboardGridSettings(48, 15)
        fun bottomKey(column: Int, span: Int) = settings.keyAt(column, 12).apply {
            put("columnSpan", span)
            put("rowSpan", 3)
        }
        val keys = listOf(bottomKey(0, 4), bottomKey(4, 8), bottomKey(12, 24), bottomKey(36, 8), bottomKey(44, 4))
        val moved = requireNotNull(KeyboardGridOperations.planDrop(keys, 2, 0, 12, GridDropZone.LEFT))
        assertEquals(listOf(24, 28, 0, 36, 44), moved.map { it["column"] })
        assertEquals(listOf(4, 8, 24, 8, 4), moved.map { it["columnSpan"] })
        assertEquals(keys.takeLast(2), moved.takeLast(2))
    }

    @Test fun aFullDestinationRowStaysInOverflowUntilItsExtraKeyIsMovedIntoTheVacancy() {
        val keys = List(12) { key(it % 4, it / 4) }
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        val zone = grid.zoneAt(5, 1, 0, 0.5f, swap = false)
        val pending = requireNotNull(grid.moved(5, 1, 0, zone))
        assertTrue(pending.overflow)
        assertEquals(4, pending.settings.columns)
        assertEquals(5, pending.width)
        assertEquals(listOf(0, 5, 1, 2, 3), (0..4).map { pending.owner(it, 0) })
        assertEquals(listOf(4, -1, 6, 7, -1), (0..4).map { pending.owner(it, 1) })
        assertEquals(grid.cells.takeLast(4), pending.cells.takeLast(4))
        assertNull(pending.applyTo(keys))
        assertNull(KeyboardGridOperations.planDrop(keys, 5, 1, 0, zone))

        val restored = requireNotNull(KeyboardGridOperations.restoreOverflow(grid, pending.coordinates()))
        assertEquals(pending.cells, restored.cells)
        assertNull(restored.applyTo(keys))
        assertNull(KeyboardGridOperations.restoreOverflow(grid, grid.coordinates()))
        assertNull(KeyboardGridOperations.restoreOverflow(grid, intArrayOf(1, 2)))

        val resolved = requireNotNull(restored.moved(3, 1, 1, GridDropZone.CENTER))
        assertFalse(resolved.overflow)
        assertEquals(listOf(0, 5, 1, 2), (0..3).map { resolved.owner(it, 0) })
        assertEquals(listOf(4, 3, 6, 7), (0..3).map { resolved.owner(it, 1) })
        assertEquals(resolved.cells, KeyboardGridOperations.grid(requireNotNull(resolved.applyTo(keys)))?.cells)

        // Moving the inserted key back instead must close the gap in the overfull row.
        val reversed = requireNotNull(restored.moved(5, 1, 1, GridDropZone.CENTER))
        assertEquals(keys, reversed.applyTo(keys))
    }

    @Test fun draggingATallKeyToAnotherRowInsertsHorizontallyAcrossTheWholeTarget() {
        val keys = listOf(key(0), key(0, 1, rowSpan = 2).apply { put("type", "ReturnKey") })
        val grid = requireNotNull(KeyboardGridOperations.grid(keys))
        for (x in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val zone = grid.zoneAt(1, 0, 0, x, swap = false)
            assertEquals(if (x > 0.7f) GridDropZone.RIGHT else GridDropZone.LEFT, zone)
            val moved = requireNotNull(KeyboardGridOperations.planDrop(keys, 1, 0, 0, zone))
            assertEquals(if (x > 0.7f) listOf(0, 1) else listOf(1, 0), moved.map { it["column"] })
            assertEquals(listOf(0, 0), moved.map { it["row"] })
            assertEquals(listOf(1, 2), moved.map { it["rowSpan"] })
            assertEquals("ReturnKey", moved[1]["type"])
        }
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
