/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant.layout

import android.app.Application
import android.content.ContextWrapper
import android.view.View
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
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
        assertTrue(proposal.diff.contains("old action"))
        assertTrue(proposal.diff.contains("new action"))
        proposal.apply()
        assertEquals(1, applies)
        assertTrue(history.canUndo)
        assertEquals(baseline.document, history.undo()!!.document)
        assertFalse(history.canUndo)
        assertFalse(workspace.isCurrent(snapshot))
        assertTrue(runCatching { proposal.apply() }.isFailure)
        assertEquals(1, applies)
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
