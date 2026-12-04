/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant

import android.app.Activity
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.utils.appContext
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.util.ReflectionHelpers

/** Keep the actual panel/coroutines/preferences, replacing only the model response. */
@Implements(value = AssistantClient::class, isInAndroidSdk = false)
internal class AssistantPanelClientShadow {
    @Implementation suspend fun complete(connection: AssistantConnection, system: String,
        messages: List<AssistantMessage>, onDelta: suspend (String) -> Unit): JsonObject {
        calls++
        onDelta("Fixture explanation")
        return buildJsonObject {
            put("message", "Fixture explanation")
            put("operations", buildJsonArray { add(buildJsonObject { put("type", "fixture_write") }) })
        }
    }
    companion object { var calls = 0 }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class, AssistantSecretCryptoShadow::class, AssistantPanelClientShadow::class])
class AssistantPanelTest {
    private class Workspace : AssistantWorkspace {
        override val kind = "layout"
        val snapshot = AssistantSnapshot("fixture-layout", "fixture-revision",
            buildJsonObject { put("privateDraft", "snapshot must not enter history") })
        var captureGate: CompletableDeferred<Unit>? = null
        var proposalGate: CompletableDeferred<Unit>? = null
        var availabilityGate: CompletableDeferred<Unit>? = null
        var captured = 0
        var proposed = 0
        var applied = 0
        var current = true
        var reusable = false
        var changes = true
        var draft = 0
        var target = "fixture-layout"
        private fun currentSnapshot() = if (reusable) snapshot.copy(target = target, fingerprint = "fixture-revision:$draft") else snapshot
        override suspend fun capture(): AssistantSnapshot {
            captured++
            captureGate?.let { withContext(NonCancellable) { it.await() } }
            return currentSnapshot()
        }
        override suspend fun isCurrent(snapshot: AssistantSnapshot) = current && snapshot == currentSnapshot()
        override suspend fun systemPrompt() = "Fixture workspace"
        override suspend fun read(requests: JsonArray, snapshot: AssistantSnapshot): JsonObject = error("No read expected")
        override suspend fun propose(response: JsonObject, snapshot: AssistantSnapshot): AssistantProposal? {
            proposed++
            proposalGate?.let { withContext(NonCancellable) { it.await() } }
            if (!changes) return null
            val source = draft
            return AssistantProposal("Fixture change", "- before\n+ after",
                canReapply = if (reusable) ({
                    availabilityGate?.let { withContext(NonCancellable) { it.await() } }
                    isCurrent(snapshot)
                }) else null) {
                if (reusable) { check(isCurrent(snapshot)); draft = source + 1 }
                applied++; "Applied fixture"
            }
        }
        fun release() { captureGate?.complete(Unit); proposalGate?.complete(Unit); availabilityGate?.complete(Unit) }
    }

    @Before fun reset() {
        AssistantSecretCryptoShadow.reset()
        AssistantPanelClientShadow.calls = 0
        assertTrue(appContext.getSharedPreferences("js_voice_plugins", 0).edit().clear().commit())
        assertTrue(appContext.getSharedPreferences("configuration_assistant_history", 0).edit().clear().commit())
        assertTrue(AssistantConfigStore.save(AssistantConnection("https://model.example/v1", "fixture-model"), "fixture-key"))
        AssistantConfigStore.approve(AssistantConfigStore.load())
    }

    private fun button(panel: AssistantPanel, name: String): MaterialButton = ReflectionHelpers.getField(panel, name)
    private fun input(panel: AssistantPanel): EditText = ReflectionHelpers.getField(panel, "input")
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun confirm(panel: AssistantPanel, positive: Boolean) {
        val dialog: androidx.appcompat.app.AlertDialog = ReflectionHelpers.getField(panel, "confirmation")
        assertTrue(dialog.isShowing)
        dialog.getButton(if (positive) android.content.DialogInterface.BUTTON_POSITIVE
            else android.content.DialogInterface.BUTTON_NEGATIVE).performClick()
        idle()
    }
    private fun send(panel: AssistantPanel) {
        input(panel).setText("Change this fixture")
        assertTrue(button(panel, "send").performClick())
        idle()
    }
    private fun page(workspace: Workspace = Workspace(), block: (AssistantPanel, Workspace) -> Unit) {
        val controller = Robolectric.buildActivity(Activity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_FcitxSettings_Base_Light)
        controller.setup()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val panel = AssistantPanel(activity, scope, workspace)
        // Even a shadow configuration failure must not contact a model or other network endpoint.
        val noNetwork = OkHttpClient.Builder().addInterceptor { error("Panel fixture attempted a network request") }.build()
        ReflectionHelpers.setField(panel, "client", AssistantClient(client = noNetwork))
        activity.setContentView(panel)
        try { block(panel, workspace) }
        finally {
            panel.close(); workspace.release(); scope.cancel(); idle()
            controller.pause().stop().destroy()
        }
    }

    @Test fun cancelDuringSuspendedCaptureRejectsTheLateSnapshotWithoutCallingTheModel() {
        val workspace = Workspace().apply { captureGate = CompletableDeferred() }
        page(workspace) { panel, state ->
            send(panel)
            assertEquals(1, state.captured)
            assertTrue(button(panel, "cancel").isEnabled)
            button(panel, "cancel").performClick()
            state.release(); idle()
            assertEquals(0, AssistantPanelClientShadow.calls)
            assertEquals(0, state.proposed)
            assertEquals(0, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            assertTrue(button(panel, "send").isEnabled)
            assertEquals("Change this fixture", input(panel).text.toString())
        }
    }

    @Test fun closeDuringSuspendedCaptureRejectsTheLateSnapshotAndDisablesActions() {
        val workspace = Workspace().apply { captureGate = CompletableDeferred() }
        page(workspace) { panel, state ->
            send(panel)
            assertEquals(1, state.captured)
            panel.close()
            state.release(); idle()
            assertEquals(0, AssistantPanelClientShadow.calls)
            assertEquals(0, state.proposed)
            assertEquals(0, state.applied)
            assertFalse(button(panel, "send").isEnabled)
            assertFalse(button(panel, "apply").isEnabled)
            assertEquals(View.GONE, button(panel, "apply").visibility)
        }
    }

    @Test fun cancelDuringSuspendedProposalRejectsALateValidatedProposal() {
        val workspace = Workspace().apply { proposalGate = CompletableDeferred() }
        page(workspace) { panel, state ->
            send(panel)
            assertEquals(1, AssistantPanelClientShadow.calls)
            assertEquals(1, state.proposed)
            button(panel, "cancel").performClick()
            state.release(); idle()
            assertEquals(0, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            assertEquals(0, state.applied)
            assertTrue(AssistantHistory(appContext, "layout").read().isEmpty())
        }
    }

    @Test fun receivingAProposalNeverWritesUntilTheUserClicksApplyAndCannotApplyTwice() {
        page { panel, state ->
            send(panel)
            assertEquals(1, AssistantPanelClientShadow.calls)
            assertEquals(1, state.proposed)
            assertEquals(0, state.applied)
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            assertTrue(button(panel, "apply").isEnabled)
            val history = AssistantHistory(appContext, "layout").read()
            assertEquals(listOf("Change this fixture", "Fixture explanation"), history.map { it.text })
            val persisted = appContext.getSharedPreferences("configuration_assistant_history", 0)
                .getString("history:layout", "")!!
            assertFalse(persisted.contains("privateDraft"))
            assertFalse(persisted.contains("fixture_write"))
            button(panel, "apply").performClick(); idle()
            assertEquals(1, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            assertEquals(1, state.applied)
        }
    }

    @Test fun clearingHistoryRequiresConfirmationAndInvalidatesAnAlreadyVisibleProposal() {
        page { panel, state ->
            send(panel)
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            val history = AssistantHistory(appContext, "layout").read()
            button(panel, "clearHistory").performClick(); idle()
            confirm(panel, positive = false)
            assertEquals(history, AssistantHistory(appContext, "layout").read())
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            button(panel, "clearHistory").performClick(); idle()
            confirm(panel, positive = true)
            assertTrue(AssistantHistory(appContext, "layout").read().isEmpty())
            assertEquals(View.GONE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            assertEquals(0, state.applied)
        }
    }

    @Test fun clearingTheSharedKeyRequiresConfirmationAndInvalidatesTheProposal() {
        page { panel, state ->
            send(panel)
            button(panel, "configure").performClick()
            val actions: List<View> = ReflectionHelpers.getField(panel, "configActions")
            val clearKey = actions[1] as MaterialButton
            assertTrue(AssistantConfigStore.hasKey())
            clearKey.performClick(); idle()
            confirm(panel, positive = false)
            assertTrue(AssistantConfigStore.hasKey())
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            clearKey.performClick(); idle()
            confirm(panel, positive = true)
            assertFalse(AssistantConfigStore.hasKey())
            assertEquals(View.GONE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            assertEquals(0, state.applied)
        }
    }

    @Test fun closingAPanelDismissesConfirmationAndRejectsItsLatePositiveClick() {
        page { panel, _ ->
            send(panel)
            val history = AssistantHistory(appContext, "layout").read()
            button(panel, "clearHistory").performClick(); idle()
            val dialog: androidx.appcompat.app.AlertDialog = ReflectionHelpers.getField(panel, "confirmation")
            panel.close()
            assertFalse(dialog.isShowing)
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick(); idle()
            assertEquals(history, AssistantHistory(appContext, "layout").read())
        }
    }

    @Test fun draftUndoInvalidatesAPendingProposalWithoutApplyingOrClearingHistory() {
        page { panel, state ->
            var undone = 0
            assertEquals(View.GONE, button(panel, "undoDraft").visibility)
            panel.setDraftUndo(true) { undone++; panel.setDraftUndo(false) {} }
            send(panel)
            assertTrue(button(panel, "undoDraft").isEnabled)
            val history = AssistantHistory(appContext, "layout").read()
            button(panel, "undoDraft").performClick(); idle()
            assertEquals(1, undone)
            assertEquals(0, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            assertEquals(View.GONE, button(panel, "undoDraft").visibility)
            assertEquals(history, AssistantHistory(appContext, "layout").read())
        }
    }

    @Test fun draftUndoIsBlockedDuringRequestsAndAfterTheOwnerCloses() {
        val workspace = Workspace().apply { captureGate = CompletableDeferred() }
        page(workspace) { panel, _ ->
            var undone = 0
            panel.setDraftUndo(true) { undone++ }
            send(panel)
            assertFalse(button(panel, "undoDraft").isEnabled)
            button(panel, "undoDraft").performClick()
            assertEquals(0, undone)
            button(panel, "cancel").performClick(); idle()
            assertTrue(button(panel, "undoDraft").isEnabled)
            panel.close()
            assertFalse(button(panel, "undoDraft").isEnabled)
            button(panel, "undoDraft").performClick()
            assertEquals(0, undone)
        }
    }

    @Test fun onlyFooterAppliesInitiallyAndTheSameReplyReappliesAfterExactUndo() {
        page(Workspace().apply { reusable = true }) { panel, state ->
            panel.setUndoAction({ state.draft > 0 }) { state.draft = 0; "Fixture undone" }
            send(panel)
            val reapply = button(panel, "proposalApply")
            val proposalView: LinearLayout = ReflectionHelpers.getField(panel, "proposalView")
            assertEquals(View.GONE, reapply.visibility)
            assertSame(reapply, proposalView.getChildAt(proposalView.childCount - 1))
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            val preview = proposalView.getChildAt(1)
            button(panel, "apply").performClick(); idle()
            assertEquals(1, state.applied)
            assertEquals(1, state.draft)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            assertEquals(View.GONE, reapply.visibility)
            // Neither a stale footer click nor a synthetic second click deletes/changes again.
            button(panel, "apply").performClick(); reapply.performClick(); idle()
            assertEquals(1, state.applied)
            repeat(2) { cycle ->
                button(panel, "undoDraft").performClick(); idle()
                assertEquals("Fixture undone", ReflectionHelpers.getField<TextView>(panel, "status").text.toString())
                assertEquals(0, state.draft)
                assertEquals(View.GONE, button(panel, "apply").visibility)
                assertEquals(View.VISIBLE, reapply.visibility)
                assertTrue(reapply.isEnabled)
                assertSame(preview, proposalView.getChildAt(1))
                reapply.performClick(); idle()
                assertEquals(cycle + 2, state.applied)
                assertEquals(1, state.draft)
                assertEquals(View.GONE, reapply.visibility)
            }
            assertEquals(1, state.proposed)
            assertEquals(1, AssistantPanelClientShadow.calls)
        }
    }

    @Test fun draftChangesDisableOldReapplyAndItsApplyTimeGuardRejectsAnUnrefreshedClick() {
        page(Workspace().apply { reusable = true }) { panel, state ->
            panel.setUndoAction({ state.draft > 0 }) { state.draft = 0; "Fixture undone" }
            send(panel)
            button(panel, "apply").performClick(); idle()
            button(panel, "undoDraft").performClick(); idle()
            val reapply = button(panel, "proposalApply")
            assertTrue(reapply.isEnabled)
            state.draft = 7
            panel.refreshProposals(); idle()
            assertEquals(View.GONE, reapply.visibility)
            reapply.performClick(); idle()
            assertEquals(1, state.applied)
            state.draft = 0
            panel.refreshProposals(); idle()
            assertEquals(View.VISIBLE, reapply.visibility)
            state.draft = 8 // An external writer can race the last UI refresh.
            reapply.performClick(); idle()
            assertEquals(1, state.applied)
            assertEquals(8, state.draft)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            assertNull(ReflectionHelpers.getField<Any?>(panel, "pending"))
        }
    }

    @Test fun onlyTheLatestReplyKeepsAProposalAndAnExplanationRevokesItsPredecessor() {
        page(Workspace().apply { reusable = true }) { panel, state ->
            panel.setUndoAction({ state.draft > 0 }) { state.draft = 0; "Fixture undone" }
            send(panel)
            button(panel, "apply").performClick(); idle()
            button(panel, "undoDraft").performClick(); idle()
            val first = button(panel, "proposalApply")
            assertEquals(View.VISIBLE, first.visibility)
            send(panel)
            val second = button(panel, "proposalApply")
            assertNotSame(first, second)
            assertNull(first.parent)
            assertEquals(View.GONE, second.visibility)
            first.performClick(); idle()
            assertEquals(1, state.applied)
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            button(panel, "undoDraft").performClick(); idle()
            assertEquals(View.VISIBLE, second.visibility)
            state.changes = false
            send(panel)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            assertNull(ReflectionHelpers.getField<MaterialButton?>(panel, "proposalApply"))
            first.performClick(); second.performClick(); idle()
            assertEquals(2, state.applied)
            val persisted = appContext.getSharedPreferences("configuration_assistant_history", 0)
                .getString("history:layout", "")!!
            assertFalse(persisted.contains("privateDraft"))
            assertFalse(persisted.contains("fixture_write"))
        }
    }

    @Test fun cancelledOrClosedAvailabilityChecksCannotReviveTheLastReply() {
        listOf(false, true).forEach { close ->
            page(Workspace().apply { reusable = true }) { panel, state ->
                panel.setUndoAction({ state.draft > 0 }) { state.draft = 0; "Fixture undone" }
                send(panel)
                button(panel, "apply").performClick(); idle()
                val reapply = button(panel, "proposalApply")
                state.availabilityGate = CompletableDeferred()
                button(panel, "undoDraft").performClick(); idle()
                assertEquals(View.GONE, reapply.visibility)
                if (close) panel.close() else button(panel, "cancel").performClick()
                state.release(); idle()
                panel.refreshProposals(); idle()
                assertEquals(View.GONE, button(panel, "apply").visibility)
                assertNull(ReflectionHelpers.getField<Any?>(panel, "pending"))
                reapply.performClick(); idle()
                assertEquals(1, state.applied)
            }
        }
    }

    @Test fun genericUndoIsOneBusyTransactionAndFailureIsNeverReportedAsSuccess() {
        page { panel, state ->
            val release = CompletableDeferred<Unit>()
            var calls = 0
            panel.setUndoAction({ true }) {
                calls++
                release.await()
                error("Fixture undo failed")
            }
            button(panel, "undoDraft").performClick(); idle()
            assertEquals(1, calls)
            assertFalse(button(panel, "undoDraft").isEnabled)
            assertFalse(button(panel, "send").isEnabled)
            assertFalse(button(panel, "cancel").isEnabled)
            assertEquals(panel.context.getString(R.string.assistant_undoing),
                ReflectionHelpers.getField<TextView>(panel, "status").text.toString())
            button(panel, "cancel").performClick()
            button(panel, "undoDraft").performClick()
            send(panel)
            assertEquals(1, calls)
            assertEquals(0, state.captured)
            release.complete(Unit); idle()
            assertTrue(button(panel, "send").isEnabled)
            assertNotEquals(panel.context.getString(R.string.assistant_draft_undone),
                ReflectionHelpers.getField<TextView>(panel, "status").text.toString())
            panel.close()
            button(panel, "undoDraft").performClick(); idle()
            assertEquals(1, calls)
        }
    }

    @Test fun aChangedConnectionOrWorkspacePreventsApplyingAPreview() {
        page { panel, state ->
            send(panel)
            val previous = AssistantConfigStore.load()
            assertTrue(AssistantConfigStore.save(previous.copy(model = "changed-model"), null))
            button(panel, "apply").performClick(); idle()
            assertEquals(0, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
            AssistantConfigStore.approve(AssistantConfigStore.load())
            send(panel)
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            state.current = false
            button(panel, "apply").performClick(); idle()
            assertEquals(0, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
        }
    }
}
