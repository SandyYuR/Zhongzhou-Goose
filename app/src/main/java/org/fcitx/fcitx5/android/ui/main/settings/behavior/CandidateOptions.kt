/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior

import android.widget.ScrollView
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.input.candidates.AuxiliaryColor
import org.fcitx.fcitx5.android.input.candidates.CandidateAccent
import org.fcitx.fcitx5.android.ui.main.settings.theme.EffectColorPickerView
import java.util.Locale

internal fun KeyboardGroupFragment.bindCandidateOptions(screen: PreferenceScreen) {
    val prefs = AppPrefs.getInstance().keyboard
    val ids = listOf("schema", "ascii_mode", "ascii_punct", "full_shape", "other")
    val labels = resources.getStringArray(R.array.rime_hint_labels)
    val hints = requireNotNull(screen.findPreference<Preference>(prefs.statusHints.key))
    fun showSelection() {
        val enabled = prefs.statusHints.getValue()
        hints.summary = ids.indices.filter { ids[it] in enabled }.joinToString("、") { labels[it] }
            .ifEmpty { getString(R.string.none) }
    }
    showSelection()
    hints.setOnPreferenceClickListener {
        val selected = prefs.statusHints.getValue()
        val draft = BooleanArray(ids.size) { ids[it] in selected }
        MaterialAlertDialogBuilder(hints.context)
            .setTitle(hints.title)
            .setMultiChoiceItems(labels, draft) { _, index, checked -> draft[index] = checked }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                prefs.statusHints.setValue(ids.filterIndexed { i, _ -> draft[i] }.toSet())
                showSelection()
            }.show()
        true
    }

    val colors = requireNotNull(screen.findPreference<Preference>(prefs.auxiliaryColors.key))
    colors.setOnPreferenceClickListener {
        val values = prefs.auxiliaryColors.getValue()
        val entries = AuxiliaryColor.entries.map { part ->
            val value = part.read(values)?.let { color -> String.format(Locale.ROOT, "#%08X", color) }
                ?: getString(R.string.auxiliary_color_auto)
            getString(part.title) + " · " + value
        }
        MaterialAlertDialogBuilder(colors.context)
            .setTitle(colors.title)
            .setItems(entries.toTypedArray()) { _, index -> editAuxiliaryColor(AuxiliaryColor.entries[index]) }
            .setNegativeButton(android.R.string.cancel, null).show()
        true
    }
}

private fun KeyboardGroupFragment.editAuxiliaryColor(part: AuxiliaryColor) {
    val preference = AppPrefs.getInstance().keyboard.auxiliaryColors
    val theme = ThemeManager.activeTheme
    val palette = CandidateAccent.current().capsule(theme, theme.backgroundColor, preference.getValue())
    val initial = part.read(preference.getValue()) ?: when (part) {
        AuxiliaryColor.Start -> palette.start
        AuxiliaryColor.Ink -> palette.ink
        AuxiliaryColor.Arrow -> palette.arrow
    }
    val builder = MaterialAlertDialogBuilder(requireContext())
    val picker = EffectColorPickerView(builder.context, initial)
    fun save(value: Int?) = preference.setValue(part.update(preference.getValue(), value))
    builder.setTitle(part.title)
        .setView(ScrollView(builder.context).apply { addView(picker) })
        .setNeutralButton(R.string.auxiliary_color_auto) { _, _ -> save(null) }
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.save) { _, _ -> save(picker.color) }.show()
}
