/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input

import android.view.InputDevice
import android.view.KeyEvent
import org.fcitx.fcitx5.android.core.AuxiliaryPanel
import org.fcitx.fcitx5.android.core.AuxiliaryTarget
import org.fcitx.fcitx5.android.core.FcitxImmediateState

/** Alt itself always goes through the normal key path. Only accepted digits belong to us. */
internal class AuxiliaryAltShortcuts(private val select: (position: Int) -> Boolean) {
    private data class Press(val device: Int, val code: Int)
    private val held = mutableSetOf<Press>()

    // A chord's downTime and modifiers can change before the digit is released. Keep only
    // the key identity across editor changes, never a target from the previous editor.
    fun consumeContinuation(event: KeyEvent): Boolean {
        if (held.isEmpty() || event.keyCode !in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9) return false
        val key = Press(event.deviceId, event.keyCode)
        if (event.action == KeyEvent.ACTION_UP) return held.remove(key)
        if (event.repeatCount > 0) return key in held
        held.remove(key) // A new press supersedes a lost UP, even if the setting is now off.
        return false
    }

    fun onKeyDown(event: KeyEvent): Boolean {
        if (event.keyCode !in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 || event.repeatCount != 0 ||
            event.action != KeyEvent.ACTION_DOWN || event.isCanceled ||
            !event.hasModifiers(KeyEvent.META_ALT_LEFT_ON)) return false
        val synthetic = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_VIRTUAL_HARD_KEY or KeyEvent.FLAG_FALLBACK
        if (event.flags and synthetic != 0 || event.deviceId <= 0 ||
            !event.isFromSource(InputDevice.SOURCE_KEYBOARD)) return false
        val device = event.device ?: return false
        if (device.isVirtual || !device.supportsSource(InputDevice.SOURCE_KEYBOARD)) return false
        if (!select(event.keyCode - KeyEvent.KEYCODE_1)) return false
        held.add(Press(event.deviceId, event.keyCode))
        return true
    }
}

/** Use the displayed order. The engine may have skipped empty slots or supplied read-only tips. */
internal fun FcitxImmediateState.auxiliaryShortcutTarget(shown: AuxiliaryPanel, position: Int): AuxiliaryTarget? {
    val target = shown.candidates.getOrNull(position)?.target ?: return null
    if (!isReady || !acceptsInput || target.inputSession == 0L || target.inputSession != inputSession ||
        target.revision == 0L) return null
    val current = inputPanelCached
    if (current.stroke.sequence.isNotEmpty()) return null
    return target.takeIf { current.auxiliary?.candidates?.getOrNull(position)?.target == it }
}
