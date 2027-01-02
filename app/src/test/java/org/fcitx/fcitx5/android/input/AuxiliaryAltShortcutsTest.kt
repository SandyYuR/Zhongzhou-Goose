/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input

import android.app.Application
import android.view.InputDevice
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import org.fcitx.fcitx5.android.core.AuxiliaryCandidate
import org.fcitx.fcitx5.android.core.AuxiliaryPanel
import org.fcitx.fcitx5.android.core.AuxiliaryTarget
import org.fcitx.fcitx5.android.core.FcitxEvent
import org.fcitx.fcitx5.android.core.FcitxImmediateState
import org.fcitx.fcitx5.android.core.FormattedText
import org.fcitx.fcitx5.android.core.PanelTip
import org.fcitx.fcitx5.android.core.StrokeFilterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.InputDeviceBuilder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AuxiliaryAltShortcutsTest {
    private val left = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
    private val right = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON

    private val keyboards = listOf(14, 15).associateWith { id ->
        InputDeviceBuilder.newBuilder().setId(id).setName("Keyboard")
            .setSources(InputDevice.SOURCE_KEYBOARD).setKeyboardType(InputDevice.KEYBOARD_TYPE_ALPHABETIC)
            .build()
    }

    private fun key(
        code: Int = KeyEvent.KEYCODE_1,
        action: Int = KeyEvent.ACTION_DOWN,
        modifiers: Int = left,
        device: Int = 14,
        repeat: Int = 0,
        flags: Int = 0,
        source: Int = InputDevice.SOURCE_KEYBOARD
    ) = KeyEvent(10, 20, action, code, repeat, modifiers, device, 0, flags, source).also { event ->
        // ShadowInputEvent supplies its own device instead of consulting the input manager.
        keyboards[device]?.let { shadowOf(event).setDevice(it) }
    }

    private fun AuxiliaryAltShortcuts.dispatch(event: KeyEvent) =
        consumeContinuation(event) || (event.action == KeyEvent.ACTION_DOWN && onKeyDown(event))

    @Test fun ignoresAltGrKeypadOtherModifiersAndSyntheticEvents() {
        val keys = AuxiliaryAltShortcuts { error("Unrelated shortcut reached the panel") }
        for (meta in listOf(0, right, KeyEvent.META_ALT_ON, left or right, right or KeyEvent.META_CTRL_ON,
            left or KeyEvent.META_CTRL_ON, left or KeyEvent.META_SHIFT_ON, left or KeyEvent.META_META_ON)) {
            assertFalse(keys.dispatch(key(modifiers = meta)))
        }
        for (code in listOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT, KeyEvent.KEYCODE_0,
            KeyEvent.KEYCODE_NUMPAD_1, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A)) {
            assertFalse(keys.dispatch(key(code)))
        }
        for (flag in listOf(KeyEvent.FLAG_SOFT_KEYBOARD, KeyEvent.FLAG_VIRTUAL_HARD_KEY, KeyEvent.FLAG_FALLBACK)) {
            assertFalse(keys.dispatch(key(flags = flag)))
        }
        assertFalse(keys.dispatch(key(device = -1)))
        assertFalse(keys.dispatch(key(device = 0)))
        assertFalse(keys.dispatch(key(device = 77)))
        assertFalse(keys.dispatch(key(source = InputDevice.SOURCE_GAMEPAD)))
        assertFalse(keys.dispatch(key(repeat = 1)))
    }

    @Test fun releasesOnlyAcceptedDigitsEvenWhenTheEditorOrPanelChangesMidChord() {
        var enabled = true
        val positions = mutableListOf<Int>()
        val keys = AuxiliaryAltShortcuts { enabled && positions.add(it) }
        assertTrue(keys.dispatch(key()))
        assertTrue(keys.dispatch(key(KeyEvent.KEYCODE_9, modifiers = left or KeyEvent.META_NUM_LOCK_ON)))
        assertTrue(keys.dispatch(key(device = 15)))
        enabled = false
        assertFalse(keys.dispatch(key(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.ACTION_UP, modifiers = 0)))
        assertTrue(keys.dispatch(key(repeat = 1, modifiers = 0)))
        assertTrue(keys.dispatch(key(action = KeyEvent.ACTION_UP, modifiers = 0)))
        assertFalse(keys.dispatch(key(action = KeyEvent.ACTION_UP)))
        assertTrue(keys.dispatch(key(device = 15, action = KeyEvent.ACTION_UP, flags = KeyEvent.FLAG_CANCELED)))
        assertTrue(keys.dispatch(key(KeyEvent.KEYCODE_9, KeyEvent.ACTION_UP, modifiers = 0)))
        assertEquals(listOf(0, 8, 0), positions)
    }

    @Test fun aLostReleaseOrUnavailableItemCannotClaimTheNextPress() {
        var available = true
        val keys = AuxiliaryAltShortcuts { available }
        assertTrue(keys.dispatch(key()))
        available = false
        assertFalse(keys.dispatch(key()))
        available = true
        assertFalse(keys.dispatch(key(repeat = 1)))
        assertFalse(keys.dispatch(key(action = KeyEvent.ACTION_UP)))
    }

    @Test fun checksVisibleOrderAndThePublishedPanelRevisionBeforeClaimingAnEvent() {
        val target = AuxiliaryTarget(31, 42, 3)
        val candidate = AuxiliaryCandidate("word", "简码", "", target)
        val shown = AuxiliaryPanel(listOf(PanelTip("info", "提示")), listOf(candidate))
        val panel = FcitxEvent.InputPanelEvent.Data().copy(auxiliary = shown)
        val state = object : FcitxImmediateState {
            override val eventFlow = MutableSharedFlow<FcitxEvent<*>>()
            override var isReady = true
            override var acceptsInput = true
            override var inputSession = target.inputSession
            override val inputMethodEntryCached get() = error("unused")
            override val statusAreaActionsCached get() = error("unused")
            override val clientPreeditCached = FormattedText.Empty
            override var inputPanelCached = panel
        }
        assertEquals(target, state.auxiliaryShortcutTarget(shown, 0))
        assertNull(state.auxiliaryShortcutTarget(shown, 1))
        assertNull(state.auxiliaryShortcutTarget(shown.copy(candidates = emptyList()), 0))
        val next = candidate.copy(target = target.copy(revision = 43))
        state.inputPanelCached = panel.copy(auxiliary = shown.copy(candidates = listOf(next)))
        assertNull(state.auxiliaryShortcutTarget(shown, 0))
        state.inputPanelCached = panel.copy(stroke = StrokeFilterState(sequence = "h"))
        assertNull(state.auxiliaryShortcutTarget(shown, 0))
        state.inputPanelCached = panel.copy(auxiliary = null)
        assertNull(state.auxiliaryShortcutTarget(shown, 0))
        state.inputPanelCached = panel
        state.acceptsInput = false
        assertNull(state.auxiliaryShortcutTarget(shown, 0))
        state.acceptsInput = true
        state.inputSession++
        assertNull(state.auxiliaryShortcutTarget(shown, 0))
    }
}
