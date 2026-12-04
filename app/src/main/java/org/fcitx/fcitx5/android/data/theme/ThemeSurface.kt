/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.theme

import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable

enum class ThemeSurface {
    KEY, KEY_PRESSED,
    LETTER, LETTER_PRESSED,
    FUNCTION, FUNCTION_PRESSED,
    ACTION, ACTION_PRESSED,
    CANDIDATE, CANDIDATE_PRESSED, CANDIDATE_HIGHLIGHT,
    PREEDIT, TOOL, TOOL_PRESSED, SYMBOL, SYMBOL_HIGHLIGHT
}

internal fun Theme.surfaceDrawable(surface: ThemeSurface, useNinePatch: Boolean = true): Drawable? =
    (this as? Theme.Custom)?.surfaceImages?.get(surface)?.let { ThemeSurfaceImage.drawable(it, useNinePatch) }

internal fun pressedSurface(pressed: Drawable, normal: Drawable? = null): Drawable =
    StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        if (normal != null) addState(intArrayOf(), normal)
    }
