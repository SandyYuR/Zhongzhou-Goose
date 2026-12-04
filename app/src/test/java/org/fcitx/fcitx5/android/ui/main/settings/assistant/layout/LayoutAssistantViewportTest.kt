/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant.layout

import android.app.Activity
import android.app.Application
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.widget.NestedScrollView
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.KeyboardEditorChrome
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.KeyboardEditorWorkspace
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "mdpi", application = Application::class)
class LayoutAssistantViewportTest {
    @Test fun assistantOwnsABoundedViewportInPortraitLandscapeAndShortWindows() {
        val controller = Robolectric.buildActivity(Activity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_FcitxSettings_Base_Light)
        controller.setup()
        try {
            val history = ScrollView(activity).apply { addView(TextView(activity).apply { text = "Long history"; minHeight = 3000 }) }
            val controls = TextView(activity).apply { text = "Request / Apply"; minHeight = 96 }
            val assistant = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                addView(history, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(controls, LinearLayout.LayoutParams(-1, 96))
            }
            val tabs = TextView(activity).apply { text = "Keys / Structure / Assistant"; minHeight = 48 }
            val preview = View(activity).apply { minimumHeight = 400 }
            val properties = TextView(activity).apply { minHeight = 3000 }
            val workspace = KeyboardEditorWorkspace(activity, TextView(activity), TextView(activity), preview, properties, tabs, assistant)
            val chrome = KeyboardEditorChrome(activity, Toolbar(activity).apply { minimumHeight = 56 }, workspace)
            activity.setContentView(chrome)
            workspace.showAssistantPanel(true)
            listOf(600 to 900, 1000 to 480, 600 to 360).forEach { (width, height) ->
                chrome.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                chrome.layout(0, 0, width, height)
                assertTrue(tabs.isShown)
                assertTrue(assistant.height > 96)
                assertTrue(history.height > 0)
                assertTrue(controls.bottom <= assistant.height)
                assertFalse(preview.isShown)
                assertFalse(properties.isShown)
                assertFalse(assistant.parent is NestedScrollView)
                val assistantY = IntArray(2).also(assistant::getLocationOnScreen)[1]
                val chromeY = IntArray(2).also(chrome::getLocationOnScreen)[1]
                assertTrue("Assistant bottom must remain in the visible window", assistantY + assistant.height <= chromeY + height)
                val titleHeight = chrome.findViewById<Toolbar>(R.id.layout_editor_top_bar).height
                assertEquals(height - titleHeight - tabs.height, assistant.height)
            }
            workspace.showAssistantPanel(false)
            assertEquals(View.GONE, assistant.visibility)
            assertEquals(View.VISIBLE, chrome.findViewById<NestedScrollView>(R.id.layout_editor_properties_scroll).visibility)
        } finally { controller.pause().stop().destroy() }
    }
}
