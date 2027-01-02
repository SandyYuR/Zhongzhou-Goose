/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.theme

import android.content.ClipData
import android.content.Intent
import android.os.Looper
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.CheckBox
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.allViews
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.SplitKeyboardStateManager
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.data.theme.ThemePreset
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.utils.clipboardManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class CandidatePaletteTest {
    @Test fun desktopChannelOrderAndOriginalAlphaArePreserved() {
        fun parse(entry: String) = CandidatePaletteYaml.decode("preset_color_schemes: {demo: {$entry}}")
        assertEquals(mapOf("Bar" to 0x40332211), parse("back_color: 0x40112233, author: Louise"))
        assertEquals(mapOf("Bar" to 0xff332211.toInt()), parse("back_color: 0x112233"))
        assertEquals(mapOf("Bar" to 0x00112233), parse("back_color: '#00112233', color_format: argb"))
        assertEquals(mapOf("Bar" to 0x40112233), parse("back_color: 0x11223340, color_format: rgba"))
    }

    @Test fun malformedOrAmbiguousInputIsRejectedAsAWhole() {
        for (source in listOf(
            "preset_color_schemes: {a: {back_color: 0xabcdef}, b: {back_color: 0x123456}}",
            "preset_color_schemes: {a: {back_color: 0xabcdef, label_color: bad}}",
            "preset_color_schemes: {a: {back_color: 0xabcdef, back_color: 0x123456}}",
            "preset_color_schemes: {a: {layout: vertical}}",
            "preset_color_schemes: {a: {back_color: 0xabcdef, color_format: unknown}}",
            "preset_color_schemes: {a: {back_color: 0xabcdef}}\n---\nname: extra",
            "preset_color_schemes: {a: {back_color: 0xabcdef}}\n#" + "示".repeat(100_000),
        )) assertTrue(runCatching { CandidatePaletteYaml.decode(source) }.isFailure)
    }

    @Test fun pastedColorsStayInPreviewUntilConfirmedAndOnlyChangeSelectedFields() {
        val context = RuntimeEnvironment.getApplication()
        SplitKeyboardStateManager.init(context)
        val original = ThemePreset.PixelLight.deriveCustomNoBackground("Palette Draft").copy(
            candidateTextColor = 0x00112233, standaloneBarBackground = true)
        val intent = Intent(context, CustomThemeActivity::class.java).putExtra(CustomThemeActivity.ORIGIN_THEME, original)
        val controller = Robolectric.buildActivity(CustomThemeActivity::class.java, intent).setup()
        try {
            val activity = controller.get()
            val labels = activity.window.decorView.allViews.filterIsInstance<TextView>()
            fun control(label: Int) = labels.first { it.text.toString() == activity.getString(label) }
            control(R.string.theme_color_group_candidates).performClick()
            control(R.string.candidate_palette_copy).performClick()
            val clipboard = activity.clipboardManager
            val copied = CandidatePaletteYaml.decode(clipboard.primaryClip!!.getItemAt(0).text.toString())
            assertEquals(6, copied.size)
            assertEquals(original.candidateTextColor, copied.getValue("Candidate Text"))
            val code = "preset_color_schemes: {a: {name: other, back_color: 0x123456, " +
                "candidate_text_color: 0x400000ff, comment_text_color: 0x112233}}"
            clipboard.setPrimaryClip(ClipData.newPlainText("fixture", code))
            val paste = control(R.string.candidate_palette_paste)
            val main = shadowOf(Looper.getMainLooper())
            fun openPreview(): AlertDialog {
                paste.performClick()
                val deadline = System.nanoTime() + 5_000_000_000L
                while (!paste.isEnabled && System.nanoTime() < deadline) {
                    Thread.sleep(5)
                    main.idle()
                }
                main.idle()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(original, ReflectionHelpers.getField<Theme.Custom>(activity, "theme"))
                return dialog
            }
            openPreview().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            main.idle()
            assertEquals(original, ReflectionHelpers.getField<Theme.Custom>(activity, "theme"))
            val dialog = openPreview()
            val boxes = dialog.window!!.decorView.allViews.filterIsInstance<CheckBox>().toList()
            assertEquals(3, boxes.size)
            val sample = dialog.window!!.decorView.allViews.filterIsInstance<ThemeCandidatePreview>().single()
            fun commentColor(): Int {
                val suffix = activity.getString(R.string.theme_candidate_second_comment)
                val text = sample.allViews.filterIsInstance<TextView>().single { it.text.endsWith(suffix) }.text as Spanned
                return text.getSpans(text.length - suffix.length, text.length, ForegroundColorSpan::class.java)
                    .single().foregroundColor
            }
            assertEquals(0xff332211.toInt(), commentColor())
            boxes.single { it.text.startsWith(activity.getString(R.string.theme_color_candidate_comment)) }.performClick()
            assertEquals(original.candidateCommentColor, commentColor())
            boxes.single { it.text.startsWith(activity.getString(R.string.theme_color_bar)) }.performClick()
            main.idle()
            assertEquals(original, ReflectionHelpers.getField<Theme.Custom>(activity, "theme"))
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            // AlertDialog delivers button callbacks and dismissal through its handler.
            main.idle()
            assertFalse(dialog.isShowing)
            assertEquals(original.copy(candidateTextColor = 0x40ff0000), ReflectionHelpers.getField<Theme.Custom>(activity, "theme"))
            assertNull(ThemeManager.getTheme(original.name))
        } finally { controller.pause().stop().destroy() }
    }
}
