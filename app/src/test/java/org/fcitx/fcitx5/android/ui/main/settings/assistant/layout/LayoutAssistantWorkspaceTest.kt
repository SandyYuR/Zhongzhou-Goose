/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant.layout

import android.app.Application
import android.content.ContextWrapper
import android.view.View
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.behavior.data.*
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorKeyPosition
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class LayoutAssistantWorkspaceTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun initial(): LayoutAssistantState {
        val key = mapOf<String, Any?>("type" to "MacroKey", "label" to "same label",
            "tap" to mapOf("macro" to listOf(mapOf("type" to "text", "text" to "old action"))))
        return LayoutAssistantState("profile", "rime", LayoutEditTarget("rime", null, false),
            EditorKeyPosition(0, 0), "portrait", false,
            LayoutDocument(mapOf("rime" to listOf(listOf(key))), emptyMap(), emptyMap(), emptyMap(), emptyMap()))
    }
    private fun response() = Json.parseToJsonElement("""{"message":"update action","operations":[{"type":"update_key","row":0,"column":0,"set":{"tap":{"macro":[{"type":"text","text":"new action"}]}}}]}""").jsonObject

    @Test fun previewKeepsLiveDraftUntouchedAndExplicitApplyCreatesOneUndoStep() = runBlocking {
        val manager = LayoutDataManager(ContextWrapper(null))
        val baseline = initial()
        baseline.document.restore(manager)
        val history = LayoutEditHistory().apply { reset(baseline.document, baseline.target) }
        var current = baseline
        var renders = 0
        var applies = 0
        val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> renders++; View(context) }, { source, document ->
            applies++
            document.restore(manager)
            current = source.copy(document = LayoutDocument.capture(manager))
            history.record(current.document, current.target)
        })
        val snapshot = workspace.capture()
        val proposal = workspace.propose(response(), snapshot)!!
        assertEquals(1, renders)
        assertEquals(0, applies)
        assertEquals(baseline.document, LayoutDocument.capture(manager))
        assertFalse(history.canUndo)
        assertEquals(context.getString(R.string.layout_assistant_proposal), proposal.summary)
        assertTrue(proposal.diff.startsWith("--- before.json\n+++ after.json\n@@ "))
        assertTrue(proposal.diff.lines().any { it.startsWith('-') && it.contains("old action") })
        assertTrue(proposal.diff.lines().any { it.startsWith('+') && it.contains("new action") })
        proposal.apply()
        assertEquals(1, applies)
        assertTrue(history.canUndo)
        assertEquals(baseline.document, history.undo()!!.document)
        assertFalse(history.canUndo)
        assertFalse(workspace.isCurrent(snapshot))
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(1, applies)
    }

    private fun changedJsonLines(diff: String) = diff.lines().filter {
        (it.startsWith('-') && !it.startsWith("--- ")) || (it.startsWith('+') && !it.startsWith("+++ "))
    }

    @Test fun sparseReviewOnlyIncludesChangedJsonFieldsAndNearbyContext() = runBlocking {
        val initial = initial()
        val rows = (0 until 24).map { row ->
            listOf(initial.document.entries["rime"]!![0][0] + ("label" to "key-" + row))
        }
        val baseline = initial.copy(document = initial.document.copy(entries = mapOf("rime" to rows)))
        var preview: LayoutDocument? = null
        val nativeView = View(context)
        val workspace = LayoutAssistantWorkspace(context, { true }, { baseline }, { source, document ->
            assertEquals(baseline, source)
            preview = document
            nativeView
        }, { _, _ -> fail("Review must not apply") })
        val snapshot = workspace.capture()
        val patch = Json.parseToJsonElement("""{"message":"two distant edits","operations":[{"type":"update_key","row":1,"column":0,"set":{"label":"changed-1"}},{"type":"update_key","row":21,"column":0,"set":{"label":"changed-21"}}]}""").jsonObject
        val proposal = workspace.propose(patch, snapshot)!!
        assertSame(nativeView, proposal.preview)
        assertEquals(context.getString(R.string.layout_assistant_proposal), proposal.summary)
        assertEquals(2, proposal.diff.lines().count { it.startsWith("@@ ") })
        val changes = changedJsonLines(proposal.diff)
        assertEquals(4, changes.size)
        assertTrue(changes.all { it.contains("\"label\":") })
        assertFalse(proposal.diff.contains("key-10"))
        assertEquals("key-1", baseline.document.entries["rime"]!![1][0]["label"])
        assertEquals("changed-1", preview!!.entries["rime"]!![1][0]["label"])
        assertTrue(workspace.isCurrent(snapshot))
    }

    @Test fun splitHeightReviewComparesTheSavedOwnerAndKeepsUnrelatedMetadataOut() = runBlocking {
        val initial = initial()
        val owner = "rime:__layer__:number"
        val entry = owner + ":__variant__:split"
        val baseline = initial.copy(
            entryKey = entry,
            target = LayoutEditTarget("rime", "number", true),
            document = initial.document.copy(
                entries = mapOf(entry to initial.document.entries["rime"]!!),
                heights = mapOf(owner to 32, "rime" to 61),
                landscapeHeights = mapOf(owner to 45, entry to 99, "unrelated" to 88),
            ),
        )
        var preview: LayoutDocument? = null
        val workspace = LayoutAssistantWorkspace(context, { true }, { baseline }, { _, document -> preview = document; View(context) }, { _, _ -> fail("Review must not apply") })
        val patch = Json.parseToJsonElement("""{"message":"height only","operations":[{"type":"set_height","orientation":"landscape","value":35}]}""").jsonObject
        val proposal = workspace.propose(patch, workspace.capture())!!
        val changes = changedJsonLines(proposal.diff)
        assertEquals(2, changes.size)
        assertTrue(changes[0].startsWith('-') && changes[0].contains("\"landscapeHeight\": 45"))
        assertTrue(changes[1].startsWith('+') && changes[1].contains("\"landscapeHeight\": 35"))
        assertTrue(proposal.diff.contains("\"entryKey\": " + JsonPrimitive(entry)))
        assertTrue(proposal.diff.contains("\"heightOwner\": " + JsonPrimitive(owner)))
        assertFalse(proposal.diff.contains("unrelated"))
        assertFalse(proposal.diff.contains("99"))
        assertEquals(35, preview!!.landscapeHeights[owner])
        assertEquals(99, preview!!.landscapeHeights[entry])
        assertEquals(45, baseline.document.landscapeHeights[owner])
    }

    @Test fun escapedLabelsStayOnOneJsonDiffLineAndCannotCreateFakeHunks() = runBlocking {
        val baseline = initial()
        val label = "quote \" slash \\ newline\n@@ -1,1 +1,1 @@\n中😀"
        val patch = buildJsonObject {
            put("message", "escaped label")
            put("operations", buildJsonArray { add(buildJsonObject {
                put("type", "update_key"); put("row", 0); put("column", 0)
                put("set", buildJsonObject { put("label", label) })
            }) })
        }
        val workspace = LayoutAssistantWorkspace(context, { true }, { baseline }, { _, _ -> View(context) }, { _, _ -> fail("Review must not apply") })
        val proposal = workspace.propose(patch, workspace.capture())!!
        val changes = changedJsonLines(proposal.diff)
        assertEquals(2, changes.size)
        assertTrue(changes[1].startsWith('+'))
        assertTrue(changes[1].contains("\"label\": " + JsonPrimitive(label)))
        assertEquals(1, proposal.diff.lines().count { it.startsWith("@@ ") })
    }

    @Test fun targetAndDocumentChangesRejectOldProposalsEvenIfTheSourceLaterReturns() = runBlocking {
        val baseline = initial()
        var current = baseline
        var applied = 0
        val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> View(context) }, { _, _ -> applied++ })
        val snapshot = workspace.capture()
        val proposal = workspace.propose(response(), snapshot)!!
        current = current.copy(orientation = "landscape")
        assertFalse(workspace.isCurrent(snapshot))
        assertTrue(workspace.invalidateIfChanged())
        current = baseline
        assertFalse(workspace.isCurrent(snapshot))
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(0, applied)
        val fresh = workspace.capture()
        current = baseline.copy(document = baseline.document.copy(heights = mapOf("other" to 25)))
        assertFalse(workspace.isCurrent(fresh))
        assertTrue(runCatching { workspace.propose(response(), fresh) }.isFailure)
    }

    @Test fun exactUndoAllowsTheSameDetachedCandidateAgainAndRejectsConsecutiveApply() = runBlocking {
        val baseline = initial()
        var current = baseline
        var applies = 0
        var renders = 0
        val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> renders++; View(context) }, { source, document ->
            applies++
            current = source.copy(document = document)
        })
        val snapshot = workspace.capture()
        val proposal = workspace.propose(response(), snapshot)!!
        val preview = proposal.preview
        assertTrue(proposal.canReapply!!.invoke())
        proposal.apply()
        assertFalse(proposal.canReapply!!.invoke())
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(1, applies)
        assertTrue(workspace.invalidateIfChanged())
        assertTrue(workspace.hasCurrentTarget())
        val changed = current.document
        current = baseline // An actual draft undo restores the entire immutable source.
        assertTrue(proposal.canReapply!!.invoke())
        proposal.apply()
        assertEquals(2, applies)
        assertEquals(changed, current.document)
        assertSame(preview, proposal.preview)
        assertEquals(1, renders)
        assertFalse(proposal.canReapply!!.invoke())
    }

    @Test fun historyMayRestoreTheSelectionClearedByThisApplyOnlyAtTheCompleteSource() = runBlocking {
        val baseline = initial()
        var current = baseline
        var applied = 0
        val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> View(context) }, { source, document ->
            applied++
            current = source.copy(document = document, selectedKey = null)
        })
        val proposal = workspace.propose(response(), workspace.capture())!!
        assertNull(workspace.sourceForHistoryRestore())
        proposal.apply()
        assertTrue(workspace.invalidateIfChanged())
        assertTrue(workspace.hasCurrentTarget())
        assertNull(workspace.sourceForHistoryRestore())
        assertFalse(proposal.canReapply!!.invoke())
        current = baseline.copy(selectedKey = null, document = baseline.document.copy(heights = mapOf("other" to 25)))
        assertNull(workspace.sourceForHistoryRestore())
        current = baseline.copy(selectedKey = null)
        assertFalse(proposal.canReapply!!.invoke())
        val restored = workspace.sourceForHistoryRestore()!!
        assertEquals(baseline, restored)
        current = current.copy(selectedKey = restored.selectedKey)
        assertFalse(workspace.invalidateIfChanged(restoredHistory = true))
        assertTrue(proposal.canReapply!!.invoke())
        proposal.apply()
        assertEquals(2, applied)
    }

    @Test fun anExternalTargetOrSelectionChangeAfterApplyCannotBeAcknowledgedAsHistoryRestore() = runBlocking {
        val baseline = initial()
        val others = listOf(
            baseline.copy(selectedKey = EditorKeyPosition(1, 0)),
            baseline.copy(profile = "another-profile", selectedKey = null),
            baseline.copy(orientation = "landscape", selectedKey = null),
            baseline.copy(target = baseline.target.copy(split = true), selectedKey = null),
        )
        others.forEach { other ->
            var current = baseline
            var applied = 0
            val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> View(context) }, { source, document ->
                applied++
                current = source.copy(document = document, selectedKey = null)
            })
            val proposal = workspace.propose(response(), workspace.capture())!!
            proposal.apply()
            current = other
            assertNull(workspace.sourceForHistoryRestore())
            assertTrue(workspace.invalidateIfChanged())
            assertFalse(workspace.hasCurrentTarget())
            current = baseline
            assertNull(workspace.sourceForHistoryRestore())
            assertFalse(proposal.canReapply!!.invoke())
            assertTrue(runCatching { proposal.apply() }.isFailure)
            assertEquals(1, applied)
        }
    }

    @Test fun anotherDraftEditRejectsTheReviewedCandidateUntilTheEntireSourceReturns() = runBlocking {
        val baseline = initial()
        var current = baseline
        var applied = 0
        val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> View(context) }, { _, _ -> applied++ })
        val proposal = workspace.propose(response(), workspace.capture())!!
        current = baseline.copy(document = baseline.document.copy(heights = mapOf("other" to 25)))
        assertTrue(workspace.invalidateIfChanged())
        assertTrue(workspace.hasCurrentTarget())
        assertFalse(proposal.canReapply!!.invoke())
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(0, applied)
        current = baseline
        assertTrue(proposal.canReapply!!.invoke())
        // A subsequent request permanently supersedes this reviewed proposal even for identical bytes.
        workspace.capture()
        assertFalse(proposal.canReapply!!.invoke())
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(0, applied)
    }

    @Test fun switchingAnyTargetContextPermanentlyRevokesTheLastCandidate() = runBlocking {
        val baseline = initial()
        val changes = listOf(
            baseline.copy(profile = "another-profile"),
            baseline.copy(entryKey = "another-entry"),
            baseline.copy(target = baseline.target.copy(split = true)),
            baseline.copy(selectedKey = null),
            baseline.copy(orientation = "landscape"),
            baseline.copy(composing = true),
            baseline.copy(textEditing = true),
        )
        changes.forEach { other ->
            var current = baseline
            var applied = 0
            val workspace = LayoutAssistantWorkspace(context, { true }, { current }, { _, _ -> View(context) }, { _, _ -> applied++ })
            val proposal = workspace.propose(response(), workspace.capture())!!
            current = other
            assertTrue(workspace.invalidateIfChanged())
            assertFalse(workspace.hasCurrentTarget())
            current = baseline
            assertFalse(proposal.canReapply!!.invoke())
            assertTrue(runCatching { proposal.apply() }.isFailure)
            assertEquals(0, applied)
        }
    }

    @Test fun invalidOrUnavailableInlineDraftCannotBeCapturedAndBadProposalNeverRenders() = runBlocking {
        var allow = false
        var renders = 0
        val workspace = LayoutAssistantWorkspace(context, { allow }, { initial() }, { _, _ -> renders++; View(context) }, { _, _ -> fail("No apply expected") })
        assertTrue(runCatching { workspace.capture() }.isFailure)
        allow = true
        val snapshot = workspace.capture()
        val invalid = Json.parseToJsonElement("""{"message":"bad","operations":[{"type":"delete_key","row":0,"column":99}]}""").jsonObject
        assertTrue(runCatching { workspace.propose(invalid, snapshot) }.isFailure)
        assertEquals(0, renders)
        val absent = LayoutAssistantWorkspace(context, { true }, { null }, { _, _ -> View(context) }, { _, _ -> fail("No apply") })
        assertTrue(runCatching { absent.capture() }.isFailure)
    }

    @Test fun bundledGrammarAlwaysIncludesTheSkillAndReadRequestsCannotTraverseTheFilesystem() = runBlocking {
        val workspace = LayoutAssistantWorkspace(context, { true }, { initial() }, { _, _ -> View(context) }, { _, _ -> fail("No apply") })
        val prompt = workspace.systemPrompt()
        listOf("system.md", "SKILL.md", "references/format.md", "references/keys.md", "references/actions.md").forEach {
            assertTrue(prompt.contains("[Bundled document: "+it+"; chars="))
        }
        assertTrue(prompt.length < 96 * 1024)
        val snapshot = workspace.capture()
        val good = Json.parseToJsonElement("""[{"type":"document","name":"keys"},{"type":"context"}]""").jsonArray
        val result = workspace.read(good, snapshot).getValue("results").jsonArray
        assertTrue(result[0].jsonObject.getValue("totalChars").jsonPrimitive.int > 0)
        assertEquals(snapshot.context, result[1].jsonObject.getValue("context"))
        listOf("""[{"type":"document","name":"../../outside"}]""", """[{"type":"example","name":"../outside.json"}]""",
            """[{"type":"context","path":"/private"}]""", """[]""").forEach {
            assertTrue(runCatching { workspace.read(Json.parseToJsonElement(it).jsonArray, snapshot) }.isFailure)
        }
    }
}
