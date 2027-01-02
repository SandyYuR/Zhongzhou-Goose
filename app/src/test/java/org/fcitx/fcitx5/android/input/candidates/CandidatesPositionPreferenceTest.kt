/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input.candidates

import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.view.inputmethod.CursorAnchorInfo
import org.fcitx.fcitx5.android.input.composingAnchor
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.input.candidates.floating.FloatingCandidatesMode
import org.fcitx.fcitx5.android.input.candidates.floating.FloatingCandidatesPosition
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class CandidatesPositionPreferenceTest {
    private val storage =
        RuntimeEnvironment.getApplication().getSharedPreferences("candidate-positions", Context.MODE_PRIVATE)

    @Test
    fun keepsSavedAlwaysPositionAndDefaultPhysicalPlacement() {
        storage.edit().putString("virtual_keyboard_candidates_position", "BottomRight").apply()
        val prefs = AppPrefs(storage).candidates

        assertEquals(
            FloatingCandidatesPosition.BottomRight,
            prefs.windowPosition(FloatingCandidatesMode.Always, virtualKeyboard = true)
        )
        assertNull(prefs.windowPosition(FloatingCandidatesMode.InputDevice, virtualKeyboard = false))

        prefs.physicalKeyboardPosition.setValue(FloatingCandidatesPosition.FollowCursor)
        val restored = AppPrefs(storage).candidates
        assertEquals(
            FloatingCandidatesPosition.FollowCursor,
            restored.windowPosition(FloatingCandidatesMode.InputDevice, virtualKeyboard = false)
        )
        assertEquals(FloatingCandidatesPosition.BottomRight, restored.virtualKeyboardPosition.getValue())
    }

    @Test
    fun composingStartUsesTheDocumentOffsetAndAnExplicitCaretWins() {
        val info = CursorAnchorInfo.Builder()
            .setMatrix(Matrix())
            .setComposingText(12, "ni")
            .addCharacterBounds(0, 1f, 2f, 3f, 4f, CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION)
            .addCharacterBounds(12, 35f, 65f, 55f, 85f, CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION)
            .setInsertionMarkerLocation(75f, 65f, 80f, 85f, CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION)
            .build()
        assertEquals(RectF(35f, 65f, 55f, 85f), info.composingAnchor(false))
        assertNull(info.composingAnchor(true))
        assertNull(CursorAnchorInfo.Builder().setComposingText(12, "ni").build().composingAnchor(false))
    }

    @Test fun scrolledOutComposingStartFallsBackToTheVisibleCaret() {
        fun anchor(flags: Int) = CursorAnchorInfo.Builder().setMatrix(Matrix())
            .setComposingText(12, "ni")
            .addCharacterBounds(12, -320f, 10f, -300f, 30f, flags)
            .setInsertionMarkerLocation(200f, 10f, 25f, 30f, CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION)
            .build().composingAnchor(false)
        assertNull(anchor(CursorAnchorInfo.FLAG_HAS_INVISIBLE_REGION))
        assertEquals(RectF(-320f, 10f, -300f, 30f), anchor(0))
    }

    @Test
    fun configuresOnlyTheFloatingWindowUsedByTheCurrentInputDevice() {
        val prefs = AppPrefs(storage).candidates
        val positionUi = prefs.managedPreferencesUi.single { it.key == prefs.physicalKeyboardPosition.key }

        prefs.physicalKeyboardPosition.setValue(FloatingCandidatesPosition.TopRight)
        prefs.mode.setValue(FloatingCandidatesMode.InputDevice)
        assertTrue(positionUi.isEnabled())
        assertNull(prefs.windowPosition(FloatingCandidatesMode.InputDevice, virtualKeyboard = true))
        assertEquals(
            FloatingCandidatesPosition.TopRight,
            prefs.windowPosition(FloatingCandidatesMode.InputDevice, virtualKeyboard = false)
        )

        prefs.physicalKeyboardHorizontalCandidateBar.setValue(true)
        assertFalse(positionUi.isEnabled())
        assertNull(prefs.windowPosition(FloatingCandidatesMode.InputDevice, virtualKeyboard = false))
    }
}
