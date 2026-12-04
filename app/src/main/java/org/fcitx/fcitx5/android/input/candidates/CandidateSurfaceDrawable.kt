/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input.candidates

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.data.theme.ThemeSurface
import org.fcitx.fcitx5.android.data.theme.surfaceDrawable

internal class CandidateSurfaceDrawable : StateListDrawable()

internal fun Theme.candidateSurface(radius: Float, useNinePatch: Boolean): Drawable? {
    val normal = surfaceDrawable(ThemeSurface.CANDIDATE, useNinePatch)
    val active = surfaceDrawable(ThemeSurface.CANDIDATE_HIGHLIGHT, useNinePatch)
    val pressed = surfaceDrawable(ThemeSurface.CANDIDATE_PRESSED, useNinePatch)
    if (normal == null && active == null && pressed == null) return null
    fun selected() = surfaceDrawable(ThemeSurface.CANDIDATE_HIGHLIGHT, useNinePatch) ?: GradientDrawable().apply {
        setColor(genericActiveBackgroundColor)
        cornerRadius = radius
    }
    fun overlay(base: Drawable) = LayerDrawable(arrayOf(base, ColorDrawable(keyPressHighlightColor)))
    return CandidateSurfaceDrawable().apply {
        if (pressed != null) {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
        } else {
            addState(intArrayOf(android.R.attr.state_pressed, android.R.attr.state_selected), overlay(selected()))
            val pressBase = surfaceDrawable(ThemeSurface.CANDIDATE, useNinePatch) ?: ColorDrawable(Color.TRANSPARENT)
            addState(intArrayOf(android.R.attr.state_pressed), overlay(pressBase))
        }
        addState(intArrayOf(android.R.attr.state_selected), active ?: selected())
        addState(intArrayOf(), normal ?: ColorDrawable(Color.TRANSPARENT))
    }
}
