/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations.RuntimeSetting
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations.SettingValue
import org.fcitx.fcitx5.android.core.FcitxAPI
import org.fcitx.fcitx5.android.core.FcitxImmediateState
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.daemon.FcitxConnection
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
import org.robolectric.shadows.ShadowToast
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class])
class SchemeSettingsFeedbackTest {
    @Test fun unavailableListAndFailedOptionReadsCanBeRetriedWithoutReadingOtherSchemes() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val activity = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        var ready = false
        val deployments = mutableListOf<RawConfig>()
        var failRead = true
        val reads = mutableListOf<String>()
        val target = RawConfig("Target", arrayOf(RawConfig("ConfigurationRevision", "1")))
        val unavailable = activity.getString(R.string.rime_engine_preparing_or_unavailable)
        val api = Proxy.newProxyInstance(FcitxAPI::class.java.classLoader, arrayOf(FcitxAPI::class.java)) { _, method, args ->
            if (method.name == "getSchemeConfigurationRevision") return@newProxyInstance MutableStateFlow(1L)
            if (method.name == "setAddonSubConfig") {
                assertEquals("schema-selector", args!![1])
                deployments += args[2] as RawConfig
                error("模拟部署失败")
            }
            check(method.name == "getAddonSubConfig")
            when (val path = args!![1] as String) {
                "schema-selector" -> if (ready) RawConfig(arrayOf(RawConfig("Items", "1\ta\tA\n0\tb\tB"), target))
                    else RawConfig(arrayOf(RawConfig("Error", unavailable)))
                "runtime-settings/a", "input-types/a" -> {
                    reads += path
                    check(!failRead) { unavailable }
                    RawConfig(arrayOf(target))
                }
                else -> error("Unexpected scheme query $path")
            }
        } as FcitxAPI
        FcitxDaemonTestShadow.install(object : FcitxDaemonTestDelegate {
            override fun connect(name: String) = object : FcitxConnection {
                override val lifecycleScope = activity.lifecycleScope
                override suspend fun <T> runOnReady(block: suspend FcitxAPI.() -> T) = block(api)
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
            fun find(text: String): TextView {
                shadowOf(Looper.getMainLooper()).idle()
                val root = fragment.requireView()
                root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY))
                root.layout(0, 0, 1080, 1600)
                return root.allViews.filterIsInstance<TextView>().first { it.text.toString() == text && it.visibility == View.VISIBLE }
            }
            find(unavailable)
            ready = true
            find(activity.getString(R.string.ui_retry)).performClick()
            val options = find("A").clickableParent()
            assertTrue(reads.isEmpty())
            options.performClick()
            val retry = find(activity.getString(R.string.rime_runtime_settings_retry))
            assertEquals(unavailable, ShadowToast.getTextOfLatestToast())
            assertEquals(listOf("runtime-settings/a"), reads)
            failRead = false
            retry.performClick()
            find(activity.getString(R.string.rime_scheme_settings_empty))
            assertEquals(listOf("runtime-settings/a", "runtime-settings/a", "input-types/a"), reads)

            fun checkboxB() = fragment.requireView().allViews.filterIsInstance<CheckBox>()
                .single { it.contentDescription == "B" }
            assertTrue(checkboxB().performClick())
            find(activity.getString(R.string.rime_scheme_settings_empty))
            assertEquals("模拟部署失败", ShadowToast.getTextOfLatestToast())
            assertEquals(target, deployments.single()["Target"])
            assertEquals("1\ta\tA\n1\tb\tB", deployments.single()["Items"].value)
            assertFalse(checkboxB().isChecked)
            assertTrue(checkboxB().isEnabled)
        } finally {
            controller.pause().stop().destroy()
            FcitxDaemonTestShadow.reset()
        }
    }

    private fun View.clickableParent() = generateSequence(this) { it.parent as? View }.first { it.isClickable }

    @Test fun candidateCountAndMultipleSettingsComeFromTheSchemeInDeclarationOrder() {
        val size = RuntimeSetting("page_size", "候选数量", multiple = false, fixed = false,
            values = (1..10).map { SettingValue(it.toString(), "$it 个", it == 6) })
        val fuzzy = RuntimeSetting("fuzzy_types", "模糊音", multiple = true, fixed = false, values = listOf(
            SettingValue("z", "Z", false), SettingValue("a", "A", true), SettingValue("b", "B", false)))
        val ordered = listOf(fuzzy, size.copy(id = "custom"), size.copy(id = "aux_types"),
            size, size.copy(id = "input_types")).inSchemeDisplayOrder()
        assertEquals(listOf("input_types", "page_size", "aux_types", "fuzzy_types", "custom"), ordered.map { it.id })
        assertEquals((1..10).map(Int::toString), ordered[1].values.map { it.id })
        assertEquals(listOf("z", "a"), fuzzy.withChecked("z", true))
        assertEquals(emptyList<String>(), fuzzy.withChecked("a", false))
        assertEquals(listOf("custom"), listOf(size.copy(id = "custom")).inSchemeDisplayOrder().map { it.id })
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

    @Test fun expandingAndSavingOneGroupPreservesTheOthersAndUsesOwnerReadback() {
        val context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_FcitxSettings_Base_Light)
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
            values = listOf(SettingValue("zh_z", "zh / z", false), SettingValue("sh_s", "sh / s", true)))
        fun ViewGroup.text(label: String) = allViews.filterIsInstance<TextView>().single { it.text.toString() == label }
        list.root.text("Alpha").clickableParent().performClick()
        assertEquals(listOf("a"), reads)
        list.showOptions("a", listOf(fuzzy, fixed))
        list.root.text(context.getString(R.string.rime_setting_fixed_value, "全拼"))
        list.root.text("模糊音").clickableParent().performClick()
        fun ViewGroup.option(label: String) = allViews.filterIsInstance<CheckBox>().single { it.text.toString() == label }
        list.root.option("zh / z").performClick()
        assertEquals(listOf("zh_z", "sh_s"), writes.single())
        list.showOptions("a", listOf(fuzzy, fixed))
        list.setSaving(false)
        assertFalse(list.root.option("zh / z").isChecked)
        val restored = create(list.state())
        restored.loadExpanded()
        assertEquals(listOf("a", "a"), reads)
        restored.showOptions("a", listOf(fuzzy, fixed))
        assertTrue(restored.root.option("sh / s").isChecked)
        restored.close()
        restored.root.option("zh / z").performClick()
        assertEquals(1, writes.size)
    }
}
