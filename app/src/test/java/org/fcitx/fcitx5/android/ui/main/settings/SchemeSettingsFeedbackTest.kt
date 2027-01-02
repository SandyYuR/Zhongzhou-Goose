/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations.RuntimeSetting
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations.SettingValue
import org.fcitx.fcitx5.android.core.FcitxAPI
import org.fcitx.fcitx5.android.core.FcitxImmediateState
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.daemon.FcitxConnection
import org.fcitx.fcitx5.android.input.config.SchemaKeyboardBindings
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestDelegate
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestShadow
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.lang.reflect.Proxy
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class])
class SchemeSettingsFeedbackTest {
    private val target = RawConfig("Target", arrayOf(RawConfig("ConfigurationRevision", "1")))
    private val selector = RawConfig(arrayOf(RawConfig("Items", "1\ta\tA\n0\tb\tB"), target))

    private fun withSelector(
        read: (String) -> RawConfig,
        write: (String, RawConfig) -> Unit,
        afterCall: suspend () -> Unit = {},
        test: GenericMultiSelectFragment.() -> Unit,
    ) {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val activity = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        val api = Proxy.newProxyInstance(FcitxAPI::class.java.classLoader, arrayOf(FcitxAPI::class.java)) { _, method, args ->
            when (method.name) {
                "getSchemeConfigurationRevision" -> MutableStateFlow(1L)
                "setAddonSubConfig" -> write(args!![1] as String, args[2] as RawConfig)
                "getAddonSubConfig" -> read(args!![1] as String)
                else -> error("Unexpected call $method")
            }
        } as FcitxAPI
        FcitxDaemonTestShadow.install(object : FcitxDaemonTestDelegate {
            override fun connect(name: String) = object : FcitxConnection {
                override val lifecycleScope = activity.lifecycleScope
                override suspend fun <T> runOnReady(block: suspend FcitxAPI.() -> T) = block(api).also { afterCall() }
                override fun <T> runImmediately(block: FcitxImmediateState.() -> T): T = error("unexpected synchronous read")
                override fun runIfReady(block: suspend FcitxAPI.() -> Unit) = error("unexpected background read")
            }
            override fun disconnect(name: String) = Unit
        })
        try {
            controller.setup()
            val fragment = GenericMultiSelectFragment().apply {
                arguments = bundleOf("title" to "方案", "addon" to "rime", "path" to "schema-selector", "option" to "Items", "min" to 1)
            }
            activity.supportFragmentManager.beginTransaction().add(android.R.id.content, fragment).commitNow()
            fragment.test()
        } finally {
            controller.pause().stop().destroy()
            FcitxDaemonTestShadow.reset()
        }
    }

    private fun GenericMultiSelectFragment.find(text: String): TextView {
        shadowOf(Looper.getMainLooper()).idle()
        val root = requireView()
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 1600)
        return root.allViews.filterIsInstance<TextView>().first { it.text.toString() == text && it.visibility == View.VISIBLE }
    }

    @Test fun unavailableListAndFailedOptionReadsCanBeRetriedWithoutReadingOtherSchemes() {
        var ready = false
        val deployments = mutableListOf<RawConfig>()
        var failRead = true
        val reads = mutableListOf<String>()
        val unavailable = RuntimeEnvironment.getApplication().getString(R.string.rime_engine_preparing_or_unavailable)
        withSelector(read = { path ->
            when (path) {
                "schema-selector" -> if (ready) selector else RawConfig(arrayOf(RawConfig("Error", unavailable)))
                "runtime-settings/a", "input-types/a" -> {
                    reads += path
                    check(!failRead) { unavailable }
                    RawConfig(arrayOf(target))
                }
                else -> error("Unexpected scheme query $path")
            }
        }, write = { path, config ->
            assertEquals("schema-selector", path)
            deployments += config
            error("模拟部署失败")
        }) {
            find(unavailable)
            ready = true
            find(getString(R.string.ui_retry)).performClick()
            val options = find("A").clickableParent()
            assertTrue(reads.isEmpty())
            options.performClick()
            val retry = find(getString(R.string.rime_runtime_settings_retry))
            assertEquals(unavailable, ShadowToast.getTextOfLatestToast())
            assertEquals(listOf("runtime-settings/a"), reads)
            failRead = false
            retry.performClick()
            find(getString(R.string.rime_scheme_settings_empty))
            assertEquals(listOf("runtime-settings/a", "runtime-settings/a", "input-types/a"), reads)

            fun checkboxB() = requireView().allViews.filterIsInstance<CheckBox>()
                .single { it.contentDescription == "B" }
            assertTrue(checkboxB().performClick())
            find(getString(R.string.rime_scheme_settings_empty))
            assertEquals("模拟部署失败", ShadowToast.getTextOfLatestToast())
            assertEquals(target, deployments.single()["Target"])
            assertEquals("1\ta\tA\n1\tb\tB", deployments.single()["Items"].value)
            assertFalse(checkboxB().isChecked)
            assertTrue(checkboxB().isEnabled)
        }
    }

    @Test fun slowRuntimeSaveShowsProgressOnlyInTheEditedGroupUntilReadback() {
        val release = CompletableDeferred<Unit>()
        val writes = mutableListOf<RawConfig>()
        fun group(id: String, option: String) = RawConfig(id, arrayOf(
            RawConfig("Multiple", true),
            RawConfig("Values", arrayOf(RawConfig(option, arrayOf(
                RawConfig("Selected", id == "fuzzy_types" && release.isCompleted)
            ))))
        ))
        withSelector(read = { path ->
            when (path) {
                "schema-selector" -> selector
                "runtime-settings/a" -> RawConfig(arrayOf(target, RawConfig("Groups", arrayOf(
                    group("fuzzy_types", "zh_z"), group("aux_types", "aux")
                ))))
                else -> error("Unexpected scheme query $path")
            }
        }, write = { path, command ->
            assertEquals("runtime-setting", path)
            writes += command
        }, afterCall = { if (writes.isNotEmpty()) release.await() }) {
            fun progress() = requireView().allViews.filterIsInstance<ProgressBar>().count {
                it.visibility == View.VISIBLE && it.contentDescription == getString(R.string.rime_scheme_settings_applying)
            }
            find("A").clickableParent().performClick()
            val option = find("fuzzy_types").clickableParent()
            option.performClick()
            val dialog = latestChoices()
            dialog.toggle(0)
            assertTrue(writes.isEmpty())
            dialog.confirm()
            shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
            assertFalse(ShadowDialog.getLatestDialog()?.isShowing == true)
            assertEquals(1, progress())
            assertFalse(option.isEnabled)
            option.performClick()
            assertEquals("fuzzy_types", writes.single()["Group"].value)
            find("aux_types").clickableParent().performClick()
            val other = latestChoices()
            assertEquals("aux", other.listView.adapter.getItem(0))
            other.cancel()

            release.complete(Unit)
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(find("zh_z").clickableParent().isEnabled)
            assertEquals(0, progress())
        }
    }

    @Test fun aDelayedReadbackCannotReplaceNewerValuesFromTheSameScheme() {
        val release = CompletableDeferred<Unit>()
        val saved = mutableSetOf<String>()
        var reads = 0
        var holdFirstReadback = true
        fun group(id: String, value: String) = RawConfig(id, arrayOf(
            RawConfig("Multiple", true),
            RawConfig("Values", arrayOf(RawConfig(value, arrayOf(RawConfig("Selected", id in saved)))))
        ))
        withSelector(read = { path ->
            when (path) {
                "schema-selector" -> selector
                "runtime-settings/a" -> {
                    reads++
                    RawConfig(arrayOf(target, RawConfig("Groups", arrayOf(group("first", "a1"), group("second", "a2")))))
                }
                else -> error("Unexpected option read $path")
            }
        }, write = { _, command -> saved += command["Group"].value }, afterCall = {
            if (reads == 2 && holdFirstReadback) {
                holdFirstReadback = false
                release.await()
            }
        }) {
            find("A").clickableParent().performClick()
            for (id in listOf("first", "second")) {
                find(id).clickableParent().performClick()
                latestChoices().apply { toggle(0); confirm() }
            }
            assertEquals(3, reads)
            val second = find("a2").clickableParent()
            assertFalse(find("a1").clickableParent().isEnabled)
            release.complete(Unit)
            assertSame(second, find("a2").clickableParent())
            assertTrue(find("a1").clickableParent().isEnabled)
        }
    }

    private fun View.clickableParent() = generateSequence(this) { it.parent as? View }.first { it.isClickable }

    private fun latestChoices(): AlertDialog {
        shadowOf(Looper.getMainLooper()).idle()
        return (ShadowDialog.getLatestDialog() as AlertDialog).also { assertTrue(it.isShowing) }
    }

    private fun AlertDialog.toggle(index: Int) {
        val list = listView
        val row = list.adapter.getView(index, null, list)
        list.performItemClick(row, index, list.adapter.getItemId(index))
    }

    private fun AlertDialog.confirm() {
        getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun candidateCountAndMultipleSettingsComeFromTheSchemeInDeclarationOrder() {
        val size = RuntimeSetting("page_size", "候选数量", multiple = false, fixed = false,
            values = (1..10).map { SettingValue(it.toString(), "$it 个", it == 6) })
        val fuzzy = RuntimeSetting("fuzzy_types", "模糊音", multiple = true, fixed = false, values = listOf(
            SettingValue("z", "Z", false), SettingValue("a", "A", true), SettingValue("b", "B", false)))
        val ordered = listOf(fuzzy, size.copy(id = "custom"), size.copy(id = "aux_types"),
            size, size.copy(id = "input_types")).inSchemeDisplayOrder()
        assertEquals(listOf("input_types", "page_size", "aux_types", "fuzzy_types", "custom"), ordered.map { it.id })
        assertEquals((1..10).map(Int::toString), ordered[1].values.map { it.id })
        assertEquals(listOf("z", "a", "b"), ordered[3].values.map { it.id })
        assertEquals(listOf("custom"), listOf(size.copy(id = "custom")).inSchemeDisplayOrder().map { it.id })
    }

    @Test fun legacyAuxiliaryRangeKeepsItsOffChoiceWithoutAnAuxiliarySelector() {
        val range = RuntimeSetting("direct_aux_mode", "直接辅助", multiple = false, fixed = false,
            values = listOf(SettingValue("char", "逐字辅", false), SettingValue("off", "关闭", true)))
        val groups = listOf("z_custom", "fuzzy_types", "direct_aux_mode", "a_custom", "aux_types", "page_size", "input_types")
        val ordered = groups.map { range.copy(id = it) }.inSchemeDisplayOrder()
        assertEquals(listOf("input_types", "page_size", "aux_types", "direct_aux_mode", "fuzzy_types", "z_custom", "a_custom"),
            ordered.map { it.id })
        assertEquals(range, ordered.single { it.id == "direct_aux_mode" })
    }

    @Test fun auxiliaryRowsFollowTheEngineAfterDirectIndirectAndOffSelections() {
        var mode = "off"
        var table = "wanxiang"
        val writes = mutableListOf<String>()
        fun group(id: String, selected: String, choices: List<String> = listOf(selected), fixed: Boolean = false) =
            RawConfig(id, arrayOf(RawConfig("Fixed", fixed), RawConfig("Values", choices.map {
                RawConfig(it, arrayOf(RawConfig("Selected", it == selected)))
            }.toTypedArray())))

        // Return the visible groups in a different order from the card. The engine owns visibility.
        fun settings(): RawConfig {
            val groups = buildList {
                add(group("fuzzy_types", "none"))
                if (mode != "off") {
                    add(group("enable_aux_yield", "false", listOf("false", "true")))
                    if (mode == "aux_direct") add(group("direct_aux_mode", "word", fixed = true))
                    add(group("aux_types", table, listOf("wanxiang", "moqi")))
                }
                add(group("aux_input", mode, listOf("aux_direct", "aux_indirect", "off")))
                add(group("page_size", "6"))
            }
            return RawConfig(arrayOf(target, RawConfig("Groups", groups.toTypedArray())))
        }
        withSelector(read = { path ->
            when (path) {
                "schema-selector" -> selector
                "runtime-settings/a" -> settings()
                else -> error("Unexpected scheme query $path")
            }
        }, write = { path, command ->
            assertEquals("runtime-setting", path)
            assertEquals(target, command["Target"])
            assertEquals("a", command["Schema"].value)
            val value = requireNotNull(command["Values"].subItems).single().name
            when (command["Group"].value) {
                "aux_input" -> mode = value
                "aux_types" -> table = value
                else -> error("Unexpected setting write")
            }
            writes += value
        }) {
            val direct = listOf("page_size", "aux_input", "aux_types", "direct_aux_mode", "enable_aux_yield", "fuzzy_types")
            val off = listOf("page_size", "aux_input", "fuzzy_types")
            fun rows(): List<String> {
                shadowOf(Looper.getMainLooper()).idle()
                return requireView().allViews.filterIsInstance<TextView>()
                    .filter { it.visibility == View.VISIBLE }.map { it.text.toString() }.filter { it in direct }.toList()
            }
            fun choose(group: String, index: Int) {
                find(group).clickableParent().performClick()
                latestChoices().toggle(index)
                shadowOf(Looper.getMainLooper()).idle()
            }

            find("A").clickableParent().performClick()
            assertEquals(off, rows())
            choose("aux_input", 0)
            assertEquals(direct, rows())
            val fixed = find(getString(R.string.rime_setting_fixed_value, "word"))
            assertFalse((fixed.parent.parent as View).isClickable)
            choose("aux_types", 1)
            choose("aux_input", 1)
            assertEquals(direct - "direct_aux_mode", rows())
            find("moqi")
            choose("aux_input", 2)
            assertEquals(off, rows())
            choose("aux_input", 0)
            assertEquals(direct, rows())
            find("moqi")
            assertEquals(listOf("aux_direct", "moqi", "aux_indirect", "off", "aux_direct"), writes)
        }
    }

    @Test fun failedSchemesAreRemovableButDoNotCountTowardsTheMinimum() {
        val context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_FcitxSettings_Base_Light)
        val items = listOf(MultiItem(true, "a", "A"), MultiItem(true, "b", "B", failed = true),
            MultiItem(false, "c", "C", failed = true), MultiItem(false, "d", "D"))
        val writes = mutableListOf<List<MultiItem>>()
        val list = SchemeSettingsList(context, items, 1, SchemeSettingsList.State(),
            onChooseKeyboard = { error("Unexpected keyboard change") },
            onSelectionChanged = { writes += it }, onLoad = { error("Unexpected read") },
            onChange = { _, _, _, _ -> error("Unexpected setting write") })
        fun checkbox(name: String) = list.root.allViews.filterIsInstance<CheckBox>().single { it.contentDescription == name }
        checkbox("A").performClick()
        assertTrue(checkbox("A").isChecked)
        assertTrue(writes.isEmpty())
        assertFalse(checkbox("C").isEnabled)
        checkbox("B").performClick()
        assertEquals(listOf("a"), writes.single().filter { it.selected }.map { it.id })
        assertFalse(checkbox("D").isEnabled)
    }

    @Test fun multiChoiceCommitsOneOrderedBatchAndDiscardsCancelledUnchangedAndStaleDrafts() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val context = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        controller.setup()
        try {
            exerciseMultipleChoice(context)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun collapsedCardShowsConfirmedValuesAndRelatedOptionsRefreshInPlace() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val context = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        controller.setup()
        val oldBinding = SchemaKeyboardBindings.profile("a")
        try {
            SchemaKeyboardBindings.bind("a", "水彩")
            val reads = mutableListOf<String>()
            val writes = mutableListOf<List<String>>()
            val list = SchemeSettingsList(context, listOf(MultiItem(true, "a", "Alpha")), 1,
                SchemeSettingsList.State(), onSelectionChanged = { error("unexpected deployment") },
                onLoad = { reads += it }, onChooseKeyboard = {},
                onChange = { _, _, values, _ -> writes += values })
            fun text(value: String) = list.root.allViews.filterIsInstance<TextView>().single { it.text.toString() == value }
            val layout = context.getString(R.string.rime_schema_keyboard_summary, "水彩")
            assertEquals(View.VISIBLE, text(layout).visibility)
            assertTrue(reads.isEmpty())
            val title = text("Alpha").clickableParent()
            title.performClick()
            val types = RuntimeSetting("input_types", "输入类型", false, false,
                listOf(SettingValue("pinyin", "全拼", true), SettingValue("zrm", "自然码", false)))
            val fuzzy = RuntimeSetting("fuzzy_types", "模糊音", true, false,
                listOf(SettingValue("zh", "zh/z", false), SettingValue("sh", "sh/s", false)))
            list.showOptions("a", listOf(types, fuzzy))
            val inputRow = text("输入类型").clickableParent()
            val fuzzyRow = text("模糊音").clickableParent()
            fuzzyRow.performClick()
            val draft = latestChoices().also { it.toggle(0) }
            val changed = types.copy(values = types.values.map { it.copy(selected = !it.selected) })
            list.showOptions("a", listOf(changed, fuzzy.copy()))
            assertSame(inputRow, text("自然码").clickableParent())
            assertSame(fuzzyRow, text("模糊音").clickableParent())
            draft.confirm()
            assertEquals(listOf("zh"), writes.single())
            val updated = fuzzy.copy(values = fuzzy.values.map { it.copy(selected = it.id == "zh") })
            list.showOptions("a", listOf(changed, updated))
            assertFalse(fuzzyRow.isEnabled)
            list.finishSaving("a", fuzzy.id)
            assertSame(fuzzyRow, text("zh/z").clickableParent())
            fuzzyRow.performClick()
            val stale = latestChoices()
            assertTrue(stale.listView.isItemChecked(0))
            stale.toggle(1)
            list.showOptions("a", listOf(changed, fuzzy))
            stale.confirm()
            assertEquals(1, writes.size)
            title.performClick()
            assertEquals(View.VISIBLE, text("自然码 · $layout").visibility)
            assertEquals(listOf("a"), reads)
            list.close()
        } finally {
            SchemaKeyboardBindings.bind("a", oldBinding)
            controller.pause().stop().destroy()
        }
    }

    private fun exerciseMultipleChoice(context: FragmentActivity) {
        val reads = mutableListOf<String>()
        val writes = mutableListOf<List<String>>()
        val items = listOf(MultiItem(true, "a", "Alpha"), MultiItem(true, "b", "Beta"))
        fun create(state: SchemeSettingsList.State) = SchemeSettingsList(context, items, 1, state,
            onChooseKeyboard = { error("Unexpected keyboard change") },
            onSelectionChanged = { error("Unexpected deployment") }, onLoad = { reads += it },
            onChange = { id, setting, values, legacy ->
                assertEquals("a", id)
                assertEquals("fuzzy_types", setting.id)
                assertFalse(legacy)
                writes += values
            })
        val list = create(SchemeSettingsList.State())
        val fixed = RuntimeSetting("input_types", "输入类型", multiple = false, fixed = true,
            values = listOf(SettingValue("pinyin", "全拼", true)))
        val fuzzy = RuntimeSetting("fuzzy_types", "模糊音", multiple = true, fixed = false,
            values = listOf(SettingValue("zh_z", "zh / z", false), SettingValue("sh_s", "sh / s", true),
                SettingValue("ch_c", "ch / c", false)))
        fun ViewGroup.text(label: String) = allViews.filterIsInstance<TextView>().single { it.text.toString() == label }
        list.root.text("Alpha").clickableParent().performClick()
        assertEquals(listOf("a"), reads)
        list.showOptions("a", listOf(fuzzy, fixed))
        list.root.text(context.getString(R.string.rime_setting_fixed_value, "全拼"))
        fun SchemeSettingsList.openChoices(): AlertDialog {
            root.text("模糊音").clickableParent().performClick()
            return latestChoices()
        }
        list.openChoices().apply { toggle(0); cancel() }
        shadowOf(Looper.getMainLooper()).idle()
        list.openChoices().apply {
            assertFalse(listView.isItemChecked(0))
            assertTrue(listView.isItemChecked(1))
            toggle(1)
            toggle(1)
            confirm()
        }
        assertTrue(writes.isEmpty())
        list.openChoices().apply {
            toggle(2)
            toggle(0)
            assertTrue(writes.isEmpty())
            confirm()
        }
        assertEquals(listOf("zh_z", "sh_s", "ch_c"), writes.single())
        list.showOptions("a", listOf(fuzzy, fixed))
        list.finishSaving("a", "fuzzy_types")
        list.root.text("sh / s")
        val restored = create(list.state())
        restored.loadExpanded()
        assertEquals(listOf("a", "a"), reads)
        restored.showOptions("a", listOf(fuzzy, fixed))
        restored.openChoices().apply { toggle(1); confirm() }
        assertEquals(emptyList<String>(), writes[1])
        restored.finishSaving("a", "fuzzy_types")
        val stale = restored.openChoices()
        stale.toggle(2)
        restored.showOptions("a", listOf(fixed))
        stale.confirm()
        restored.showOptions("a", listOf(fuzzy, fixed))
        val closed = restored.openChoices()
        closed.toggle(0)
        restored.close()
        closed.confirm()
        assertEquals(2, writes.size)
    }
}
