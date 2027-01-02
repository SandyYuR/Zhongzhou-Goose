/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input.candidates

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.prefs.ManagedPreferenceEnum
import org.fcitx.fcitx5.android.data.theme.Theme

enum class CandidateAccent(override val stringRes: Int, private val color: Int?) : ManagedPreferenceEnum {
    ThemeColor(R.string.accent_from_theme, null),
    Jade(R.string.accent_jade, 0xff13796b.toInt()),
    Ocean(R.string.accent_ocean, 0xff2563b7.toInt()),
    Iris(R.string.accent_iris, 0xff7352ad.toInt()),
    Rose(R.string.accent_rose, 0xffad4267.toInt()),
    Amber(R.string.accent_amber, 0xff9c580e.toInt()),
    Slate(R.string.accent_slate, 0xff485969.toInt());

    companion object {
        fun current() = AppPrefs.getInstance().keyboard.candidateAccent.getValue()
    }

    fun background(theme: Theme) = color ?: theme.genericActiveBackgroundColor
    fun foreground(theme: Theme, highlightImage: Boolean = false) =
        if (color == null || highlightImage) theme.genericActiveForegroundColor else Color.WHITE

    // The capsule fades into the actual bar. Resolve its palette when the surface changes.
    internal fun capsule(theme: Theme, surface: Int, overrides: Set<String> = emptySet()): CapsuleColors {
        val base = ColorUtils.setAlphaComponent(surface, 255)
        val source = background(theme).takeUnless { Color.alpha(it) == 0 } ?: theme.accentKeyBackgroundColor
        val accent = ColorUtils.setAlphaComponent(source, 255)
        val fallback = if (ColorUtils.calculateLuminance(base) > 0.179) Color.BLACK else Color.WHITE
        fun ratio(ink: Int, bg: Int) = ColorUtils.calculateContrast(ink, bg)
        val ink = AuxiliaryColor.Ink.read(overrides)?.takeIf { ratio(it, base) >= 4.5 }
            ?: theme.candidateTextColor.takeIf { ratio(it, base) >= 4.5 } ?: fallback
        val customStart = AuxiliaryColor.Start.read(overrides)
        var start = customStart ?: ColorUtils.setAlphaComponent(accent, 78)
        var range = GradientRange(start, base)
        if (!range.readable(ink, 4.5)) {
            // The covered range only widens as opacity increases. Bound the search to eight
            // probes and preserve the original six-level alpha steps for automatic colors.
            var safe = 0
            var unsafe = Color.alpha(start)
            while (unsafe - safe > 1) {
                val alpha = (safe + unsafe) / 2
                val trial = GradientRange(ColorUtils.setAlphaComponent(start, alpha), base)
                if (trial.readable(ink, 4.5)) safe = alpha else unsafe = alpha
            }
            start = ColorUtils.setAlphaComponent(start, if (customStart == null) safe - safe % 6 else safe)
            range = GradientRange(start, base)
        }
        fun visibleArrow(color: Int) = range.readable(color, 3.0)
        val arrow = AuxiliaryColor.Arrow.read(overrides)?.takeIf(::visibleArrow)
            ?: accent.takeIf(::visibleArrow) ?: ink
        val errorRed = if (fallback == Color.BLACK) 0xff911211.toInt() else 0xffffb4ab.toInt()
        val error = errorRed.takeIf { range.readable(it, 4.5) } ?: ink
        return CapsuleColors(start, ink, arrow, error)
    }
}

/** Even if both ends contrast with gray text, a black-to-white gradient passes through gray.
 * Bound every interpolated RGB channel, including the composited ink when it is translucent. */
private class GradientRange(start: Int, base: Int) {
    private val first = ColorUtils.compositeColors(start, base)
    private val darkest = Color.rgb(minOf(Color.red(first), Color.red(base)),
        minOf(Color.green(first), Color.green(base)), minOf(Color.blue(first), Color.blue(base)))
    private val lightest = Color.rgb(maxOf(Color.red(first), Color.red(base)),
        maxOf(Color.green(first), Color.green(base)), maxOf(Color.blue(first), Color.blue(base)))

    fun readable(ink: Int, minimum: Double): Boolean {
        fun luminance(color: Int) = ColorUtils.calculateLuminance(color) + 0.05
        return luminance(darkest) >= minimum * luminance(ColorUtils.compositeColors(ink, lightest)) ||
            luminance(ColorUtils.compositeColors(ink, darkest)) >= minimum * luminance(lightest)
    }
}

internal data class CapsuleColors(val start: Int, val ink: Int, val arrow: Int, val error: Int)

internal enum class AuxiliaryColor(val title: Int) {
    Start(R.string.auxiliary_color_start),
    Ink(R.string.auxiliary_color_ink),
    Arrow(R.string.auxiliary_color_arrow);

    fun read(values: Set<String>): Int? = values.firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')?.toIntOrNull()

    fun update(values: Set<String>, color: Int?) = values.filterNot { it.startsWith("$name=") }
        .toMutableSet().apply { if (color != null) add("$name=$color") }
}
