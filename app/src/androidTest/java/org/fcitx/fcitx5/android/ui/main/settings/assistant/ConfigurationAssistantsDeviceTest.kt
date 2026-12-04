/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.ContextThemeWrapper
import android.os.SystemClock
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.input.config.UserConfigFiles
import org.fcitx.fcitx5.android.input.voice.js.JsVoiceSettingsStore
import org.fcitx.fcitx5.android.ui.main.settings.assistant.layout.LayoutAssistantWorkspace
import org.fcitx.fcitx5.android.ui.main.settings.behavior.TextKeyboardLayoutEditorActivity
import org.fcitx.fcitx5.android.ui.main.settings.behavior.data.LayoutDataManager
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorKeyPosition
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.KeyboardCanvasOverlay
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.KeyboardKeyInspector
import org.fcitx.fcitx5.android.ui.main.settings.behavior.preview.KeyboardPreviewManager
import org.fcitx.fcitx5.android.ui.main.settings.assistant.rime.RimeAssistantActivity
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

class ConfigurationAssistantsDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun <T> main(block: () -> T): T =
        FutureTask(block).also(instrumentation::runOnMainSync).get(30, TimeUnit.SECONDS)

    private fun await(message: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 45_000
        do {
            if (condition()) return
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < deadline)
        fail(message)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> field(owner: Any, name: String): T {
        val direct = owner.javaClass.declaredFields.firstOrNull { it.name == name }
        if (direct != null) {
            direct.isAccessible = true
            return direct.get(owner) as T
        }
        val suffix = name.replaceFirstChar { it.uppercase() }
        val getterName = "get" + suffix
        val getter = generateSequence(owner.javaClass) { it.superclass }
            .mapNotNull { type -> type.declaredMethods.firstOrNull { it.name == getterName && it.parameterCount == 0 } }
            .firstOrNull() ?: error("Missing test accessor")
        getter.isAccessible = true
        return getter.invoke(owner) as T
    }

    /** Replace only non-secret connection metadata, and restore it even after a failed fixture. */
    private fun isolateAssistantConnection(): () -> Unit {
        val owner = "configuration-assistants"
        val names = listOf("endpoint", "model", "protocol", "revision", "approved")
        val original = names.associateWith { JsVoiceSettingsStore.value(owner, it) }
        val restore = {
            val preferences = context.getSharedPreferences("js_voice_plugins", android.content.Context.MODE_PRIVATE)
            val editor = preferences.edit()
            names.forEach { name ->
                val key = JsVoiceSettingsStore.valueKey(owner, name)
                val value = original[name]
                if (value == null) editor.remove(key) else editor.putString(key, value)
            }
            check(editor.commit()) { "Cannot persist restored assistant connection metadata" }
            check(names.all { JsVoiceSettingsStore.value(owner, it) == original[it] }) {
                "Assistant connection metadata did not restore"
            }
        }
        try {
            JsVoiceSettingsStore.setValue(owner, "endpoint", "https://offline.invalid/v1")
            JsVoiceSettingsStore.setValue(owner, "model", "offline-device-fixture")
            JsVoiceSettingsStore.setValue(owner, "protocol", "chat")
            JsVoiceSettingsStore.setValue(owner, "revision", UUID.randomUUID().toString())
            AssistantConfigStore.approve(AssistantConfigStore.load())
        } catch (failure: Throwable) {
            restore()
            throw failure
        }
        return restore
    }

    /** Present a locally validated proposal through the same gated controls as a model reply. */
    private fun showOfflineProposal(panel: AssistantPanel, snapshot: AssistantSnapshot, proposal: AssistantProposal) {
        main {
            val gate = field<AssistantRequestGate>(panel, "gate")
            val ticket = gate.begin()
            val pendingType = AssistantPanel::class.java.declaredClasses.single { it.simpleName == "Pending" }
            val constructor = pendingType.declaredConstructors.single { it.parameterCount == 4 }
                .apply { isAccessible = true }
            val pending = constructor.newInstance(snapshot, proposal, ticket, AssistantConfigStore.load())
            AssistantPanel::class.java.getDeclaredMethod("showProposal", pendingType)
                .apply { isAccessible = true }.invoke(panel, pending)
        }
    }

    private fun views(root: View): List<View> = buildList {
        add(root)
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) addAll(views(root.getChildAt(index)))
        }
    }

    private fun actuallyVisible(view: View): Boolean {
        val visible = Rect()
        return view.isShown && view.getGlobalVisibleRect(visible) && visible.width() > 0 && visible.height() > 0
    }

    private fun assertComposerWithIme(activity: Activity, panel: AssistantPanel, additional: List<View> = emptyList()) {
        val input = field<TextInputEditText>(panel, "input")
        val send = field<MaterialButton>(panel, "send")
        main {
            input.requestFocus()
            val ime = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            ime.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
        await("The real input method did not become visible") {
            main { ViewCompat.getRootWindowInsets(activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
        }
        await("The composer is clipped or hidden behind the input method") {
            main {
                val decor = activity.window.decorView
                val insets = ViewCompat.getRootWindowInsets(decor) ?: return@main false
                val keyboardTop = decor.height - insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                (listOf(input, send) + additional).all { view ->
                    val visible = Rect()
                    val location = IntArray(2).also(view::getLocationOnScreen)
                    view.width > 0 && view.height > 0 && view.isShown && view.getGlobalVisibleRect(visible) && visible.height() == view.height &&
                        visible.width() == view.width && location[1] + view.height <= keyboardTop
                }
            }
        }
        val scroll = field<NestedScrollView>(panel, "viewport")
        main { scroll.fullScroll(View.FOCUS_UP) }
        instrumentation.waitForIdleSync()
        main {
            assertTrue("The send action must not move with conversation scrolling", actuallyVisible(send))
            val ime = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            ime.hideSoftInputFromWindow(input.windowToken, 0)
            input.clearFocus()
        }
        await("The input method did not hide") {
            main { ViewCompat.getRootWindowInsets(activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) != true }
        }
    }

    private fun alphabet(main: String, alt: String) = mutableMapOf<String, Any?>(
        "type" to "AlphabetKey", "main" to main, "alt" to alt, "width" to 1.0
    )

    private var previousPreviewTapCompletedAt = 0L

    private fun tapPreview(preview: NestedScrollView, overlay: KeyboardCanvasOverlay, position: EditorKeyPosition) {
        // Programmatic tab changes emit no pointer events between these independent taps.
        // Keep the platform from treating the second tap as a double tap on the canvas.
        val remaining = previousPreviewTapCompletedAt + android.view.ViewConfiguration.getDoubleTapTimeout() + 1 -
            SystemClock.uptimeMillis()
        if (remaining > 0) SystemClock.sleep(remaining)
        instrumentation.waitForIdleSync()
        val (screenX, screenY) = main {
            val bounds = android.graphics.RectF(overlay.boundsProvider().single { it.position == position }.rect)
            val visible = Rect()
            assertTrue(overlay.getLocalVisibleRect(visible) && bounds.intersect(android.graphics.RectF(visible)))
            val overlayOrigin = IntArray(2).also(overlay::getLocationOnScreen)
            val x = bounds.centerX() + overlayOrigin[0]
            val y = bounds.centerY() + overlayOrigin[1]
            val viewport = Rect()
            assertTrue(preview.getGlobalVisibleRect(viewport) && viewport.contains(x.toInt(), y.toInt()))
            x to y
        }
        shell("input tap ${screenX.toInt()} ${screenY.toInt()}")
        previousPreviewTapCompletedAt = SystemClock.uptimeMillis()
        instrumentation.waitForIdleSync()
    }

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }

    private fun awaitDraw(view: View) {
        val drawn = CountDownLatch(1)
        val observer = main { view.viewTreeObserver }
        val listener = object : android.view.ViewTreeObserver.OnDrawListener {
            override fun onDraw() {
                drawn.countDown()
            }
        }
        main {
            observer.addOnDrawListener(listener)
            view.invalidate()
        }
        assertTrue("The assistant preview did not draw", drawn.await(10, TimeUnit.SECONDS))
        main {
            if (observer.isAlive) observer.removeOnDrawListener(listener)
        }
        instrumentation.waitForIdleSync()
    }

    private fun savePreviewEvidence(view: View, profile: String) {
        val parent = File(requireNotNull(context.getExternalFilesDir(null)),
            "test-evidence/configuration-assistants/" + profile)
        check(parent.isDirectory || parent.mkdirs())
        val preview = main {
            assertTrue("The proposal view is not attached to the visible assistant", view.isShown)
            assertTrue("The proposal view has no measured size", view.width > 0 && view.height > 0)
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        try {
            val image = File(parent, "layout-proposal-preview.png")
            check(image.createNewFile())
            image.outputStream().use { check(preview.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { preview.recycle() }

        val screen = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            val image = File(parent, "layout-proposal-screen.png")
            check(image.createNewFile())
            image.outputStream().use { check(screen.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { screen.recycle() }
    }
    private fun saveScreenEvidence(profile: String, state: String) {
        val parent = File(requireNotNull(context.getExternalFilesDir(null)),
            "test-evidence/configuration-assistants/" + profile)
        check(parent.isDirectory || parent.mkdirs())
        val screen = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            val image = File(parent, "layout-preview-" + state + ".png")
            check(image.createNewFile())
            image.outputStream().use { check(screen.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { screen.recycle() }
    }

    private fun assertDiffColors(root: View) {
        val code = views(root).filterIsInstance<TextView>().single { text ->
            (text.text as? Spanned)?.let { source ->
                source.getSpans(0, source.length, AssistantMarkdownView.DiffLineBackgroundSpan::class.java).isNotEmpty()
            } == true
        }
        val source = code.text as Spanned
        val rows = source.getSpans(0, source.length, AssistantMarkdownView.DiffLineBackgroundSpan::class.java)
        assertTrue("Deleted source rows need their own background", rows.any { source[source.getSpanStart(it)] == '-' })
        assertTrue("Added source rows need their own background", rows.any { source[source.getSpanStart(it)] == '+' })
        assertTrue("Diff rows must retain independently colored syntax", source.getSpans(0, source.length,
            ForegroundColorSpan::class.java).map { it.foregroundColor }.distinct().size >= 3)
    }

    /** Native Android rendering of demo-only content, without changing the device theme or clipboard. */
    private fun saveDiffThemeEvidence(source: String, language: String, profile: String) {
        val parent = File(requireNotNull(context.getExternalFilesDir(null)),
            "test-evidence/configuration-assistants/" + profile)
        check(parent.isDirectory || parent.mkdirs())
        for ((name, theme) in listOf("light" to R.style.Theme_FcitxSettings_Base_Light,
            "dark" to R.style.Theme_FcitxSettings_Base_Dark)) {
            val bitmap = main {
                val view = AssistantMarkdownView(ContextThemeWrapper(context, theme)).apply { setDiff(source, language) }
                view.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                assertDiffColors(view)
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            }
            try {
                val image = File(parent, "diff-" + language + "-" + name + ".png")
                check(image.createNewFile())
                image.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }

    @Test fun layoutTabReturnsToSameKeyAndOfflineProposalPreviewsAppliesAndUndoesWithoutSaving() {
        check(context.packageName.endsWith(".debug"))
        val profile = "assistant-device-" + UUID.randomUUID()
        check(UserConfigFiles.normalizeTextKeyboardLayoutProfile(profile) == profile)
        val file = requireNotNull(UserConfigFiles.textKeyboardLayoutJson(profile))
        check(!file.exists())
        val bytes = LayoutDataManager(context).apply {
            entries["rime"] = mutableListOf(mutableListOf(alphabet("a", "A"), alphabet("b", "B")))
        }.exportCurrentJsonCompact().toByteArray(Charsets.UTF_8)
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        check(file.createNewFile())
        var page: TextKeyboardLayoutEditorActivity? = null
        var proposalNeedsUndo = false
        val restoreConnection = isolateAssistantConnection()
        try {
            file.writeBytes(bytes)
            val opened = instrumentation.startActivitySync(Intent(context, TextKeyboardLayoutEditorActivity::class.java)
                .putExtra(TextKeyboardLayoutEditorActivity.EXTRA_INITIAL_PROFILE, profile)
                .putExtra(TextKeyboardLayoutEditorActivity.EXTRA_INITIAL_LAYOUT, "rime")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)) as TextKeyboardLayoutEditorActivity
            page = opened
            val root = opened.window.decorView as ViewGroup
            val preview = main { opened.findViewById<NestedScrollView>(R.id.layout_editor_preview_scroll) }
            val overlay = main { views(root).filterIsInstance<KeyboardCanvasOverlay>().single() }
            val inspector = main { views(root).filterIsInstance<KeyboardKeyInspector>().single() }
            val tabs = main { field<TabLayout>(opened, "viewTabs") }
            val data = field<LayoutDataManager>(opened, "dataManager")
            val selectedPositions = java.util.Collections.synchronizedList(mutableListOf<EditorKeyPosition>())
            val touchEvents = java.util.Collections.synchronizedList(mutableListOf<String>())
            main {
                overlay.setOnTouchListener { _, event ->
                    val hit = overlay.boundsProvider().firstOrNull { it.rect.contains(event.x, event.y) }?.position
                    touchEvents += "action=${event.actionMasked}, time=${event.eventTime}, hit=$hit, layoutPending=${overlay.isLayoutRequested}"
                    false
                }
                val select = overlay.onSelect
                overlay.onSelect = { position ->
                    selectedPositions += position
                    select(position)
                }
            }

            await("Inactive layout fixture did not render its keyboard") {
                main { opened.hasWindowFocus() && overlay.boundsProvider().size == 2 }
            }
            tapPreview(preview, overlay, EditorKeyPosition(0, 0))
            await("The fixture key inspector did not open") {
                main {
                    field<EditorKeyPosition?>(opened, "selectedKey") != null && inspector.isShown &&
                        views(inspector).filterIsInstance<TextInputLayout>().any { it.editText?.text?.toString() == "a" }
                }
            }

            main { tabs.getTabAt(2)!!.select() }
            await("The layout assistant tab did not become visible with its live keyboard preview") {
                main { tabs.selectedTabPosition == 2 && field<AssistantPanel>(opened, "layoutAssistantPanel").isShown && actuallyVisible(preview) }
            }
            main { tabs.getTabAt(1)!!.select() }
            await("The structure tab did not become active") { main { tabs.selectedTabPosition == 1 } }
            tapPreview(preview, overlay, EditorKeyPosition(0, 0))
            try {
                await("Tapping the already selected key did not return to its KEY editor") {
                    main {
                        tabs.selectedTabPosition == 0 && field<EditorKeyPosition?>(opened, "selectedKey") != null && inspector.isShown &&
                            views(inspector).filterIsInstance<TextInputLayout>().any { it.editText?.text?.toString() == "a" }
                    }
                }
            } catch (failure: AssertionError) {
                val pageState = main {
                    "tab=${tabs.selectedTabPosition}, editor=${field<Any>(opened, "editorPanel")}, " +
                        "selected=${field<EditorKeyPosition?>(opened, "selectedKey")}, " +
                        "inspectorVisibility=${inspector.visibility}, inspectorShown=${inspector.isShown}, " +
                        "fields=${views(inspector).filterIsInstance<TextInputLayout>().map { it.editText?.text?.toString() }}"
                }
                val taps = synchronized(selectedPositions) { selectedPositions.toList() }
                val touches = synchronized(touchEvents) { touchEvents.toList() }
                throw AssertionError("${failure.message}; state=[$pageState]; canvasSelectionCallbacks=$taps; touches=$touches", failure)
            }

            main { tabs.getTabAt(2)!!.select() }
            await("The assistant workspace and live preview did not return after tab navigation") {
                main { tabs.selectedTabPosition == 2 && field<AssistantPanel>(opened, "layoutAssistantPanel").isShown && actuallyVisible(preview) }
            }
            val workspace = field<LayoutAssistantWorkspace>(opened, "layoutAssistantWorkspace")
            val previewManager = main { field<KeyboardPreviewManager>(opened, "previewManager") }
            val keyboardBeforeApply = main { requireNotNull(field<View?>(previewManager, "previewKeyboard")) }
            assertTrue("The same live keyboard preview must remain displayed", main { actuallyVisible(keyboardBeforeApply) })
            val snapshot = runBlocking { workspace.capture() }
            val response = buildJsonObject {
                put("message", "Change the isolated fixture's alternate character.")
                put("operations", buildJsonArray {
                    add(buildJsonObject {
                        put("type", "update_key"); put("row", 0); put("column", 0)
                        put("set", buildJsonObject { put("alt", "C") })
                    })
                })
            }
            val proposal = requireNotNull(runBlocking { workspace.propose(response, snapshot) })
            val renderedPreview = requireNotNull(proposal.preview)
            val panel = field<AssistantPanel>(opened, "layoutAssistantPanel")
            assertComposerWithIme(opened, panel)
            val assistantPageScroll = field<NestedScrollView>(panel, "viewport")
            val proposalHost = field<LinearLayout>(panel, "proposalView")
            showOfflineProposal(panel, snapshot, proposal)
            main { assertDiffColors(proposalHost) }
            saveDiffThemeEvidence(proposal.diff, "json", profile)
            val primaryApply = field<MaterialButton>(panel, "apply")
            main {
                assertEquals("Only the footer may offer initial apply", 1, views(panel).filterIsInstance<MaterialButton>()
                    .count { it.isShown && it.text.toString() == opened.getString(R.string.assistant_apply) })
                assertTrue("The proposal reply must not duplicate the initial apply button", views(proposalHost)
                    .filterIsInstance<MaterialButton>().none { it.isShown })
                assistantPageScroll.post { assistantPageScroll.fullScroll(View.FOCUS_DOWN) }
            }
            await("The detached workspace proposal preview was not actually visible") {
                main { actuallyVisible(renderedPreview) }
            }
            val previewLabels = main {
                views(renderedPreview).filterIsInstance<TextView>().map { it.text.toString() }.toSet()
            }
            assertTrue("The before label is missing from the proposal", opened.getString(R.string.layout_assistant_before) in previewLabels)
            assertTrue("The after label is missing from the proposal", opened.getString(R.string.layout_assistant_after) in previewLabels)
            val previewFrames = main {
                views(renderedPreview).filterIsInstance<FrameLayout>().filter { it.tag is KeyboardPreviewManager }
            }
            assertEquals("The proposal must render both before and after keyboards", 2, previewFrames.size)
            await("The before/after keyboard previews did not finish layout") {
                main {
                    previewFrames.all { frame ->
                        val keyboard = field<View?>(frame.tag as KeyboardPreviewManager, "previewKeyboard")
                        keyboard != null && keyboard.isShown && keyboard.width > 0 && keyboard.height > 0
                    }
                }
            }
            awaitDraw(renderedPreview)
            savePreviewEvidence(renderedPreview, profile)

            assertEquals("A", data.entries.getValue("rime")[0][0]["alt"])
            proposalNeedsUndo = true
            main { assertTrue("The footer must apply the reviewed proposal", primaryApply.performClick()) }
            await("Applying the offline proposal did not rebuild the visible live keyboard") {
                main {
                    val current = field<View?>(previewManager, "previewKeyboard")
                    current != null && current !== keyboardBeforeApply && actuallyVisible(preview)
                }
            }
            val keyboardAfterApply = main { requireNotNull(field<View?>(previewManager, "previewKeyboard")) }
            main { assistantPageScroll.scrollTo(0, 0) }
            await("The live keyboard did not remain visible after applying the proposal") { main { actuallyVisible(keyboardAfterApply) } }
            awaitDraw(keyboardAfterApply)
            saveScreenEvidence(profile, "after-apply")
            assertEquals("C", main { data.entries.getValue("rime")[0][0]["alt"] })
            assertArrayEquals("Assistant proposal must remain an in-memory draft", bytes, file.readBytes())

            val undo = field<View>(panel, "undoDraft")
            assertTrue("The assistant footer must offer undo for the applied draft", main { undo.isEnabled && actuallyVisible(undo) })
            main {
                val input = field<TextInputEditText>(panel, "input")
                input.setText("A long draft question that must wrap without covering the bottom actions.\n".repeat(12))
                input.setSelection(input.text!!.length)
            }
            assertComposerWithIme(opened, panel, listOf(undo))
            main { assertTrue(undo.performClick()) }
            await("One undo did not restore the draft and refresh the live keyboard") {
                main {
                    data.entries.getValue("rime")[0][0]["alt"] == "A" &&
                        field<View?>(previewManager, "previewKeyboard")?.let { it !== keyboardAfterApply && actuallyVisible(preview) } == true
                }
            }
            val keyboardAfterUndo = main { requireNotNull(field<View?>(previewManager, "previewKeyboard")) }
            awaitDraw(keyboardAfterUndo)
            saveScreenEvidence(profile, "after-undo")
            assertArrayEquals("Undo must not persist the isolated draft", bytes, file.readBytes())
            assertFalse("One bottom undo must consume the whole assistant proposal", main { undo.isEnabled })
            proposalNeedsUndo = false
            await("The last reply did not offer re-apply after undo") {
                main { views(proposalHost).filterIsInstance<MaterialButton>().any {
                    it.isShown && it.isEnabled && it.text.toString() == opened.getString(R.string.assistant_reapply)
                } }
            }
            val reapply = main { views(proposalHost).filterIsInstance<MaterialButton>().single {
                it.text.toString() == opened.getString(R.string.assistant_reapply)
            } }
            main {
                assertEquals("Do not duplicate re-apply in the footer", View.GONE, primaryApply.visibility)
                reapply.requestRectangleOnScreen(Rect(0, 0, reapply.width, reapply.height), true)
            }
            await("The reply re-apply action is not reachable") { main { actuallyVisible(reapply) } }
            saveScreenEvidence(profile, "reapply-available")
            proposalNeedsUndo = true
            main { assertTrue(reapply.performClick()) }
            await("Re-apply did not restore the reviewed change") { main {
                data.entries.getValue("rime")[0][0]["alt"] == "C" && undo.isEnabled
            } }
            assertArrayEquals("Re-apply must remain an in-memory draft", bytes, file.readBytes())
            saveScreenEvidence(profile, "after-reapply")
            main { assertTrue(undo.performClick()) }
            await("The re-applied proposal was not one undoable draft operation") {
                main { data.entries.getValue("rime")[0][0]["alt"] == "A" && !undo.isEnabled }
            }
            proposalNeedsUndo = false
        } finally {
            try {
                page?.let { opened ->
                    if (proposalNeedsUndo && !opened.isFinishing && !opened.isDestroyed) {
                        runCatching {
                            main {
                                val undo = field<View>(opened, "undoButton")
                                if (undo.isEnabled) undo.performClick()
                            }
                            instrumentation.waitForIdleSync()
                        }
                    }
                    main { if (!opened.isFinishing && !opened.isDestroyed) opened.finish() }
                    instrumentation.waitForIdleSync()
                }
                if (file.exists()) assertTrue("The test may delete only its unique fixture", file.delete())
            } finally { restoreConnection() }
        }
    }

    @Test fun rimeAssistantLoadsCurrentTargetAndConnectionFoldReturnsWithoutNetwork() {
        val intent = Intent(context, RimeAssistantActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        var page: RimeAssistantActivity? = null
        val restoreConnection = isolateAssistantConnection()
        try {
            val opened = instrumentation.startActivitySync(intent) as RimeAssistantActivity
            page = opened
            val target = field<com.google.android.material.textview.MaterialTextView>(opened, "targetLabel")
            await("Rime assistant did not finish its read-only current-target load") {
                main { field<AssistantPanel?>(opened, "panel") != null && actuallyVisible(target) }
            }
            val panel = requireNotNull(field<AssistantPanel?>(opened, "panel"))
            val configure = field<MaterialButton>(panel, "configure")
            val configuration = field<LinearLayout>(panel, "configuration")
            val key = field<TextInputEditText>(panel, "key")
            val cancel = field<MaterialButton>(panel, "cancel")

            assertTrue("Rime assistant panel is not displayed", main { actuallyVisible(panel) })
            assertTrue("The current-directory target label is not displayed", main { actuallyVisible(target) })
            main { assertTrue(configure.performClick()) }
            await("Connection fields did not open in the Rime assistant") {
                main { configuration.visibility == View.VISIBLE && configuration.width > 0 && configuration.height > 0 }
            }
            main { configuration.requestRectangleOnScreen(Rect(0, 0, configuration.width, configuration.height), true) }
            await("Connection fields are not actually visible on screen") { main { actuallyVisible(configuration) } }
            main { key.requestRectangleOnScreen(Rect(0, 0, key.width, key.height), true) }
            await("The credential input is not on screen") { main { actuallyVisible(key) } }
            main {
                assertTrue("A saved key must never be read back into the UI", key.text.isNullOrEmpty())
                assertFalse("The idle assistant unexpectedly enabled cancel", cancel.isEnabled)
                assertTrue(configure.performClick())
            }
            await("Connection fields did not fold closed") { main { configuration.visibility == View.GONE } }
            assertComposerWithIme(opened, panel)
            val yamlDiff = """
                --- assistant-demo.yaml
                +++ assistant-demo.yaml
                @@ -1,7 +1,7 @@
                 # 独立显示示例，不写入用户配置
                 assistant_demo:
                   title: "差异示例"
                -  enabled: false
                +  enabled: true
                -  limit: 5 # 示例数量
                +  limit: 9 # 示例数量
                   styles: ["light", "dark"]
                   expression: 'a # b'
            """.trimIndent()
            saveDiffThemeEvidence(yamlDiff, "yaml", "assistant-colors-device-" + UUID.randomUUID())
            main { opened.onBackPressedDispatcher.onBackPressed() }
            await("Back did not close the Rime assistant page") { main { opened.isFinishing || opened.isDestroyed } }
        } finally {
            try {
                page?.let { opened ->
                    main { if (!opened.isFinishing && !opened.isDestroyed) opened.finish() }
                    instrumentation.waitForIdleSync()
                }
            } finally { restoreConnection() }
        }
    }
}
