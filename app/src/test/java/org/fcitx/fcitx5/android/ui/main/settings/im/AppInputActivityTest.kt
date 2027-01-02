/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.im

import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputLayout
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.CapabilityFlag
import org.fcitx.fcitx5.android.core.CapabilityFlags
import org.fcitx.fcitx5.android.data.prefs.AppInputPreferences
import org.fcitx.fcitx5.android.data.prefs.AppInputRule
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestShadow
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.ui.main.settings.search.SettingsSearchIndex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class])
class AppInputActivityTest {
    @Test fun manualPackageEditingSavesOnlyChosenFieldsAndCanRestoreInheritance() {
        val controller = Robolectric.buildActivity(AppInputActivity::class.java).setup()
        val activity = controller.get()
        val prefs = AppInputPreferences(activity)
        try {
            assertEquals(AppInputActivity::class.java, SettingsSearchIndex.entries(activity)
                .single { it.titleRes == R.string.app_input_title }.activityClass)
            val input = activity.findViewById<EditText>(R.id.packageInput)
            val edit = activity.findViewById<View>(R.id.editRule)
            assertFalse(activity.findViewById<MaterialSwitch>(R.id.remember).isChecked)
            assertEquals(View.GONE, activity.findViewById<View>(R.id.historyActions).visibility)
            input.setText("bad package")
            edit.performClick()
            assertNotNull(activity.findViewById<TextInputLayout>(R.id.packageField).error)
            input.setText(" bin.mt.plus ")
            edit.performClick()
            activity.supportFragmentManager.executePendingTransactions()
            shadowOf(Looper.getMainLooper()).idle()
            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.findViewById<Spinner>(R.id.app_input_language_value)!!.setSelection(2)
            dialog.findViewById<Spinner>(R.id.app_input_width_value)!!.setSelection(1)
            dialog.findViewById<Spinner>(R.id.app_input_preedit_value)!!.setSelection(1)
            val extra = dialog.findViewById<EditText>(R.id.app_input_extra_value)!!
            extra.setText("private_mode=0")
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            assertNotNull(dialog.findViewById<TextInputLayout>(R.id.extraField)!!.error)
            assertNull(prefs.rule("bin.mt.plus"))
            extra.setText("simplification=1")
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(AppInputRule("No", mapOf("ascii_mode" to true, "full_shape" to false, "simplification" to true)),
                prefs.rule("bin.mt.plus"))
            assertNull(prefs.rule("bin.mt.plus.other"))
            input.setText("bin.mt.plus")
            edit.performClick()
            activity.supportFragmentManager.executePendingTransactions()
            val existing = ShadowDialog.getLatestDialog() as AlertDialog
            assertEquals(2, existing.findViewById<Spinner>(R.id.app_input_language_value)!!.selectedItemPosition)
            existing.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(prefs.rules().isEmpty())
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun recentPackagesRequireOptInAndIgnoreSensitiveInternalAndInvalidEditors() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppInputPreferences(context)
        val flags = CapabilityFlags.DefaultFlags
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString("app_input_remember_recent", "true").apply()
        assertFalse(prefs.rememberRecent)
        prefs.remember("ignored.app", flags)
        prefs.rememberRecent = true
        try {
            for (type in listOf(CapabilityFlag.Password, CapabilityFlag.Sensitive, CapabilityFlag.Disable)) {
                prefs.remember("sensitive.app", CapabilityFlags(type))
            }
            prefs.remember("invalid/name", flags)
            prefs.remember(context.packageName, flags)
            assertEquals(emptyList<String>(), prefs.recentPackages())
            repeat(15) { prefs.remember("test.app$it", flags) }
            prefs.remember("test.app8", flags)
            assertEquals(12, prefs.recentPackages().size)
            assertEquals(listOf("test.app8", "test.app14"), prefs.recentPackages().take(2))
            prefs.rememberRecent = false
            prefs.rememberRecent = true
            assertTrue(prefs.recentPackages().isEmpty())
        } finally {
            prefs.rememberRecent = false
        }
    }
}
