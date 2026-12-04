/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.common.MaterialSpinner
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
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w600dp-h1200dp-mdpi", application = FcitxApplication::class, shadows = [EditorApplicationShadow::class,
    AssistantSecretCryptoShadow::class, AssistantPanelClientShadow::class])
class AssistantPanelViewportTest {
    private class Workspace : AssistantWorkspace {
        override val kind = "rime"
        val snapshot = AssistantSnapshot("fixture-profile", "fixture-revision", buildJsonObject {})
        var captureGate: CompletableDeferred<Unit>? = null
        var captured = 0
        var applied = 0
        var diff = "- before\n+ after"
        override suspend fun capture(): AssistantSnapshot {
            captured++
            captureGate?.let { withContext(NonCancellable) { it.await() } }
            return snapshot
        }
        override suspend fun isCurrent(snapshot: AssistantSnapshot) = snapshot == this.snapshot
        override suspend fun systemPrompt() = "Fixture workspace"
        override suspend fun read(requests: JsonArray, snapshot: AssistantSnapshot): JsonObject = error("No read expected")
        override suspend fun propose(response: JsonObject, snapshot: AssistantSnapshot) =
            AssistantProposal("Fixture change", diff) { applied++; "Applied fixture" }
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
    private fun field(panel: AssistantPanel, name: String): EditText = ReflectionHelpers.getField(panel, name)
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun layout(panel: AssistantPanel, width: Int = 600, height: Int = 360) {
        panel.layoutParams = panel.layoutParams.apply { this.width = width; this.height = height }
        idle()
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        panel.layout(0, 0, width, height)
    }
    private fun page(fontScale: Float = 1f, workspace: Workspace = Workspace(),
        block: (AssistantPanel, Workspace) -> Unit) {
        val controller = Robolectric.buildActivity(Activity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_FcitxSettings_Base_Light)
        controller.setup()
        val configuration = Configuration(activity.resources.configuration).apply { this.fontScale = fontScale }
        val context = ContextThemeWrapper(activity.createConfigurationContext(configuration), R.style.Theme_FcitxSettings_Base_Light)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val panel = AssistantPanel(context, scope, workspace)
        val noNetwork = OkHttpClient.Builder().addInterceptor { error("Panel viewport fixture attempted a network request") }.build()
        ReflectionHelpers.setField(panel, "client", AssistantClient(client = noNetwork))
        activity.setContentView(panel)
        try { block(panel, workspace) }
        finally {
            panel.close(); workspace.captureGate?.complete(Unit); scope.cancel(); idle()
            controller.pause().stop().destroy()
        }
    }
    private fun namedButton(view: View, label: Int): MaterialButton {
        val name = view.context.getString(label)
        fun find(candidate: View): MaterialButton? {
            if (candidate is MaterialButton && candidate.text.toString() == name) return candidate
            if (candidate is ViewGroup) for (index in 0 until candidate.childCount)
                find(candidate.getChildAt(index))?.let { return it }
            return null
        }
        return requireNotNull(find(view)) { "Button $name missing" }
    }
    private fun assertFullyVisible(panel: AssistantPanel, view: View) {
        val visible = Rect()
        assertTrue("Control has no visible rectangle", view.getGlobalVisibleRect(visible))
        val position = IntArray(2).also(view::getLocationOnScreen)
        assertEquals("The control is clipped", Rect(position[0], position[1],
            position[0] + view.width, position[1] + view.height), visible)
        val panelArea = Rect().also { assertTrue(panel.getGlobalVisibleRect(it)) }
        assertTrue("The control lies outside the panel", panelArea.contains(visible))
    }
    private fun touch(panel: AssistantPanel, view: View) {
        assertTrue(view.isEnabled)
        val transcript: ScrollView = ReflectionHelpers.getField(panel, "transcriptViewport")
        var ancestor: android.view.ViewParent? = view.parent
        while (ancestor != null && ancestor !== transcript) ancestor = ancestor.parent
        if (ancestor === transcript) {
            val viewport: ScrollView = ReflectionHelpers.getField(panel, "viewport")
            val content = viewport.getChildAt(0) as ViewGroup
            val target = Rect(0, 0, view.width, view.height)
            content.offsetDescendantRectToMyCoords(view, target)
            // Keep configuration controls on the outer short-window scrolling path.
            viewport.requestChildRectangleOnScreen(content, target, true)
        } else {
            view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), false)
        }
        idle()
        assertFullyVisible(panel, view)
        val panelPosition = IntArray(2).also(panel::getLocationOnScreen)
        val position = IntArray(2).also(view::getLocationOnScreen)
        val x = position[0] - panelPosition[0] + view.width / 2f
        val y = position[1] - panelPosition[1] + view.height / 2f
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(now, now + 32, MotionEvent.ACTION_UP, x, y, 0)
        try {
            assertTrue("Touch down did not reach the control", panel.dispatchTouchEvent(down))
            assertTrue("Touch up did not reach the control", panel.dispatchTouchEvent(up))
        } finally { down.recycle(); up.recycle() }
        idle()
    }
    private fun parcelCopy(state: Bundle): Bundle {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(state); parcel.setDataPosition(0)
            requireNotNull(parcel.readBundle(AssistantPanel::class.java.classLoader))
        } finally { parcel.recycle() }
    }

    @Test fun shortLargeFontWindowAllowsTouchingConfigurationSaveSendAndBusyCancel() {
        val workspace = Workspace().apply { captureGate = CompletableDeferred() }
        page(fontScale = 2f, workspace = workspace) { panel, state ->
            layout(panel, height = 260)
            touch(panel, button(panel, "configure"))
            field(panel, "endpoint").setText("https://saved.example/v1")
            field(panel, "model").setText("saved-by-visible-touch")
            layout(panel, height = 260)
            touch(panel, namedButton(panel, R.string.assistant_save_connection))
            assertEquals("saved-by-visible-touch", AssistantConfigStore.load().model)
            AssistantConfigStore.approve(AssistantConfigStore.load())
            field(panel, "input").setText("Request while the window is short")
            layout(panel, height = 260)
            touch(panel, button(panel, "send"))
            assertEquals(1, state.captured)
            assertTrue(button(panel, "cancel").isEnabled)
            layout(panel, height = 260)
            touch(panel, button(panel, "cancel"))
            state.captureGate?.complete(Unit); idle()
            assertEquals(0, AssistantPanelClientShadow.calls)
            assertEquals(0, state.applied)
            assertTrue(button(panel, "send").isEnabled)
        }
    }

    @Test fun shortLargeFontWindowKeepsARealLongProposalAndItsApplyButtonReachableByTouch() {
        val workspace = Workspace().apply { diff = (1..160).joinToString("\n") { "+ fixture change $it" } }
        page(fontScale = 2f, workspace = workspace) { panel, state ->
            field(panel, "input").setText("Create a long preview")
            button(panel, "send").performClick(); idle()
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            layout(panel, height = 260)
            val transcriptViewport: ScrollView = ReflectionHelpers.getField(panel, "transcriptViewport")
            assertFalse("Only the outer viewport may scroll in a short window", transcriptViewport.canScrollVertically(1))
            assertFalse(transcriptViewport.canScrollVertically(-1))
            touch(panel, button(panel, "apply"))
            assertEquals(1, state.applied)
            assertEquals(View.GONE, button(panel, "apply").visibility)
        }
    }

    @Test fun growingFromAShortWindowRestoresAUsefulTranscriptAndVisibleComposer() {
        AssistantHistory(appContext, "rime").append("Stored request", (1..160).joinToString("\n") { "Stored answer line $it" })
        page { panel, _ ->
            layout(panel, height = 260)
            layout(panel, height = 1000)
            val viewport: ScrollView = ReflectionHelpers.getField(panel, "viewport")
            val transcriptViewport: ScrollView = ReflectionHelpers.getField(panel, "transcriptViewport")
            assertTrue(transcriptViewport.height >= 140)
            assertTrue("History must retain its own scroll range in a tall window", transcriptViewport.canScrollVertically(1))
            assertFalse("The outer viewport must not also scroll", viewport.canScrollVertically(1))
            assertFalse(viewport.canScrollVertically(-1))
            assertFullyVisible(panel, field(panel, "input"))
            assertFullyVisible(panel, button(panel, "send"))
        }
    }

    @Test fun lateRecreatedPanelRestoresOnlyNonSecretDraftsAndNeverRestoresAProposal() {
        lateinit var saved: Bundle
        val connection = AssistantConfigStore.load()
        page { panel, workspace ->
            field(panel, "input").setText("Create a fixture proposal")
            button(panel, "send").performClick(); idle()
            assertEquals(View.VISIBLE, button(panel, "apply").visibility)
            assertEquals(0, workspace.applied)
            button(panel, "configure").performClick()
            field(panel, "endpoint").setText("https://draft.example/v1")
            field(panel, "model").setText("unsaved-model")
            field(panel, "key").setText("must-not-enter-state")
            val protocol: MaterialSpinner = ReflectionHelpers.getField(panel, "protocol")
            protocol.setSelection(2)
            field(panel, "input").setText("Unsent request draft")
            saved = parcelCopy(panel.saveUiState())
            assertEquals(setOf("request", "endpoint", "model", "protocol", "configurationExpanded"), saved.keySet())
            assertFalse(saved.keySet().any { saved.get(it).toString().contains("must-not-enter-state") })
        }
        val callsBeforeRecreation = AssistantPanelClientShadow.calls
        page { panel, workspace ->
            // Rime creates its panel after asynchronous target capture, later than framework view restoration.
            layout(panel)
            panel.restoreUiState(saved)
            assertEquals("Unsent request draft", field(panel, "input").text.toString())
            assertEquals("https://draft.example/v1", field(panel, "endpoint").text.toString())
            assertEquals("unsaved-model", field(panel, "model").text.toString())
            val protocol: MaterialSpinner = ReflectionHelpers.getField(panel, "protocol")
            assertEquals(2, protocol.selectedItemPosition)
            val configuration: LinearLayout = ReflectionHelpers.getField(panel, "configuration")
            assertEquals(View.VISIBLE, configuration.visibility)
            assertEquals("", field(panel, "key").text.toString())
            assertEquals(View.GONE, button(panel, "apply").visibility)
            button(panel, "apply").performClick(); idle()
            assertEquals(0, workspace.applied)
            assertEquals(0, workspace.captured)
            assertEquals(callsBeforeRecreation, AssistantPanelClientShadow.calls)
            assertEquals(connection, AssistantConfigStore.load())
            assertTrue(AssistantConfigStore.authorized(connection))
        }
    }

    @Test fun collapsedConnectionDraftSurvivesRecreationAndReopeningWithoutSavingIt() {
        lateinit var saved: Bundle
        val connection = AssistantConfigStore.load()
        page { panel, _ ->
            button(panel, "configure").performClick()
            field(panel, "model").setText("collapsed-unsaved-model")
            field(panel, "key").setText("unsaved-key")
            button(panel, "configure").performClick()
            saved = parcelCopy(panel.saveUiState())
        }
        page { panel, _ ->
            panel.restoreUiState(saved)
            val configuration: LinearLayout = ReflectionHelpers.getField(panel, "configuration")
            assertEquals(View.GONE, configuration.visibility)
            button(panel, "configure").performClick()
            assertEquals("collapsed-unsaved-model", field(panel, "model").text.toString())
            assertEquals("", field(panel, "key").text.toString())
            assertEquals(connection, AssistantConfigStore.load())
            assertEquals(0, AssistantPanelClientShadow.calls)
        }
    }
}
