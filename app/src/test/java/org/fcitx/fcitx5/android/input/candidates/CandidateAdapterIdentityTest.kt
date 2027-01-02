/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input.candidates

import android.app.Activity
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.core.CandidateActionContext
import org.fcitx.fcitx5.android.core.CandidateSelectionTarget
import org.fcitx.fcitx5.android.core.CandidateWord
import org.fcitx.fcitx5.android.core.FcitxEvent
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.theme.ThemePreset
import org.fcitx.fcitx5.android.input.TouchEventReceiverWindow
import org.fcitx.fcitx5.android.input.floatingCandidateMinWidth
import org.fcitx.fcitx5.android.input.candidates.floating.FloatingCandidatesOrientation
import org.fcitx.fcitx5.android.input.candidates.floating.PagedCandidatesUi
import org.fcitx.fcitx5.android.input.candidates.horizontal.HorizontalCandidateViewAdapter
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import splitties.dimensions.dp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class CandidateAdapterIdentityTest {
    @Test fun horizontalAdapterHandlesHashCollisionsAndRepeatedCandidatesWithFreshTargets() = fixture { activity ->
        val (first, second) = collidingCandidates()
        val adapter = HorizontalCandidateViewAdapter(ThemePreset.MaterialLight)
        val view = RecyclerView(activity).apply {
            layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
            itemAnimator = null
            this.adapter = adapter
        }
        activity.setContentView(view)
        assertFalse(adapter.hasStableIds())
        adapter.updateCandidates(arrayOf(first.target(1, 0), second.target(1, 1)), 3)
        layout(view)
        val original = view.findViewHolderForAdapterPosition(0) as CandidateViewHolder

        // Different rows can collide, and an inserted row can repeat another row's entire content.
        val next = arrayOf(second.target(2, 0), first.target(2, 1), first.target(2, 2))
        adapter.updateCandidates(next, 3, activeIndex = 2)
        assertNull(original.selectionFor(adapter.candidates[0]))
        layout(view)
        assertHorizontalRows(view, adapter, next)

        val removed = arrayOf(second.target(3, 0), first.target(3, 1))
        adapter.updateCandidates(removed, 2)
        layout(view)
        assertHorizontalRows(view, adapter, removed)
    }

    @Test fun floatingAdapterKeepsCollidingAndRepeatedRowsSeparateFromItsPaginationRow() = fixture { activity ->
        val (first, second) = collidingCandidates()
        val clicks = mutableListOf<Int>()
        var prev = 0
        var next = 0
        val ui = PagedCandidatesUi(activity, ThemePreset.MaterialLight, { textSize = 20f },
            { clicks += it }, { _, _, _ -> }, { prev++ }, { next++ }, 0f)
        activity.setContentView(ui.root)
        val adapter = ui.root.adapter!!
        assertFalse(adapter.hasStableIds())
        val data = FcitxEvent.PagedCandidateEvent.Data(
            arrayOf(first, second, first.copy()), 1,
            FcitxEvent.PagedCandidateEvent.LayoutHint.Vertical, true, true,
        )
        for (candidates in listOf(data.candidates, arrayOf(second, first))) {
            ui.update(data.copy(candidates = candidates), FloatingCandidatesOrientation.Vertical)
            layout(ui.root)
            assertEquals(candidates.size + 1, adapter.itemCount)
            candidates.forEachIndexed { index, candidate ->
                assertEquals(RecyclerView.NO_ID, adapter.getItemId(index))
                val holder = ui.root.findViewHolderForAdapterPosition(index) as PagedCandidatesUi.UiHolder.Candidate
                assertEquals(candidate.label + candidate.text + " " + candidate.comment, holder.ui.root.text.toString())
                assertTrue(holder.itemView.performClick())
                assertEquals(index, clicks.last())
            }
            val pagination = ui.root.findViewHolderForAdapterPosition(candidates.size) as PagedCandidatesUi.UiHolder.Pagination
            assertEquals(RecyclerView.NO_ID, adapter.getItemId(candidates.size))
            pagination.ui.prevIcon.performClick()
            pagination.ui.nextIcon.performClick()
        }
        assertEquals(2, prev)
        assertEquals(2, next)
    }

    @Test fun onlyAutomaticVerticalWidthFollowsTheFontAndCapsItsAllowance() = fixture { activity ->
        val panel = View(activity)
        val prefs = AppPrefs.getInstance().candidates
        prefs.windowMinWidth.setValue(0)
        prefs.fontSize.setValue(16)
        val small = panel.floatingCandidateMinWidth(vertical = true)
        assertEquals(0, panel.floatingCandidateMinWidth(vertical = false))
        prefs.fontSize.setValue(24)
        assertTrue(panel.floatingCandidateMinWidth(vertical = true) > small)
        prefs.fontSize.setValue(64)
        assertEquals(panel.dp(112), panel.floatingCandidateMinWidth(vertical = true))
        prefs.windowMinWidth.setValue(40)
        assertEquals(panel.dp(40), panel.floatingCandidateMinWidth(vertical = true))
        assertEquals(panel.dp(40), panel.floatingCandidateMinWidth(vertical = false))
    }

    @Test fun floatingWindowWheelRespectsPageLimitsAndReverseOrder() = fixture { activity ->
        val turns = mutableListOf<Int>()
        val ui = PagedCandidatesUi(activity, ThemePreset.MaterialLight, { textSize = 20f },
            {}, { _, _, _ -> }, { turns += -1 }, { turns += 1 }, 0f)
        activity.setContentView(ui.root)
        val first = FcitxEvent.PagedCandidateEvent.Data(
            arrayOf(CandidateWord("1 ", "甲", "")), 0,
            FcitxEvent.PagedCandidateEvent.LayoutHint.Vertical, hasPrev = false, hasNext = true)
        ui.update(first, FloatingCandidatesOrientation.Automatic)
        layout(ui.root)
        assertTrue(ui.isVertical)
        val receiver = TouchEventReceiverWindow(ui.root, ui::onPageScroll)
        val events = ReflectionHelpers.getField<PopupWindow>(receiver, "window").contentView
        var time = 1_000L
        fun scroll(delta: Float, source: Int = InputDevice.SOURCE_MOUSE, meta: Int = 0): Boolean {
            time += 20
            val properties = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
            val coords = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_VSCROLL, delta) }
            val motion = MotionEvent.obtain(time, time, MotionEvent.ACTION_SCROLL, 1, arrayOf(properties),
                arrayOf(coords), meta, 0, 1f, 1f, 1, 0, source, 0)
            return try { events.dispatchGenericMotionEvent(motion) } finally { motion.recycle() }
        }
        assertFalse(scroll(1f))
        assertFalse(scroll(-1f, meta = KeyEvent.META_CTRL_ON))
        assertFalse(scroll(-1f, source = InputDevice.SOURCE_TOUCHSCREEN))
        assertTrue(scroll(-.5f, source = InputDevice.SOURCE_TOUCHPAD))
        assertTrue(turns.isEmpty())
        assertTrue(scroll(-.5f, source = InputDevice.SOURCE_TOUCHPAD))
        assertEquals(listOf(1), turns)
        val last = first.copy(hasPrev = true, hasNext = false)
        ui.update(last, FloatingCandidatesOrientation.VerticalReversed)
        assertFalse(scroll(1f))
        assertTrue(scroll(-1f))
        assertEquals(listOf(1, -1), turns)
        ui.update(first, FloatingCandidatesOrientation.Horizontal)
        assertTrue(scroll(-.5f))
        time += 500
        assertTrue(scroll(-.5f))
        ui.update(first.copy(), FloatingCandidatesOrientation.Horizontal)
        assertTrue(scroll(-.5f))
        ui.root.visibility = View.GONE
        assertFalse(scroll(-1f))
        assertEquals(listOf(1, -1), turns)
    }

    private fun collidingCandidates(): Pair<CandidateWord, CandidateWord> {
        val first = CandidateWord("1 ", "候选", "aaa", true)
        val second = CandidateWord("2 ", "候选", "Baa", true)
        assertNotEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        return first to second
    }

    private fun CandidateWord.target(version: Long, index: Int) = copy().apply {
        selectionTarget = CandidateSelectionTarget(CandidateActionContext(9, version), index, false)
    }

    private fun assertHorizontalRows(view: RecyclerView, adapter: HorizontalCandidateViewAdapter,
        expected: Array<CandidateWord>) {
        assertEquals(expected.size, adapter.itemCount)
        expected.forEachIndexed { index, candidate ->
            assertEquals(RecyclerView.NO_ID, adapter.getItemId(index))
            val holder = view.findViewHolderForAdapterPosition(index) as CandidateViewHolder
            assertEquals(candidate, holder.candidate)
            assertEquals(candidate.selectionTarget, holder.selectionFor(adapter.candidates[index]))
        }
    }

    private fun layout(view: RecyclerView) {
        shadowOf(Looper.getMainLooper()).idle()
        view.measure(View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 1400, 800)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun fixture(block: (Activity) -> Unit) {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try { block(controller.get()) }
        finally { controller.pause().stop().destroy() }
    }
}
