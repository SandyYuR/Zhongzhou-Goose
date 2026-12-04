/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant.layout

import kotlinx.serialization.json.*
import org.fcitx.fcitx5.android.ui.main.settings.behavior.data.LayoutDocument
import org.junit.Assert.*
import org.junit.Test

class LayoutAssistantPatchTest {
    private fun key(vararg fields: Pair<String, Any?>) = mapOf<String, Any?>("type" to "SpaceKey") + fields
    private fun document(rows: List<List<Map<String, Any?>>> = listOf(listOf(key())), entry: String = "rime") =
        LayoutDocument(
            entries = mapOf(entry to rows, "other" to listOf(listOf(key("displayText" to "keep")))),
            heights = mapOf("other" to 40), landscapeHeights = mapOf("other" to 30),
            auxConfigs = emptyMap(), auxKeys = emptyMap())
    private fun operations(text: String) = Json.parseToJsonElement(text).jsonArray
    private fun apply(base: LayoutDocument, text: String, entry: String = "rime") = LayoutAssistantPatch.apply(base, entry, operations(text)).document
    private fun rejected(base: LayoutDocument, text: String) = assertTrue(runCatching { apply(base, text) }.isFailure)
    private fun documentWithLayer(rows: List<List<Map<String, Any?>>> = listOf(listOf(key()))): LayoutDocument =
        document(rows).let { base -> base.copy(entries = base.entries + ("rime:__layer__:数字" to listOf(listOf(key())))) }
    private fun layerMacro(target: String): Map<String, Any?> = mapOf(
        "type" to "MacroKey", "label" to "layer",
        "tap" to mapOf("macro" to listOf(mapOf("type" to "layer", "mode" to "to", "target" to target)))
    )

    @Test fun failedBatchIsAtomicAndUnrelatedEntriesAndExtensionsSurvive() {
        val base = document(listOf(listOf(key("futureField" to null, "displayText" to "old"))))
        rejected(base, """[{"type":"update_key","row":0,"column":0,"set":{"displayText":"new"}},{"type":"delete_key","row":99,"column":0}]""")
        assertEquals("old", base.entries["rime"]!![0][0]["displayText"])
        val next = apply(base, """[{"type":"update_key","row":0,"column":0,"set":{"displayText":"new"}}]""")
        assertTrue(next.entries["rime"]!![0][0].containsKey("futureField"))
        assertEquals(base.entries["other"], next.entries["other"])
        assertEquals(base.heights, next.heights)
        rejected(base, """[{"type":"update_key","row":0,"column":0,"set":{"futureField":"injected"}}]""")
    }

    @Test fun rowMarkerCanBeChangedAndInsertionDoesNotMoveItToASecondKey() {
        val base = document(listOf(listOf(key("splitRowDisabled" to true), key())))
        val inserted = apply(base, """[{"type":"insert_key","row":0,"column":0,"key":{"type":"SpaceKey"}}]""")
        assertEquals(true, inserted.entries["rime"]!![0][0]["splitRowDisabled"])
        assertFalse(inserted.entries["rime"]!![0][1].containsKey("splitRowDisabled"))
        val enabled = apply(document(), """[{"type":"update_key","row":0,"column":0,"set":{"splitRowDisabled":true}}]""")
        assertEquals(true, enabled.entries["rime"]!![0][0]["splitRowDisabled"])
        val disabled = apply(enabled, """[{"type":"update_key","row":0,"column":0,"set":{"splitRowDisabled":false}}]""")
        assertNotEquals(true, disabled.entries["rime"]!![0][0]["splitRowDisabled"])
        val removed = apply(enabled, """[{"type":"update_key","row":0,"column":0,"set":{},"remove":["splitRowDisabled"]}]""")
        assertNotEquals(true, removed.entries["rime"]!![0][0]["splitRowDisabled"])
    }

    @Test fun composeExtensionsArePreservedWhenUpdatingAnOrdinaryField() {
        val compose = mapOf("type" to "SpaceKey", "displayText" to "compose", "futureFlag" to null)
        val base = document(listOf(listOf(key("composeOverride" to compose))))
        val next = apply(base, """[{"type":"update_key","row":0,"column":0,"set":{"weight":0.4}}]""")
        assertEquals(compose, next.entries["rime"]!![0][0]["composeOverride"])
        rejected(base, """[{"type":"update_key","row":0,"column":0,"set":{"composeOverride":{"type":"SpaceKey","futureFlag":1}}}]""")
    }

    @Test fun realSplitAndShadowFieldsAreAcceptedButInventedFieldsAndMalformedActionsAreRejected() {
        val next = apply(document(), """[{"type":"update_key","row":0,"column":0,"set":{"splitAfter":true,"shadowColor":"#123","shadowColorMonet":"theme:keyShadowColor"}}]""")
        assertEquals(true, next.entries["rime"]!![0][0]["splitAfter"])
        listOf(
            """[{"type":"update_key","row":0,"column":0,"set":{"splitMergeNext":true}}]""",
            """[{"type":"update_key","row":0,"column":0,"set":{"weight":"0.3"}}]""",
            """[{"type":"insert_key","row":0,"column":1,"key":{"type":"AlphabetKey","main":" ","alt":"a"}}]""",
            """[{"type":"insert_key","row":0,"column":1,"key":{"type":"MacroKey","label":"back","tap":{"macro":[{"type":"layer","mode":"back","target":{}}]}}}]""",
            """[{"type":"insert_key","row":0,"column":1,"key":{"type":"MacroKey","label":"bad","tap":{"macro":[{"type":"not_a_step"}]}}}]""",
            """[{"type":"update_key","row":"0","column":0,"set":{"displayText":"bad"}}]""",
            """[{"type":"update_key","row":0.5,"column":0,"set":{"displayText":"bad"}}]""",
            """[{"type":"update_key","row":0,"column":0,"set":{"type":"UnknownKey"}}]"""
        ).forEach { rejected(document(), it) }
    }

    @Test fun layerTargetsResolveBareReservedAndFullNamesAndRejectUnknownLayers() {
        val base = documentWithLayer()
        listOf("数字", "__layer__:数字", "rime:__layer__:数字").forEach { target ->
            val next = apply(base, """[{"type":"insert_key","row":0,"column":1,"key":{"type":"MacroKey","label":"layer","tap":{"macro":[{"type":"layer","mode":"to","target":"$target"}]}}}]""")
            assertEquals("MacroKey", next.entries["rime"]!![0][1]["type"])
        }
        rejected(base, """[{"type":"insert_key","row":0,"column":1,"key":{"type":"MacroKey","label":"layer","tap":{"macro":[{"type":"layer","mode":"to","target":"不存在"}]}}}]""")
    }

    @Test fun appearanceOnlyUpdateKeepsExistingMacroWithBareLayerTarget() {
        val base = documentWithLayer(listOf(listOf(layerMacro("数字"))))
        val next = apply(base, """[{"type":"update_key","row":0,"column":0,"set":{"textColor":"#123456","weight":0.4}}]""")
        val updated = next.entries["rime"]!![0][0]
        assertEquals("#123456", updated["textColor"])
        assertEquals(0.4, updated["weight"] as Double, 0.0)
        assertEquals(layerMacro("数字")["tap"], updated["tap"])
    }

    @Test fun appearanceOnlyUpdateKeepsExistingMacroWithCrossBaseLayerTarget() {
        val target = "other:__layer__:数字"
        val base = document(listOf(listOf(layerMacro(target)))).let {
            it.copy(entries = it.entries + (target to listOf(listOf(key("displayText" to "layer")))))
        }
        val next = apply(base, """[{"type":"update_key","row":0,"column":0,"set":{"textColor":"#123456","weight":0.4}}]""")
        val updated = next.entries.getValue("rime")[0][0]
        assertEquals("#123456", updated["textColor"])
        assertEquals(0.4, updated["weight"] as Double, 0.0)
        assertEquals(layerMacro(target)["tap"], updated["tap"])
        assertEquals(base.entries.getValue(target), next.entries.getValue(target))
        assertEquals(base.entries.getValue("other"), next.entries.getValue("other"))
    }

    @Test fun everyOperationMustLeaveNonemptyRowsAndMoveUsesThePostRemovalIndex() {
        rejected(document(), """[{"type":"delete_key","row":0,"column":0},{"type":"insert_key","row":0,"column":0,"key":{"type":"SpaceKey"}}]""")
        rejected(document(), """[{"type":"delete_row","row":0},{"type":"insert_row","row":0,"keys":[{"type":"SpaceKey"}]}]""")
        val base = document(listOf(listOf(key("displayText" to "a"), key("displayText" to "b"), key("displayText" to "c"))))
        val next = apply(base, """[{"type":"move_key","fromRow":0,"fromColumn":0,"toRow":0,"toColumn":2}]""")
        assertEquals(listOf("b", "c", "a"), next.entries["rime"]!![0].map { it["displayText"] })
        assertEquals("a", base.entries["rime"]!![0][0]["displayText"])
    }

    @Test fun splitHeightUsesItsSavedMetadataOwnerAndTextEditorRejectsUnsupportedKeyTypes() {
        val entry = "rime:__layer__:number:__variant__:split"
        val base = document(entry = entry)
        val next = apply(base, """[{"type":"set_height","orientation":"landscape","value":35}]""", entry)
        assertEquals(35, next.landscapeHeights["rime:__layer__:number"])
        assertFalse(next.landscapeHeights.containsKey(entry))
        val invalid = operations("""[{"type":"insert_key","row":0,"column":1,"key":{"type":"StickyModifierKey","modifier":"ctrl"}}]""")
        assertTrue(runCatching { LayoutAssistantPatch.apply(document(), "rime", invalid, isTextEditingLayout = true) }.isFailure)
    }
}
