/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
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
        var failRead = true
        val reads = mutableListOf<String>()
        val target = RawConfig("Target", arrayOf(RawConfig("ConfigurationRevision", "1")))
        val unavailable = activity.getString(R.string.rime_engine_preparing_or_unavailable)
        val api = Proxy.newProxyInstance(FcitxAPI::class.java.classLoader, arrayOf(FcitxAPI::class.java)) { _, method, args ->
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
            val options = find(activity.getString(R.string.rime_runtime_settings))
            assertTrue(reads.isEmpty())
            options.performClick()
            val retry = find(activity.getString(R.string.rime_runtime_settings_retry))
            assertEquals(unavailable, ShadowToast.getTextOfLatestToast())
            assertEquals(listOf("runtime-settings/a"), reads)
            failRead = false
            retry.performClick()
            find(activity.getString(R.string.rime_runtime_settings))
            assertEquals(activity.getString(R.string.rime_scheme_settings_empty), ShadowToast.getTextOfLatestToast())
            assertEquals(listOf("runtime-settings/a", "runtime-settings/a", "input-types/a"), reads)
        } finally {
            controller.pause().stop().destroy()
            FcitxDaemonTestShadow.reset()
        }
    }
}
