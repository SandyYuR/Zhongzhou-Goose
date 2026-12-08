/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.Trace
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.navigation.fragment.NavHostFragment
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.fcitx.fcitx5.android.BuildConfig
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.daemon.FcitxConnection
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.data.theme.ThemePreset
import org.fcitx.fcitx5.android.input.AutoScaleTextView
import org.fcitx.fcitx5.android.input.BaseInputView
import org.fcitx.fcitx5.android.input.candidates.floating.FloatingCandidatesMode
import org.fcitx.fcitx5.android.input.config.ConfigProvider
import org.fcitx.fcitx5.android.input.config.ConfigProviders
import org.fcitx.fcitx5.android.input.config.UserConfigFiles
import org.fcitx.fcitx5.android.input.keyboard.CustomGestureView
import org.fcitx.fcitx5.android.input.keyboard.TextKeyboard
import org.fcitx.fcitx5.android.ui.main.MainActivity
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.behavior.TextKeyboardLayoutEditorActivity
import org.fcitx.fcitx5.android.ui.main.settings.im.RimeImportActivity
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier
import java.security.MessageDigest
import java.util.Collections
import java.util.IdentityHashMap
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Dedicated measurement overlay; do not add to the ordinary frontend suite.
 * Build the SAME file against both products. Run each method with am instrument -e class
 * org.fcitx.fcitx5.android.core.ControlPlaneWorkloadTest#METHOD -e expectedCommit SHA.
 * Prerequisites: CandidateTapTest.prepare, its neutral BenchHost, active candidate-bench,
 * the existing enabled Debug IME, and API 29+. No installation/reset/fixture extraction here.
 * Optional runId labels the unique report; traceMode must be supplied as trace or no-trace.
 * Reports are app files/control-plane-METHOD-RUNID.json (also returned as instrumentation status).
 * Callback times use elapsedRealtimeNanos. PreDraw/draw are observations, NOT presentation.
 * The visible observer polls a predicate on frames; it never injects an extra warm-up key.
 * Identity changes are NOT parse counts. API overlap is NOT evidence of stage/owner overlap.
 */
class ControlPlaneWorkloadTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val host = "io.github.sandyyur.inputbench"
    private fun now() = SystemClock.elapsedRealtimeNanos()
    private fun shell(command: String) = ins.uiAutomation.executeShellCommand(command).use {
        java.io.FileInputStream(it.fileDescriptor).bufferedReader().readText().trim()
    }
    private fun <T> main(block: () -> T): T {
        var value: T? = null
        var failure: Throwable? = null
        ins.runOnMainSync { try { value = block() } catch (error: Throwable) { failure = error } }
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST") return value as T
    }
    private suspend fun await(label: String, timeout: Long = 30_000, predicate: () -> Boolean) {
        withTimeout(timeout) { while (!predicate()) delay(10) }
        check(predicate()) { label }
    }
    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(descendants(view.getChildAt(i)))
    }
    private fun ime(): BaseInputView? = WindowInspector.getGlobalWindowViews().asSequence()
        .flatMap(::descendants).filterIsInstance<BaseInputView>().firstOrNull { it.isShown }
    private fun key(text: String): View? {
        val root = ime() ?: return null
        val label = descendants(root).filterIsInstance<AutoScaleTextView>().firstOrNull {
            it.isShown && (it.text.toString().trim().equals(text, true) ||
                (text == "你" && it.text.toString().trim().startsWith(text)))
        } ?: return null
        var view: View = label
        while (view !is CustomGestureView && view.parent is View && view.parent !== root) view = view.parent as View
        return view
    }
    private fun field(instance: Any, name: String): Any? {
        var type: Class<*>? = if (instance is Class<*>) instance else instance.javaClass
        while (type != null) {
            val found = type.declaredFields.firstOrNull { it.name == name || it.name == name + "\$delegate" }
            if (found != null) {
                found.isAccessible = true
                val value = found.get(if (Modifier.isStatic(found.modifiers)) null else instance)
                return if (found.name.endsWith("\$delegate")) (value as Lazy<*>).value else value
            }
            type = type.superclass
        }
        error("Missing reflection field " + name + " in " + instance.javaClass.name)
    }
    private fun identity(value: Any?): Any = value?.let(System::identityHashCode) ?: JSONObject.NULL
    private fun hash(file: File): String = file.inputStream().use { stream ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        while (true) { val count = stream.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private fun decodeHex(value: String): String {
        require(value.length % 2 == 0)
        return value.chunked(2).map { it.toInt(16).toByte() }.toByteArray().toString(Charsets.UTF_8)
    }
    private suspend fun FcitxConnection.profiles(): RawConfig = runOnReady {
        getAddonSubConfig("rime", "profile-manager").let { it.findByName("cfg") ?: it }
    }
    private fun paths(config: RawConfig): Map<String, String> = config["PathsV2"].value.lineSequence()
        .filter(String::isNotBlank).associate { line ->
            val pieces = line.split('|'); require(pieces.size == 2)
            decodeHex(pieces[0]) to decodeHex(pieces[1])
        }

    private class Target(val view: View, val bounds: Rect)
    private class Touch(val label: String, val target: Target, val planned: Long) {
        val location = IntArray(2)
        @Volatile var injected = 0L
        @Volatile var released = 0L
        @Volatile var downReturned = 0L
        @Volatile var upReturned = 0L
        @Volatile var received = 0L
        @Volatile var upReceived = 0L
        @Volatile var dispatchReturned = 0L
        @Volatile var hit = false
        val done = CountDownLatch(1)
        fun json() = JSONObject().put("key", label).put("planned_down_ns", planned)
            .put("planned_up_ns", planned + 20_000_000L).put("inject_down_ns", injected)
            .put("inject_up_ns", released).put("inject_down_return_ns", downReturned)
            .put("inject_up_return_ns", upReturned).put("dispatch_down_ns", received)
            .put("dispatch_up_ns", upReceived).put("dispatch_return_ns", dispatchReturned)
            .put("geometry_valid", hit).put("hold_ns", released - injected)
    }

    private inner class Probe(val scenario: String, val scope: CoroutineScope) {
        val runId = (args.getString("runId") ?: now().toString()).also {
            require(it.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        }
        val connection by lazy { FcitxDaemon.connect(javaClass.name + ":" + scenario) }
        val report = JSONObject().put("protocol", "control_plane_visible_structure_v1")
            .put("scenario", scenario).put("source_commit", BuildConfig.BUILD_GIT_HASH)
            .put("package", ctx.packageName).put("pid", android.os.Process.myPid())
            .put("clock", "elapsedRealtimeNanos across product and neutral host")
            .put("trace_mode", args.getString("traceMode") ?: "unspecified")
            .put("input_diagnostics_enabled", BuildConfig.INPUT_DIAGNOSTICS)
            .put("started_ns", now()).put("status", "failed")
        val stages = JSONArray()
        val missing = JSONArray().put("No compositor presentation/input-to-photon timestamps")
            .put("No parse counters; object identity and provider query counts only")
            .put("No stage timestamps; import API overlap does not identify stage/owner intervals")
            .put("Native single-session identity is not exposed; binding epochs are not native session IDs")
        val cleanup = mutableListOf<Pair<String, suspend () -> Unit>>()
        val recoveries = JSONArray()
        private val events = Collections.synchronizedList(mutableListOf<JSONObject>())
        private val frames = Collections.synchronizedList(mutableListOf<JSONObject>())
        private val draws = Collections.synchronizedList(mutableListOf<JSONObject>())
        private val touches = ConcurrentHashMap<Long, Touch>()
        private val allTouches = mutableListOf<Touch>()
        private val windows = IdentityHashMap<Window, () -> Unit>()
        private val frameThread = HandlerThread("control-plane-frame-metrics").apply { start() }
        private var shellIdentityAdopted = false
        private var collector: Job? = null
        private var injector: Any? = null
        private var injectMethod: java.lang.reflect.Method? = null
        private var droppedEventRecords = 0
        private var droppedFrameRecords = 0
        private var omittedDrawRecords = 0
        val reportFile = File(ctx.filesDir, "control-plane-" + scenario + "-" + runId + ".json")
        fun restore(label: String, block: suspend () -> Unit) { cleanup += label to block }
        suspend fun start() {
            check(!reportFile.exists()) { "Preserve the previous report; choose a fresh runId" }
            require(Build.VERSION.SDK_INT >= 29 && BuildConfig.DEBUG && ctx.packageName.endsWith(".debug"))
            require(args.getString("expectedCommit") == BuildConfig.BUILD_GIT_HASH) { "Wrong expectedCommit" }
            require(args.getString("traceMode") in listOf("trace", "no-trace")) { "Specify traceMode" }
            report.put("reflection_policy", "read-only structural fields; missing optional counters are unsupported")
                .put("visible_metric_semantics", "correct-content frame callback observation; not first-presentation time")
                .put("touch_protocol", "100ms planned n/i cadence, async injection, >=20ms actual DOWN hold")
                .put("frame_metric_semantics", "FrameMetrics timings; dropped_reports counts missing reports, not dropped frames")
            val state = connection.profiles()
            require(state["Current"].value == "candidate-bench") { "Run cadence prepare first" }
            val expected = File(ctx.getExternalFilesDir(null), "data/candidate-bench").canonicalFile
            require(expected.path.startsWith(ctx.getExternalFilesDir(null)!!.canonicalPath + File.separator) &&
                File(paths(state).getValue("candidate-bench")).canonicalFile == expected && expected.isDirectory) {
                "Only the cadence-owned candidate-bench copy is allowed"
            }
            report.put("profile", "candidate-bench").put("fixture_path", expected.path)
            val fixture = File(ctx.filesDir, "candidate-fixture.zip")
            report.put("fixture_sha256", if (fixture.isFile) hash(fixture) else JSONObject.NULL)
            check(shell("settings get secure default_input_method") ==
                ctx.packageName + "/org.fcitx.fcitx5.android.input.FcitxInputMethodService") { "Enable this Debug IME first" }
            val prefs = AppPrefs.getInstance()
            val floating = main { prefs.candidates.mode.getValue() }
            val popup = main { prefs.keyboard.popupOnKeyPress.getValue() }
            restore("input presentation preferences") { main {
                prefs.candidates.mode.setValue(floating); prefs.keyboard.popupOnKeyPress.setValue(popup)
            } }
            main { prefs.candidates.mode.setValue(FloatingCandidatesMode.Disabled); prefs.keyboard.popupOnKeyPress.setValue(false) }
            val manager = Class.forName("android.hardware.input.InputManagerGlobal")
            injector = manager.getMethod("getInstance").invoke(null)
            injectMethod = manager.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType!!)
            ins.uiAutomation.adoptShellPermissionIdentity("android.permission.INJECT_EVENTS")
            shellIdentityAdopted = true
            // Shared fields only: this suspend helper compiles with both runImmediately signatures.
            val flow = connection.runImmediately { eventFlow }
            collector = scope.launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                flow.collect { event ->
                    val item = JSONObject().put("at_ns", now()).put("type", event.javaClass.simpleName)
                        .put("input_session", event.inputSession)
                    if (BuildConfig.INPUT_DIAGNOSTICS) {
                        val collected = System.nanoTime()
                        val emitted = event.diagnosticEmittedNanos
                        val produced = event.diagnosticProducedNanos
                        item.put("diagnostic", JSONObject().put("sequence", event.diagnosticSequence)
                            .put("produced_nano_time_ns", produced).put("emitted_nano_time_ns", emitted)
                            .put("collected_nano_time_ns", collected)
                            .put("flow_wait_ns", if (emitted > 0) (collected - emitted).coerceAtLeast(0) else JSONObject.NULL)
                            .put("result_wait_ns", if (produced > 0) (collected - produced).coerceAtLeast(0) else JSONObject.NULL))
                    }
                    when (event) {
                        is FcitxEvent.CommitStringEvent -> item.put("text", event.data.text)
                        is FcitxEvent.InputPanelEvent -> item.put("preedit", event.data.preedit.toString())
                        is FcitxEvent.CandidateListEvent -> item.put("candidates", event.data.candidates.size)
                        is FcitxEvent.PagedCandidateEvent -> item.put("candidates", event.data.candidates.size)
                        else -> Unit
                    }
                    synchronized(events) { if (events.size < 10000) events.add(item) else droppedEventRecords++ }
                }
            }
            report.put("event_diagnostic_clock", "System.nanoTime, only subtract fields with nano_time in their names; not elapsedRealtimeNanos")
                .put("event_diagnostic_semantics", "this test collector, not service delivery; sequence gaps are not lost text; no owner occupancy metric")
            if (!BuildConfig.INPUT_DIAGNOSTICS) missing.put("Existing rime.service/rime.events Trace counters and event diagnostic fields are disabled in this product")
        }
        suspend fun state(): JSONObject = connection.runImmediately {
            JSONObject().put("observed_ns", now()).put("input_session", inputSession).put("accepts_input", acceptsInput)
                .put("is_ready", isReady).put("ime", inputMethodEntryCached.uniqueName)
                .put("schema_icon", inputMethodEntryCached.subMode.icon).put("submode", inputMethodEntryCached.subMode.label)
                .put("preedit", inputPanelCached.preedit.toString()).put("status_action_count", statusAreaActionsCached.size)
        }
        fun structure(): JSONObject = main {
            val view = ime()
            val item = JSONObject().put("observed_ns", now()).put("input_view_identity", identity(view))
                .put("text_keyboard_count", view?.let { descendants(it).filterIsInstance<TextKeyboard>().count() } ?: 0)
                .put("key_view_count", view?.let { descendants(it).filterIsInstance<CustomGestureView>().count() } ?: 0)
                .put("raw_json_identity", identity(TextKeyboard.cachedLayoutJsonMap))
                .put("editor_package", view?.service?.currentInputEditorInfo?.packageName ?: JSONObject.NULL)
                .put("editor_field_id", view?.service?.currentInputEditorInfo?.fieldId ?: JSONObject.NULL)
            runCatching {
                synchronized(TextKeyboard.Companion) {
                    val cache = field(TextKeyboard::class.java, "cachedKeyDefLayouts") as Map<*, *>
                    item.put("layout_cache", JSONObject().put("status", "observed").put("size", cache.size)
                        .put("entries", JSONArray(cache.entries.map { JSONObject().put("key", it.key.toString())
                            .put("identity", identity(it.value)) })))
                }
            }.onFailure { item.put("layout_cache", JSONObject().put("status", "unsupported").put("reason", it.toString())) }
            runCatching {
                val registry = field(Class.forName("org.fcitx.fcitx5.android.input.config.DirectoryObservers"), "shared")!!
                synchronized(field(registry, "lock")!!) {
                    val entries = field(registry, "entries") as Map<*, *>
                    item.put("watchers", JSONObject().put("status", "observed").put("directories", entries.size)
                        .put("subscriptions", entries.values.sumOf { (field(it!!, "listeners") as Collection<*>).size }))
                }
            }.onFailure { item.put("watchers", JSONObject().put("status", "unsupported").put("reason", it.toString())) }
            item
        }
        fun watch(window: Window, label: String) = main {
            if (windows.containsKey(window)) return@main
            val previous = window.callback
            val callback = object : Window.Callback by previous {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                    val touch = touches[event.downTime]
                    if (touch != null && event.actionMasked == MotionEvent.ACTION_DOWN) {
                        touch.received = now()
                        val view = touch.target.view
                        if (view.isAttachedToWindow && view.isShown) {
                            view.getLocationOnScreen(touch.location)
                            touch.hit = Rect(touch.location[0], touch.location[1], touch.location[0] + view.width,
                                touch.location[1] + view.height).contains(touch.target.bounds.centerX(), touch.target.bounds.centerY())
                        }
                    }
                    if (touch != null && event.actionMasked == MotionEvent.ACTION_UP) touch.upReceived = now()
                    return try { previous.dispatchTouchEvent(event) } finally {
                        if (touch != null && event.actionMasked == MotionEvent.ACTION_UP) {
                            touch.dispatchReturned = now(); touch.done.countDown()
                        }
                    }
                }
            }
            window.callback = callback
            val draw = ViewTreeObserver.OnDrawListener {
                synchronized(draws) {
                    if (draws.size < 5000) draws.add(JSONObject().put("window", label).put("at_ns", now()))
                    else omittedDrawRecords++
                }
            }
            window.decorView.viewTreeObserver.addOnDrawListener(draw)
            val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                val sample = JSONObject().put("window", label).put("observed_ns", now()).put("dropped_reports", dropped)
                    .put("total_ns", metrics.getMetric(FrameMetrics.TOTAL_DURATION))
                    .put("layout_measure_ns", metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION))
                    .put("draw_ns", metrics.getMetric(FrameMetrics.DRAW_DURATION))
                    .put("sync_ns", metrics.getMetric(FrameMetrics.SYNC_DURATION))
                synchronized(frames) { if (frames.size < 5000) frames.add(sample) else droppedFrameRecords++ }
            }
            window.addOnFrameMetricsAvailableListener(listener, Handler(frameThread.looper))
            windows[window] = {
                if (window.callback === callback) window.callback = previous
                if (window.decorView.viewTreeObserver.isAlive) window.decorView.viewTreeObserver.removeOnDrawListener(draw)
                window.removeOnFrameMetricsAvailableListener(listener)
            }
        }
        suspend fun showHost(reorder: Boolean = false) {
            shell("am start -W " + (if (reorder) "--activity-reorder-to-front " else "") + "-n " + host + "/.BenchHost")
            await("BenchHost IME binding") { main { ime()?.service?.currentInputEditorInfo?.packageName == host && key("n") != null } }
            watch(main { ime()!!.service.window.window!! }, "ime")
        }
        suspend fun readyChinese() {
            connection.runOnReady { reset(); activateIme("rime"); setCandidatePagingMode(1) }
            await("Prepared schema") { main { key("n") != null && key("i") != null } }
            check(state().getString("schema_icon") == "fcitx-rime:wanxiang") { "candidate-bench schema changed" }
        }
        fun hostDump(): JSONObject {
            shell("am broadcast -n " + host + "/.BenchControl --es command dump")
            return JSONObject(shell("run-as " + host + " cat files/candidate-editor.json"))
        }
        suspend fun visible(name: String, window: Window, predicate: () -> Boolean, action: suspend () -> Unit): JSONObject {
            watch(window, if (window === main { ime()?.service?.window?.window }) "ime" else name)
            val record = JSONObject().put("name", name).put("before_structure", structure()).put("before_state", state())
            stages.put(record)
            val observed = AtomicLong()
            val observerError = java.util.concurrent.atomic.AtomicReference<Throwable?>()
            val listener = ViewTreeObserver.OnPreDrawListener {
                if (observed.get() == 0L) try { if (predicate()) observed.compareAndSet(0, now()) }
                catch (error: Throwable) { observerError.set(error) }
                true
            }
            val start = now()
            record.put("request_ns", start)
            main { window.decorView.viewTreeObserver.addOnPreDrawListener(listener) }
            Trace.beginAsyncSection("controlplane." + name, 1)
            try {
                action()
                main { window.decorView.postInvalidateOnAnimation() }
                await(name + " correct content pre-draw") { observerError.get()?.let { throw it }; observed.get() != 0L }
                record.put("correct_content_predraw_ns", observed.get()).put("request_to_observed_predraw_ns", observed.get() - start)
                    .put("after_structure", structure()).put("after_state", state()).put("status", "observed")
                return record
            } catch (error: Throwable) {
                record.put("status", "failed").put("error", error.toString()); throw error
            } finally {
                Trace.endAsyncSection("controlplane." + name, 1)
                main { if (window.decorView.viewTreeObserver.isAlive) window.decorView.viewTreeObserver.removeOnPreDrawListener(listener) }
            }
        }
        fun tap(label: String, planned: Long): Touch {
            val target = main {
                val view = requireNotNull(key(label)) { "Missing visible key " + label }
                val xy = IntArray(2); view.getLocationOnScreen(xy)
                Target(view, Rect(xy[0], xy[1], xy[0] + view.width, xy[1] + view.height))
            }
            while (now() < planned) SystemClock.sleep(((planned - now()).coerceAtLeast(0) + 999999) / 1000000)
            val downTime = SystemClock.uptimeMillis()
            val touch = Touch(label, target, planned)
            check(touches.putIfAbsent(downTime, touch) == null)
            allTouches.add(touch)
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                if (action == MotionEvent.ACTION_UP) {
                    val up = maxOf(planned + 20_000_000L, touch.injected + 20_000_000L)
                    while (now() < up) SystemClock.sleep(((up - now()).coerceAtLeast(0) + 999999) / 1000000)
                }
                val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                    target.bounds.exactCenterX(), target.bounds.exactCenterY(), 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
                if (action == MotionEvent.ACTION_DOWN) touch.injected = now() else touch.released = now()
                try { check(injectMethod!!.invoke(injector, event, 0) as Boolean) { "Injection rejected" } }
                finally { event.recycle() }
                if (action == MotionEvent.ACTION_DOWN) touch.downReturned = now() else touch.upReturned = now()
            }
            return touch
        }
        fun delivered(touch: Touch) {
            check(touch.done.await(30, TimeUnit.SECONDS)) { "Touch dispatch missing: " + touch.label }
            check(touch.hit && touch.received > 0 && touch.upReceived >= touch.received &&
                touch.dispatchReturned >= touch.upReceived && touch.released - touch.injected >= 20_000_000L) {
                "Invalid touch: " + touch.json()
            }
        }
        fun eventSnapshot(): List<JSONObject> = synchronized(events) { events.toList() }
        suspend fun typeNi(name: String, appEditor: EditText? = null): JSONObject {
            val before = if (appEditor == null) hostDump().getString("text") else main { appEditor.text.toString() }
            val stage = JSONObject().put("name", name).put("before_structure", structure()).put("before_state", state())
            stages.put(stage)
            val planned = now() + 30_000_000L
            val n = tap("n", planned)
            val i = tap("i", planned + 100_000_000L)
            delivered(n); delivered(i)
            await("ni publication") { eventSnapshot().any { it.optString("preedit") == "ni" && it.getLong("at_ns") >= planned } }
            val ni = eventSnapshot().first { it.optString("preedit") == "ni" && it.getLong("at_ns") >= planned }.getLong("at_ns")
            val visible = visible(name + "-candidate", main { ime()!!.service.window.window!! }, { key("你") != null }) { }
            val select = tap("你", now() + 10_000_000L); delivered(select)
            await("One candidate commit") { eventSnapshot().any { it.optString("text") == "你" && it.getLong("at_ns") >= select.injected } }
            val commits = eventSnapshot().filter { it.optString("type") == "CommitStringEvent" && it.getLong("at_ns") >= select.injected }
            check(commits.size == 1 && commits.single().optString("text") == "你") { "Unexpected commit sequence" }
            val commit = commits.single().getLong("at_ns")
            if (appEditor != null) {
                await("App editor text") { main { appEditor.text.toString() == before + "你" } }
                stage.put("editor_text", main { appEditor.text.toString() })
            } else {
                var dump = hostDump()
                await("BenchHost text and draw") {
                    dump = hostDump()
                    dump.getString("text") == before + "你" && dump.getJSONArray("draws").let { rows ->
                        (0 until rows.length()).any { rows.getJSONObject(it).optString("text") == before + "你" }
                    }
                }
                stage.put("editor", dump)
            }
            return stage.put("status", "observed").put("n", n.json()).put("i", i.json()).put("select", select.json())
                .put("ni_collected_ns", ni).put("commit_collected_ns", commit)
                .put("candidate_observed_predraw_ns", visible.getLong("correct_content_predraw_ns"))
                .put("after_state", state()).put("after_structure", structure())
        }
        suspend fun close() {
            var failure: Throwable? = null
            suspend fun finish(label: String, action: suspend () -> Unit) {
                try { action() } catch (error: Throwable) {
                    recoveries.put(JSONObject().put("step", label).put("status", "failed").put("error", error.toString()))
                    if (failure == null) failure = error else failure!!.addSuppressed(error)
                }
            }
            finish("event collector") { collector?.cancelAndJoin() }
            for (remove in main { windows.values.toList().asReversed() }) finish("window observers") { main { remove() } }
            main { windows.clear() }
            finish("shell identity") { if (shellIdentityAdopted) ins.uiAutomation.dropShellPermissionIdentity() }
            finish("frame thread") { frameThread.quitSafely(); frameThread.join(5000); check(!frameThread.isAlive) }
            finish("daemon connection") { FcitxDaemon.disconnect(javaClass.name + ":" + scenario) }
            val captured = eventSnapshot()
            val counts = JSONObject()
            captured.groupingBy { it.getString("type") }.eachCount().forEach { (name, count) -> counts.put(name, count) }
            val sequences = captured.mapNotNull { it.optJSONObject("diagnostic")?.optLong("sequence")?.takeIf { value -> value > 0L } }
            report.put("event_diagnostics", JSONObject().put("status", if (BuildConfig.INPUT_DIAGNOSTICS) "observed" else "disabled")
                .put("sequenced_event_count", if (BuildConfig.INPUT_DIAGNOSTICS) sequences.size else JSONObject.NULL)
                .put("collector_sequence_gaps", if (BuildConfig.INPUT_DIAGNOSTICS) sequences.zipWithNext().sumOf { (before, after) ->
                    (after - before - 1L).coerceAtLeast(0) } else JSONObject.NULL))
            report.put("events", JSONArray(captured)).put("event_counts", counts)
                .put("touches", JSONArray(allTouches.map { it.json() }))
                .put("frames", JSONArray(synchronized(frames) { frames.toList() }))
                .put("draws", JSONArray(synchronized(draws) { draws.toList() }))
                .put("omitted_event_records", droppedEventRecords).put("omitted_frame_records", droppedFrameRecords)
                .put("omitted_draw_records", omittedDrawRecords)
            failure?.let { throw it }
        }
    }

    private suspend fun exercise(name: String, block: suspend Probe.() -> Unit): Unit = coroutineScope {
        val probe = Probe(name, this)
        var failure: Throwable? = null
        try {
            probe.start(); probe.block()
            probe.report.put("status", if (probe.report.optString("concurrency_coverage") == "incomplete") "incomplete" else "complete")
        }
        catch (error: Throwable) { failure = error; probe.report.put("error", error.toString()) }
        finally {
            withContext(NonCancellable) {
                for ((label, restore) in probe.cleanup.asReversed()) {
                    try { restore(); probe.recoveries.put(JSONObject().put("step", label).put("status", "restored")) }
                    catch (error: Throwable) {
                        probe.recoveries.put(JSONObject().put("step", label).put("status", "failed").put("error", error.toString()))
                        if (failure == null) failure = error else failure!!.addSuppressed(error)
                    }
                }
                try { probe.close() } catch (error: Throwable) { if (failure == null) failure = error else failure!!.addSuppressed(error) }
                if (failure != null) probe.report.put("status", "failed").put("error", failure.toString())
                probe.report.put("stages", probe.stages).put("missing_coverage", probe.missing).put("recovery", probe.recoveries)
                    .put("recovery_complete", (0 until probe.recoveries.length()).all { probe.recoveries.getJSONObject(it).getString("status") == "restored" })
                    .put("finished_ns", now())
                // Never overwrite earlier evidence, including a failed precondition on duplicate runId.
                if (!probe.reportFile.exists()) {
                    probe.reportFile.writeText(probe.report.toString(2))
                    ins.sendStatus(0, Bundle().apply { putString("controlPlaneReport", probe.reportFile.name) })
                }
            }
        }
        failure?.let { throw it }
    }

    private fun layout(marker: String, schemaMarker: String = marker): String {
        fun rows(tag: String): JSONArray = JSONArray().put(JSONArray()
            .put(JSONObject().put("type", "AlphabetKey").put("main", "n").put("alt", "N").put("weight", 0.35))
            .put(JSONObject().put("type", "AlphabetKey").put("main", "i").put("alt", "I").put("weight", 0.35))
            .put(JSONObject().put("type", "PlaceholderKey").put("main", tag).put("weight", 0.3)))
            .put(JSONArray().put(JSONObject().put("type", "BackspaceKey").put("weight", 0.3))
                .put(JSONObject().put("type", "SpaceKey").put("weight", 0.4))
                .put(JSONObject().put("type", "ReturnKey").put("weight", 0.3)))
        return JSONObject().put("default", rows(marker)).put("rime", JSONObject()
            .put("default", rows(marker)).put("wanxiang", rows(schemaMarker))).toString() + "\n"
    }
    private inner class LayoutFixture(probe: Probe, schemaMarker: String? = null) {
        val a = "control-plane-a-" + UUID.randomUUID()
        val b = "control-plane-b-" + UUID.randomUUID()
        val fileA = requireNotNull(UserConfigFiles.textKeyboardLayoutJson(a))
        val fileB = requireNotNull(UserConfigFiles.textKeyboardLayoutJson(b))
        val queries = AtomicInteger()
        val callbacks = AtomicInteger()
        val callbackTimes = Collections.synchronizedList(mutableListOf<Long>())
        val prefs = AppPrefs.getInstance().keyboard.textKeyboardLayoutProfile
        init {
            check(!fileA.exists() && !fileB.exists())
            val previous = main { prefs.getValue() }
            val provider = ConfigProviders.provider
            val callback: () -> Unit = { callbacks.incrementAndGet(); callbackTimes.add(now()); Unit }
            @Suppress("UNCHECKED_CAST")
            val listeners = field(ConfigProviders, "textLayoutListeners") as MutableSet<() -> Unit>
            probe.restore("layout files, provider, preference and own listener") {
                main {
                    synchronized(ConfigProviders) { listeners.remove(callback) }
                    prefs.setValue(previous); ConfigProviders.provider = provider
                }
                val removedA = !fileA.exists() || fileA.delete()
                val removedB = !fileB.exists() || fileB.delete()
                check(removedA && removedB) { "Cannot remove test-owned layouts" }
            }
            fileA.parentFile!!.mkdirs()
            fileA.writeText(layout("A", schemaMarker ?: "A")); fileB.writeText(layout("B", schemaMarker ?: "B"))
            main {
                ConfigProviders.provider = object : ConfigProvider by provider {
                    override fun textKeyboardLayoutJson(): kotlinx.serialization.json.JsonObject? = null
                    override fun textKeyboardLayoutFile(): File? {
                        queries.incrementAndGet()
                        return when (prefs.getValue()) { a -> fileA; b -> fileB; else -> provider.textKeyboardLayoutFile() }
                    }
                }
                ConfigProviders.addTextKeyboardLayoutListener(callback)
                prefs.setValue(a)
            }
        }
        fun counters() = JSONObject().put("provider_file_queries", queries.get()).put("layout_callbacks", callbacks.get())
            .put("callback_times_ns", JSONArray(synchronized(callbackTimes) { callbackTimes.toList() }))
    }

    @Test fun configThemeLayoutChanges(): Unit = runBlocking {
        exercise("configThemeLayoutChanges") {
            val fixture = LayoutFixture(this)
            val themePrefs = ThemeManager.prefs
            val previousTheme = main { themePrefs.normalModeTheme.getValue() }
            val previousFollow = main { themePrefs.followSystemDayNightTheme.getValue() }
            val themeCallbacks = AtomicInteger()
            val themeTimes = Collections.synchronizedList(mutableListOf<Long>())
            val themeListener = ThemeManager.OnThemeChangeListener { themeCallbacks.incrementAndGet(); themeTimes.add(now()) }
            restore("theme listener") { main { ThemeManager.removeOnChangedListener(themeListener) } }
            main { ThemeManager.addOnChangedListener(themeListener) }
            restore("theme selection") { main {
                themePrefs.normalModeTheme.setValue(previousTheme); themePrefs.followSystemDayNightTheme.setValue(previousFollow)
            } }
            main { themePrefs.followSystemDayNightTheme.setValue(false); ThemeManager.setNormalModeTheme(ThemePreset.PixelLight) }
            showHost(); readyChinese()
            await("Test file layout") { main { ime()?.let { root -> descendants(root).filterIsInstance<TextView>().any { it.isShown && it.text.toString() == "A" } } == true } }
            fun marker(value: String): Boolean = ime()?.let { root -> descendants(root).filterIsInstance<TextView>()
                .any { it.isShown && it.text.toString() == value } } == true
            fun window() = main { ime()!!.service.window.window!! }
            typeNi("configuration-baseline")
            visible("no-change", window(), { marker("A") }) { }.put("counters", fixture.counters())
            val temporary = File(fixture.fileA.parentFile, fixture.fileA.name + ".pending")
            restore("unpublished layout temporary file") { if (temporary.exists()) check(temporary.delete()) }
            visible("layout-atomic-replace", window(), { marker("C") }) {
                temporary.writeText(layout("C"))
                check(temporary.renameTo(fixture.fileA)) { "Atomic layout publication failed" }
            }.put("counters", fixture.counters())
            typeNi("after-layout-file")
            visible("layout-profile-switch", window(), { marker("B") }) { main { fixture.prefs.setValue(fixture.b) } }
                .put("counters", fixture.counters())
            typeNi("after-layout-profile")
            visible("theme-switch", window(), { ime()?.theme?.name == ThemePreset.PixelDark.name && marker("B") }) {
                main { ThemeManager.setNormalModeTheme(ThemePreset.PixelDark) }
            }.put("counters", fixture.counters()).put("theme_callback_count", themeCallbacks.get())
                .put("theme_callback_times_ns", JSONArray(synchronized(themeTimes) { themeTimes.toList() }))
            typeNi("after-theme")
            report.put("coverage", JSONArray(listOf("file watcher atomic rename", "profile preference target change",
                "theme application", "first input after each change", "no-change redraw control")))
            missing.put("Bound custom font/icon content replacement is not exercised by builtin light/dark themes")
        }
    }

    @Test fun profileImportWhileTyping(): Unit = runBlocking {
        exercise("profileImportWhileTyping") {
            showHost(); readyChinese(); typeNi("before-import")
            val beforeProfiles = paths(connection.profiles())
            val directory = File(ctx.cacheDir, "control-plane-import-" + UUID.randomUUID()).apply { check(mkdirs()) }
            val archiveDirectory = File(ctx.cacheDir, "rime-import").apply { mkdirs() }
            val archive = File(archiveDirectory, directory.name + ".zip")
            restore("original profile, test import registration and test directories") {
                withTimeout(240_000) {
                    connection.runOnReady { setAddonSubConfig("rime", "profile-manager", RawConfig(arrayOf(
                        RawConfig("Action", "switch"), RawConfig("Name", "candidate-bench")))) }
                    val current = connection.profiles()
                    check(current["Current"].value == "candidate-bench")
                    paths(current).filter { (name, path) -> name !in beforeProfiles &&
                        File(path).canonicalPath.startsWith(directory.canonicalPath + File.separator) }.keys.forEach { name ->
                        connection.runOnReady { setAddonSubConfig("rime", "profile-manager", RawConfig(arrayOf(
                            RawConfig("Action", "delete"), RawConfig("Name", name)))) }
                    }
                    check(paths(connection.profiles()) == beforeProfiles) { "Profile registrations not restored; retain evidence directory" }
                    check(directory.deleteRecursively()); check(!archive.exists() || archive.delete())
                }
            }
            val assets = ins.context.assets.list("smoke").orEmpty().sorted()
            require(assets.containsAll(listOf("default.yaml", "direct_smoke.dict.yaml", "direct_smoke.schema.yaml"))) {
                "Build overlay with the existing androidTest smoke assets"
            }
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                assets.forEach { name ->
                    zip.putNextEntry(ZipEntry(name).apply { time = 0 })
                    ins.context.assets.open("smoke/" + name).use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
            report.put("import_archive_sha256", hash(archive)).put("import_archive_bytes", archive.length())
            val stage = JSONObject().put("name", "import-api-with-touch").put("before_state", state()).put("before_structure", structure())
            stages.put(stage)
            val started = AtomicLong(); val finished = AtomicLong()
            val injected = mutableListOf<Touch>()
            val visibleSamples = JSONArray()
            val measuredWindow = main { ime()!!.service.window.window!! }
            val contentListener = ViewTreeObserver.OnPreDrawListener {
                if (visibleSamples.length() < 240) {
                    val root = ime()
                    visibleSamples.put(JSONObject().put("at_ns", now()).put("input_view_identity", identity(root))
                        .put("visible_labels", JSONArray(root?.let { view -> descendants(view)
                            .filterIsInstance<AutoScaleTextView>().filter { it.isShown }.map { it.text.toString() }.take(32).toList() } ?: emptyList<String>())))
                }
                true
            }
            restore("import content observer") { main {
                if (measuredWindow.decorView.viewTreeObserver.isAlive) measuredWindow.decorView.viewTreeObserver.removeOnPreDrawListener(contentListener)
            } }
            stage.put("visible_samples", visibleSamples).put("visible_sample_limit", 240)
                .put("visible_sampling_semantics", "bounded content snapshots on pre-draw during import/taps; observer overhead is included")
            main { measuredWindow.decorView.viewTreeObserver.addOnPreDrawListener(contentListener) }
            coroutineScope {
                val import = async(Dispatchers.Default) {
                    delay(40)
                    started.set(now()); Trace.beginAsyncSection("controlplane.import-api", 2)
                    try { withTimeout(240_000) { connection.runOnReady {
                        setAddonSubConfig("rime", "import-profile", RawConfig(arrayOf(
                            RawConfig("Archive", archive.absolutePath), RawConfig("Destination", directory.absolutePath))))
                    } } } finally { finished.set(now()); Trace.endAsyncSection("controlplane.import-api", 2) }
                }
                val plan = now() + 10_000_000L
                repeat(12) { index ->
                    // Reacquire between taps: import may recreate the keyboard. Lateness stays visible.
                    await("Keyboard during import", 60_000) { main { key(if (index % 2 == 0) "n" else "i") != null } }
                    watch(main { ime()!!.service.window.window!! }, "ime")
                    injected += tap(if (index % 2 == 0) "n" else "i", plan + index * 100_000_000L)
                }
                injected.forEach(::delivered)
                import.await()
            }
            main { measuredWindow.decorView.viewTreeObserver.removeOnPreDrawListener(contentListener) }
            val imported = connection.profiles()
            check(imported["Current"].value !in beforeProfiles) { "Import did not select a new profile" }
            check(File(paths(imported).getValue(imported["Current"].value)).canonicalPath.startsWith(directory.canonicalPath + File.separator))
            val overlap = injected.count { it.injected >= started.get() && it.injected <= finished.get() }
            stage.put("request_ns", started.get()).put("completed_ns", finished.get()).put("touch_api_overlap_count", overlap)
                .put("status", if (overlap > 0) "observed" else "incomplete")
                .put("after_state", state()).put("after_structure", structure()).put("editor_after_import", hostDump())
            if (overlap == 0) missing.put("Import completed between touches: no actual API/touch overlap; do not claim concurrency coverage")
            connection.runOnReady { reset(); setAddonSubConfig("rime", "profile-manager", RawConfig(arrayOf(
                RawConfig("Action", "switch"), RawConfig("Name", "candidate-bench")))) }
            showHost(true); readyChinese()
            typeNi("after-import-restored").put("import_completed_ns", finished.get())
            report.put("coverage", JSONArray(listOf("real public import-profile", "twelve scheduled n/i taps",
                "bounded IME content pre-draw observations during import", "restored-profile input")))
            report.put("concurrency_coverage", if (overlap > 0) "api-overlap-observed" else "incomplete")
            missing.put("Maintenance admission changes may reject taps; these events alone cannot classify missing commits as lost text")
        }
    }

    @Test fun settingsPreviewAndApplicationRoundTrip(): Unit = runBlocking {
        exercise("settingsPreviewAndApplicationRoundTrip") {
            val fixture = LayoutFixture(this, schemaMarker = "W")
            val preference = AppPrefs.getInstance().keyboard.useSingleRimeSession
            val previous = main { preference.getValue() }
            restore("single-session preference") { main { preference.setValue(previous) } }
            main { preference.setValue(true) }
            showHost(); readyChinese(); typeNi("before-settings")
            val retainedText = hostDump().getString("text")
            val launchAt = now()
            val activity = ins.startActivitySync(Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_RUN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_SETTINGS_ROUTE, SettingsRoute.Index)) as MainActivity
            restore("settings activity") { main { activity.finish() } }
            val navigation = main { activity.supportFragmentManager.fragments.filterIsInstance<NavHostFragment>().single() }
            visible("settings-index", activity.window, { activity.window.decorView.isShown }) { }
                .put("activity_launch_request_ns", launchAt)
            suspend fun page(route: SettingsRoute, expected: String) {
                visible(expected, activity.window, {
                    val fragment = navigation.childFragmentManager.primaryNavigationFragment
                    val loadedPreferences = fragment !is androidx.preference.PreferenceFragmentCompat ||
                        ((fragment.preferenceScreen?.preferenceCount ?: 0) > 0 &&
                            (expected != "InputMethodConfigFragment" || fragment.findPreference<androidx.preference.Preference>(
                                AppPrefs.getInstance().keyboard.useSingleRimeSession.key) != null))
                    fragment?.javaClass?.simpleName == expected && fragment.view?.isShown == true && loadedPreferences
                }) { main { navigation.navController.navigate(route) } }
            }
            page(SettingsRoute.InputMethodConfig("Rime", "rime"), "InputMethodConfigFragment")
            page(SettingsRoute.Theme, "ThemeFragment")
            page(SettingsRoute.VirtualKeyboard, "KeyboardSettingsFragment")
            val editorLaunchAt = now()
            val editor = ins.startActivitySync(Intent(ctx, TextKeyboardLayoutEditorActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(TextKeyboardLayoutEditorActivity.EXTRA_INITIAL_PROFILE, fixture.a)
                .putExtra(TextKeyboardLayoutEditorActivity.EXTRA_INITIAL_LAYOUT, "rime")) as TextKeyboardLayoutEditorActivity
            restore("layout editor activity") { main { editor.finish() } }
            visible("layout-editor-loaded", editor.window, {
                field(editor, "stateLoaded") == true && descendants(editor.window.decorView)
                    .filterIsInstance<TextKeyboard>().any { it.isShown && it.width > 0 && it.height > 0 }
            }) { }.put("activity_launch_request_ns", editorLaunchAt)
            val spinner = main { field(editor, "subModeSpinner") as Spinner }
            @Suppress("UNCHECKED_CAST")
            val choices = main { (field(editor, "subModeSpinnerSelectionMap") as List<String?>).toList() }
            check(choices.size >= 2 && choices.any { it == null }) { "Missing real default/schema selector" }
            val initial = main { spinner.selectedItemPosition }
            val schemaLabel = state().getString("submode")
            val nameToId = main { field(field(editor, "subModeManager")!!, "nameToIdMap") as Map<*, *> }
            val schemaChoice = choices.indexOfFirst { it != null && (it == "wanxiang" || it == schemaLabel || nameToId[it] == "wanxiang") }
            check(schemaChoice > 0) { "Missing wanxiang selector: " + choices }
            val next = if (initial == schemaChoice) 0 else schemaChoice
            val expectedMarker = if (next == 0) "A" else "W"
            val rawBefore = main { TextKeyboard.cachedLayoutJsonMap }
            val previewBefore = main { field(field(editor, "previewManager")!!, "previewKeyboard") }
            visible("submode-preview-selection", editor.window, {
                spinner.selectedItemPosition == next && field(editor, "previewSubModeLabel") == choices[next] &&
                    field(field(editor, "previewManager")!!, "previewKeyboard") !== previewBefore &&
                    descendants(editor.window.decorView).filterIsInstance<TextKeyboard>().any { keyboard ->
                        keyboard.isShown && descendants(keyboard).filterIsInstance<TextView>().any { it.isShown && it.text.toString() == expectedMarker }
                    }
            }) { main { spinner.setSelection(next) } }.put("selection", choices[next] ?: "default").put("expected_visible_marker", expectedMarker)
                .put("preview_before_identity", identity(previewBefore))
                .put("preview_after_identity", identity(main { field(field(editor, "previewManager")!!, "previewKeyboard") }))
            val sameRaw = main { TextKeyboard.cachedLayoutJsonMap === rawBefore }
            report.put("preview_preserved_runtime_raw_json", sameRaw)
            check(sameRaw) { "Preview changed the live layout JSON cache" }
            main { editor.finish(); activity.finish() }
            // A real editable field in a second package establishes an Android input binding.
            val app = ins.startActivitySync(Intent(ctx, RimeImportActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as RimeImportActivity
            restore("app editor activity") { main { app.finish() } }
            val input = app.findViewById<EditText>(R.id.direct_rime_test_editor)
            val appEdits = JSONArray(); val appDraws = JSONArray()
            val textWatcher = object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) { appEdits.put(JSONObject().put("at_ns", now()).put("text", s.toString())) }
            }
            val appDraw = ViewTreeObserver.OnDrawListener {
                if (appDraws.length() < 2000) appDraws.put(JSONObject().put("at_ns", now()).put("text", input.text.toString()))
            }
            restore("app editor observers") { main {
                input.removeTextChangedListener(textWatcher)
                if (input.viewTreeObserver.isAlive) input.viewTreeObserver.removeOnDrawListener(appDraw)
            } }
            await("App editor window focus") { main { input.isShown && app.hasWindowFocus() } }
            main {
                input.addTextChangedListener(textWatcher); input.viewTreeObserver.addOnDrawListener(appDraw)
                input.requestFocus(); (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
            await("Actual app editor binding") { main { ime()?.service?.currentInputEditorInfo?.packageName == ctx.packageName && key("n") != null } }
            watch(main { ime()!!.service.window.window!! }, "ime"); watch(app.window, "app-editor")
            val stateInApp = state()
            check(stateInApp.getString("schema_icon") == "fcitx-rime:wanxiang")
            typeNi("second-package-editor", input)
            await("App editor correct-text draw") { main {
                (0 until appDraws.length()).any { appDraws.getJSONObject(it).optString("text") == input.text.toString() &&
                    appDraws.getJSONObject(it).optString("text").endsWith("你") }
            } }
            main { app.finish() }
            val returnAt = now()
            showHost(true)
            check(hostDump().getString("text") == retainedText) { "BenchHost was recreated or modified during application round trip" }
            check(state().getString("schema_icon") == "fcitx-rime:wanxiang")
            typeNi("after-application-return").put("return_request_ns", returnAt)
            report.put("app_editor_edits", main { JSONArray(appEdits.toString()) })
                .put("app_editor_draws", main { JSONArray(appDraws.toString()) })
                .put("coverage", JSONArray(listOf("actual settings routes", "editor load", "real SubMode selection callback",
                    "KeyboardPreviewManager rebuild", "two package input bindings", "same BenchHost text after return")))
            missing.put("Single-session=false control and native session ID are not measured; this workload tests the enabled policy only")
        }
    }
}
