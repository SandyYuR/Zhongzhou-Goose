/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.setup

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.FcitxAPI
import org.fcitx.fcitx5.android.core.FcitxImmediateState
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.core.RimeSchemaMenu
import org.fcitx.fcitx5.android.core.engine.RimeEngineKind
import org.fcitx.fcitx5.android.core.engine.RimeEngineSelection
import org.fcitx.fcitx5.android.core.engine.RimeEngineState
import org.fcitx.fcitx5.android.daemon.FcitxConnection
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestDelegate
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestShadow
import org.fcitx.fcitx5.android.ui.main.MainActivity
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.ui.main.settings.im.RimeEngineManagerActivity
import org.fcitx.fcitx5.android.ui.main.settings.im.RimeImportActivity
import org.fcitx.fcitx5.android.ui.main.wanxiang.WanxiangUpdateActivity
import org.fcitx.fcitx5.android.utils.InputMethodUtil
import org.fcitx.fcitx5.android.utils.parcelable
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class, SetupSchemeGuideTest.SelectedIme::class])
class SetupSchemeGuideTest {
    @Implements(InputMethodUtil::class, isInAndroidSdk = false)
    class SelectedIme {
        @Implementation fun isEnabled() = true
        @Implementation fun isSelected() = true
    }

    private fun selector(items: String) = RawConfig(arrayOf(RawConfig("Items", items)))

    @Test fun activeEngineDeterminesGuidanceAndOnlyBuiltinCanImportProfiles() {
        val builtin = RimeEngineState()
        for (kind in RimeEngineKind.entries) {
            val state = if (kind == RimeEngineKind.BUILTIN) builtin else
                RimeEngineState(active = RimeEngineSelection(kind, "fixture"))
            for (evo in listOf(false, true)) {
                val guide = requireNotNull(SetupSchemeGuide.from(selector(""), state, evo))
                assertEquals(if (evo) R.string.setup_scheme_evo else R.string.setup_scheme_classic, guide.hint)
                assertEquals(SchemeSource.Wanxiang, guide.sources.first())
                assertEquals(kind == RimeEngineKind.BUILTIN, SchemeSource.Archive in guide.sources)
                assertTrue(SchemeSource.Engine in guide.sources && SchemeSource.Backup in guide.sources)
            }
        }
        val installed = requireNotNull(SetupSchemeGuide.from(selector("0\tmy_schema\t本地方案"), builtin, false))
        assertEquals(SchemeSource.Installed, installed.sources.first())
        val error = RawConfig(arrayOf(RawConfig("Items", ""), RawConfig("Error", "busy")))
        assertNull(SetupSchemeGuide.from(error, builtin, false))
    }

    @Test fun completedSetupShowsOptionalDestinationsOnlyUntilASchemeIsDeployed() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java)
        val activity = controller.get().apply { setTheme(R.style.Theme_FcitxSettings_Base_Light) }
        val revision = MutableStateFlow(1L)
        var menu = RimeSchemaMenu(1, "", emptyList())
        val api = Proxy.newProxyInstance(FcitxAPI::class.java.classLoader, arrayOf(FcitxAPI::class.java)) { _, method, _ ->
            when (method.name) {
                "getSchemeConfigurationRevision" -> revision
                "rimeSchemaMenu" -> menu
                "getAddonSubConfig" -> selector("")
                "getEngineUsesBuiltinEvo" -> false
                else -> error("Unexpected API call: $method")
            }
        } as FcitxAPI
        var connections = 0
        FcitxDaemonTestShadow.install(object : FcitxDaemonTestDelegate {
            override fun connect(name: String) = object : FcitxConnection {
                init { connections++ }
                override val lifecycleScope = activity.lifecycleScope
                override suspend fun <T> runOnReady(block: suspend FcitxAPI.() -> T) = block(api)
                override fun runIfReady(block: suspend FcitxAPI.() -> Unit) = error("unexpected background read")
                override fun <T> runImmediately(block: FcitxImmediateState.() -> T): T = error("unexpected synchronous read")
            }
            override fun disconnect(name: String) { connections-- }
        })
        try {
            controller.setup()
            val fragment = SetupFragment().apply { arguments = bundleOf(SetupFragment.PAGE to SetupPage.Select) }
            activity.supportFragmentManager.beginTransaction().add(android.R.id.content, fragment).commitNow()
            val options = fragment.requireView().findViewById<View>(R.id.scheme_options)
            val main = shadowOf(Looper.getMainLooper())
            val deadline = System.nanoTime() + 5_000_000_000L
            while (options.visibility != View.VISIBLE && System.nanoTime() < deadline) {
                Thread.sleep(5)
                main.idle()
            }
            fragment.sync()
            assertFalse(SetupPage.hasUndonePage())
            assertEquals(1, connections)
            assertEquals(View.VISIBLE, options.visibility)
            val host = shadowOf(activity)
            assertNull(host.nextStartedActivity)
            fun click(label: Int) = fragment.requireView().allViews.filterIsInstance<TextView>()
                .single { it.text.toString() == activity.getString(label) }.performClick()
            click(R.string.wanxiang_update)
            assertEquals(WanxiangUpdateActivity::class.java.name, host.nextStartedActivity.component!!.className)
            click(R.string.direct_rime_import)
            assertEquals(RimeImportActivity::class.java.name, host.nextStartedActivity.component!!.className)
            click(R.string.rime_engine_variants_title)
            assertEquals(RimeEngineManagerActivity::class.java.name, host.nextStartedActivity.component!!.className)
            click(R.string.setup_scheme_restore)
            assertEquals(SettingsRoute.DataBackup, host.nextStartedActivity.parcelable<SettingsRoute>(MainActivity.EXTRA_SETTINGS_ROUTE))
            menu = RimeSchemaMenu(1, "a", listOf(RimeSchemaMenu.Entry("a", "A")))
            revision.value++
            main.idle()
            assertEquals(View.GONE, options.visibility)
            assertEquals(View.VISIBLE, fragment.requireView().findViewById<View>(R.id.completion_card).visibility)
            activity.supportFragmentManager.beginTransaction().remove(fragment).commitNow()
            main.idle()
            assertEquals(0, connections)
        } finally {
            controller.pause().stop().destroy()
            FcitxDaemonTestShadow.reset()
        }
    }
}
