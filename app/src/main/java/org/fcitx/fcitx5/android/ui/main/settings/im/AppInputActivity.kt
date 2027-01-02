/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.im

import android.app.Dialog
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppInputPreferences
import org.fcitx.fcitx5.android.data.prefs.AppInputRule
import org.fcitx.fcitx5.android.databinding.ActivityAppInputBinding
import org.fcitx.fcitx5.android.databinding.DialogAppInputBinding
import org.fcitx.fcitx5.android.ui.common.MaterialSpinner
import org.fcitx.fcitx5.android.ui.common.SettingsUiActivity
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorUi
import org.fcitx.fcitx5.android.utils.settingsColor
import org.fcitx.fcitx5.android.utils.toast
import splitties.dimensions.dp

private data class SwitchField(val name: String, val id: Int, val title: Int, val labels: Int)

private val commonFields = listOf(
    SwitchField("ascii_mode", R.id.app_input_language_value, R.string.app_input_language, R.array.app_input_languages),
    SwitchField("ascii_punct", R.id.app_input_punct_value, R.string.app_input_punct, R.array.app_input_punctuations),
    SwitchField("full_shape", R.id.app_input_width_value, R.string.app_input_width, R.array.app_input_widths),
)

private fun Boolean?.position() = when (this) {
    null -> 0
    false -> 1
    true -> 2
}

class AppInputActivity : SettingsUiActivity() {
    private lateinit var binding: ActivityAppInputBinding
    private val preferences by lazy { AppInputPreferences(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppInputBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.packageInput.doAfterTextChanged { binding.packageField.error = null }
        binding.packageInput.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            binding.editRule.performClick()
        }
        binding.editRule.setOnClickListener {
            val name = binding.packageInput.text.toString().trim()
            if (AppInputPreferences.validPackage(name)) edit(name)
            else binding.packageField.error = getString(R.string.app_input_invalid_package)
        }
        binding.remember.isChecked = preferences.rememberRecent
        binding.historyActions.isVisible = preferences.rememberRecent
        binding.remember.setOnCheckedChangeListener { _, enabled ->
            preferences.rememberRecent = enabled
            binding.historyActions.isVisible = enabled
        }
        binding.recent.setOnClickListener {
            val names = preferences.recentPackages().toTypedArray()
            if (names.isEmpty()) {
                toast(getString(R.string.app_input_no_recent))
            } else {
                MaterialAlertDialogBuilder(this).setTitle(R.string.app_input_recent)
                    .setItems(names) { _, index -> edit(names[index]) }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }
        binding.clearRecent.setOnClickListener {
            preferences.clearRecent()
            binding.clearRecent.isEnabled = false
        }
        supportFragmentManager.setFragmentResultListener(RESULT, this) { _, _ ->
            binding.packageInput.text?.clear()
            showRules()
        }
        showRules()
    }

    override fun onResume() {
        super.onResume()
        binding.clearRecent.isEnabled = preferences.recentPackages().isNotEmpty()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    private fun edit(name: String) {
        RuleDialog().apply { arguments = bundleOf("package" to name) }.show(supportFragmentManager, RESULT)
    }

    private fun showRules() {
        val saved = preferences.rules()
        binding.rulesTitle.isVisible = saved.isNotEmpty()
        binding.rules.removeAllViews()
        for ((name, rule) in saved) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                addView(TextView(context).apply {
                    text = name
                    textSize = 16f
                    setTextColor(context.settingsColor(com.google.android.material.R.attr.colorOnSurface))
                })
                addView(TextView(context).apply {
                    text = summary(rule)
                    setTextColor(context.settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
                })
            }
            binding.rules.addView(EditorUi.card(this, card).apply {
                setOnClickListener { edit(name) }
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        }
    }

    private fun summary(rule: AppInputRule) = buildList {
        for (field in commonFields) {
            val value = rule.options[field.name] ?: continue
            add(resources.getStringArray(field.labels)[value.position()])
        }
        rule.preedit?.let {
            val label = resources.getStringArray(R.array.direct_rime_preedit_labels)[AppInputRule.PREEDIT_MODES.indexOf(it)]
            add(getString(R.string.app_input_option_summary, getString(R.string.direct_rime_preedit_mode), label))
        }
        val extras = rule.options.keys.count { it !in AppInputRule.COMMON_OPTIONS }
        if (extras > 0) add(getString(R.string.app_input_extra_count, extras))
        if (rule.editorContext) add(getString(R.string.app_input_context))
    }.joinToString("、")

    class RuleDialog : DialogFragment() {
        override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
            val name = requireNotNull(requireArguments().getString("package"))
            val prefs = AppInputPreferences(requireContext())
            val rule = prefs.rule(name) ?: AppInputRule()
            val builder = MaterialAlertDialogBuilder(requireContext())
            val ui = DialogAppInputBinding.inflate(layoutInflater)
            ui.editorContext.isChecked = rule.editorContext
            fun choice(fieldId: Int, title: Int, labels: List<String>, selected: Int): MaterialSpinner {
                ui.options.addView(TextView(requireContext()).apply {
                    setText(title)
                    labelFor = fieldId
                    setPadding(0, context.dp(12), 0, context.dp(4))
                })
                val spinner = MaterialSpinner(requireContext())
                spinner.id = fieldId
                spinner.contentDescription = getString(title)
                spinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels)
                spinner.setSelection(selected)
                ui.options.addView(spinner, MATCH_PARENT, WRAP_CONTENT)
                return spinner
            }
            val switches = commonFields.associate { field ->
                field.name to choice(field.id, field.title, resources.getStringArray(field.labels).toList(),
                    rule.options[field.name].position())
            }
            val preedit = choice(R.id.app_input_preedit_value, R.string.direct_rime_preedit_mode,
                listOf(getString(R.string.rime_keyboard_follow_global)) + resources.getStringArray(R.array.direct_rime_preedit_labels),
                AppInputRule.PREEDIT_MODES.indexOf(rule.preedit) + 1)
            ui.appInputExtraValue.setText(rule.options.filterKeys { it !in AppInputRule.COMMON_OPTIONS }
                .entries.joinToString("\n") { (key, value) -> "$key=" + if (value) "1" else "0" })
            fun save(next: AppInputRule) {
                prefs.save(name, next)
                parentFragmentManager.setFragmentResult(RESULT, Bundle.EMPTY)
            }
            if (!rule.empty) builder.setNeutralButton(R.string.delete) { _, _ -> save(AppInputRule()) }
            return builder.setTitle(name).setView(ui.root)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(android.R.string.cancel, null).create().apply {
                    setOnShowListener {
                        getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                            val extra = AppInputRule.parseExtraOptions(ui.appInputExtraValue.text.toString())
                            if (extra == null) {
                                ui.extraField.error = getString(R.string.app_input_extra_error)
                                ui.appInputExtraValue.requestFocus()
                                return@setOnClickListener
                            }
                            val options = extra.toMutableMap()
                            for ((key, spinner) in switches) {
                                when (spinner.selectedItemPosition) {
                                    1 -> options[key] = false
                                    2 -> options[key] = true
                                }
                            }
                            save(AppInputRule(AppInputRule.PREEDIT_MODES.getOrNull(preedit.selectedItemPosition - 1),
                                options, ui.editorContext.isChecked))
                            dismiss()
                        }
                    }
                }
        }
    }

    private companion object { const val RESULT = "app-input-rule" }
}
