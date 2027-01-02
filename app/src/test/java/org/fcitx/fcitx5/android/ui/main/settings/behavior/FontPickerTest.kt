/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior

import android.os.Looper
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.allViews
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Job
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.input.font.FontSet
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "zh-rCN-mdpi", application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class])
class FontPickerTest {
    @Test fun filteredDragAndCheckboxChangesKeepHiddenFallbacksInOrder() {
        val files = listOf("a.ttf", "b.ttf", "c.ttf", "d.ttf")
        val picker = FontPickerOrder(listOf("a.ttf", "missing.otf", "b.ttf", "c.ttf"), files)
        picker.filter("TTF")
        assertEquals(3, picker.priority(1))
        assertFalse(picker.move(0, 3))
        assertTrue(picker.move(2, 0))
        assertEquals(listOf("c.ttf", "missing.otf", "a.ttf", "b.ttf"), picker.selection)
        picker.setChecked(3, true)
        picker.filter("missing")
        assertEquals("missing.otf", picker.name(0))
        picker.setChecked(0, false)
        assertEquals(listOf("c.ttf", "a.ttf", "b.ttf", "d.ttf"), picker.selection)
        picker.filter("")
        assertTrue(picker.move(0, 2))
        assertEquals(listOf("a.ttf", "b.ttf", "c.ttf", "d.ttf"), picker.selection)
    }

    @Test fun confirmingAnEmptySearchPreservesMissingFontsAndDraftSampleSizes() {
        val controller = Robolectric.buildActivity(FontsetEditorActivity::class.java).setup()
        try {
            val editor = controller.get()
            val files: MutableMap<String, MutableList<String>> = ReflectionHelpers.getField(editor, "selectedFonts")
            val sizes: MutableMap<String, Float> = ReflectionHelpers.getField(editor, "selectedFontSizes")
            val missing = "missing-test-font.ttf"
            files["cand_font"] = mutableListOf(missing)
            sizes["cand_font"] = 26f
            sizes["comment_font"] = 13f
            ReflectionHelpers.callInstanceMethod<Void>(editor, "refreshRows")
            val job: Job = ReflectionHelpers.getField(editor, "previewJob")
            val main = shadowOf(Looper.getMainLooper())
            val deadline = System.nanoTime() + 5_000_000_000L
            while (!job.isCompleted && System.nanoTime() < deadline) {
                Thread.sleep(5)
                main.idle()
            }
            assertTrue(job.isCompleted && !job.isCancelled)
            val labels = editor.window.decorView.allViews.filterIsInstance<TextView>()
            val missingLabel = editor.getString(R.string.font_file_missing_name, missing)
            assertTrue(labels.any { it.text.toString() == missingLabel })
            val sample = labels.first { it.text.startsWith(editor.getString(R.string.fontset_sample_candidate)) }
            assertEquals(26f, sample.textSize, 0.5f)
            val text = sample.text as Spanned
            assertEquals(13, text.getSpans(0, text.length, AbsoluteSizeSpan::class.java).single().size)
            sample.performClick()
            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            val views = dialog.window!!.decorView.allViews
            val list = views.filterIsInstance<RecyclerView>().single()
            val search = views.filterIsInstance<EditText>().single()
            search.setText("MISSING-test")
            assertEquals(1, list.adapter!!.itemCount)
            search.setText("no_such_result")
            assertEquals(0, list.adapter!!.itemCount)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            main.idle()
            assertFalse(dialog.isShowing)
            val config = ReflectionHelpers.callInstanceMethod<FontSet>(editor, "buildSelectedConfig")
            assertEquals(listOf(missing), config.fonts["cand_font"])
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
