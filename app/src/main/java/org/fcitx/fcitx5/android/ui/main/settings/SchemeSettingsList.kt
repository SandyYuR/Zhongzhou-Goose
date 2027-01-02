/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.allViews
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations.RuntimeSetting
import org.fcitx.fcitx5.android.input.config.SchemaKeyboardBindings
import org.fcitx.fcitx5.android.input.config.UserConfigFiles
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorUi
import org.fcitx.fcitx5.android.utils.settingsColor
import org.fcitx.fcitx5.android.utils.toast
import splitties.dimensions.dp

internal data class MultiItem(
    val selected: Boolean,
    val id: String,
    val label: String,
    val current: Boolean = false,
    val failed: Boolean = false,
)

/** Preserve the order of unknown groups and the values supplied by the engine. */
internal fun List<RuntimeSetting>.inSchemeDisplayOrder() = sortedBy {
    when (it.id) {
        "input_types" -> 0
        "page_size" -> 1
        "aux_input" -> 2
        "aux_types" -> 3
        "direct_aux_mode" -> 4
        "enable_aux_yield" -> 5
        "fuzzy_types" -> 6
        else -> 7
    }
}

/** Each list belongs to one deployment. Only expansion and scroll survive a new list. */
internal class SchemeSettingsList(
    private val context: Context,
    private val items: List<MultiItem>,
    private val minimum: Int,
    restored: State,
    private val onSelectionChanged: (List<MultiItem>) -> Unit,
    private val onLoad: (String) -> Unit,
    private val onChange: (String, RuntimeSetting, List<String>, Boolean) -> Unit,
    private val onChooseKeyboard: (String) -> Unit,
) {
    data class State(
        val schemas: Set<String> = emptySet(),
        val scroll: Int = 0,
    )

    private val expanded = restored.schemas.intersect(items.filter { it.selected && !it.failed }.map { it.id }).toMutableSet()
    private val secondary = context.settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
    private val primary = context.settingsColor(androidx.appcompat.R.attr.colorPrimary)
    private val stacked = context.resources.configuration.let { it.screenWidthDp < 360 || it.fontScale > 1.2f }
    private var dialog: AlertDialog? = null
    private var deploying = false
    private val pending = mutableSetOf<Pair<String, String>>()
    private var closed = false
    private val content = column().apply { setPaddingRelative(context.dp(16), context.dp(8), context.dp(16), context.dp(16)) }
    val root = NestedScrollView(context).apply {
        isFillViewport = true
        clipToPadding = false
        addView(content, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            setPadding(0, 0, 0, insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom)
            insets
        }
    }
    private val cards = items.associate { it.id to SchemeCard(it) }
    private var restoreScroll: Int? = restored.scroll.takeIf { it > 0 }

    fun state() = State(expanded.toSet(), restoreScroll ?: root.scrollY)

    fun loadExpanded() {
        expanded.forEach(onLoad)
        restorePosition()
    }

    private fun restorePosition() {
        val scroll = restoreScroll ?: return
        if (expanded.any { cards[it]?.loaded == false }) return
        root.doOnLayout {
            root.scrollTo(0, scroll)
            restoreScroll = null
        }
    }

    fun showOptions(id: String, groups: List<RuntimeSetting>?, legacy: Boolean = false) {
        if (closed || deploying) return
        cards.getValue(id).showOptions(groups, legacy)
        restorePosition()
    }

    private fun keyboardName(profile: String?): String = when (profile) {
        null -> context.getString(R.string.rime_keyboard_follow_global)
        UserConfigFiles.DEFAULT_TEXT_KEYBOARD_LAYOUT_PROFILE -> context.getString(R.string.default_)
        else -> profile
    }

    fun showKeyboardChoices(schema: String, profiles: List<String>) {
        if (closed || deploying || dialog != null || schema !in expanded) return
        val selected = SchemaKeyboardBindings.profile(schema)
        val options = listOf(null) + profiles
        val labels = options.map(::keyboardName).toTypedArray()
        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.rime_schema_keyboard)
            .setSingleChoiceItems(labels, options.indexOf(selected)) { choice, index ->
                choice.dismiss()
                if (!closed && !deploying) {
                    SchemaKeyboardBindings.bind(schema, options[index])
                    cards.getValue(schema).refreshKeyboard()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setOnDismissListener { dialog = null }
            .show()
    }

    fun finishSaving(schema: String, group: String) {
        pending.remove(schema to group)
        cards.getValue(schema).showSaving(group, false)
        if (pending.isEmpty()) cards.values.forEach { it.refreshSelection() }
    }

    fun close() {
        closed = true
        dialog?.dismiss()
    }

    private fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, size: Float, tint: Int = context.settingsColor(com.google.android.material.R.attr.colorOnSurface)) =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(tint)
        }
    private fun arrow() = ImageView(context).apply {
        setImageResource(R.drawable.ic_baseline_expand_more_24)
        imageTintList = ColorStateList.valueOf(secondary)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        layoutParams = LayoutParams(context.dp(24), context.dp(24))
    }
    private fun View.clickSurface(action: () -> Unit) {
        val ripple = android.util.TypedValue()
        if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            setBackgroundResource(ripple.resourceId)
        }
        minimumHeight = context.dp(52)
        isFocusable = true
        setOnClickListener { if (isEnabled && !deploying && !closed) action() }
    }
    private fun View.showExpansion(icon: ImageView, open: Boolean) {
        icon.rotation = if (open) 180f else 0f
        ViewCompat.setStateDescription(this, context.getString(
            if (open) R.string.rime_scheme_expanded else R.string.rime_scheme_collapsed
        ))
    }

    private class SettingRow(
        var setting: RuntimeSetting,
        val summary: TextView,
        var showSaving: ((Boolean) -> Unit)? = null,
    )

    private inner class SchemeCard(private val item: MultiItem) {
        private val expandable = item.selected && !item.failed
        private val rows = linkedMapOf<String, SettingRow>()
        private var legacyOptions = false
        private val collapsedSummary = label("", 13f, secondary)
        private var keyboardSummary: TextView? = null
        private val check = MaterialCheckBox(context).apply {
            isChecked = item.selected
            contentDescription = item.label
            setOnClickListener { select(isChecked) }
        }
        private val icon = arrow().apply { isVisible = expandable }
        private val body = column().apply { setPaddingRelative(context.dp(if (stacked) 8 else 48), 0, context.dp(4), context.dp(4)) }
        var loaded = false
            private set
        private val title = line().apply {
            addView(column().apply {
                addView(label(item.label, 16f).apply { setTypeface(typeface, Typeface.BOLD) })
                addView(collapsedSummary)
                if (item.current) addView(label(context.getString(R.string.rime_schema_current), 13f, primary))
                if (item.failed) addView(label(context.getString(R.string.rime_scheme_deploy_failed), 13f,
                    context.settingsColor(androidx.appcompat.R.attr.colorError)))
            }, LayoutParams(0, WRAP_CONTENT, 1f))
            addView(icon)
            if (expandable) clickSurface {
                if (!expanded.remove(item.id)) {
                    expanded.add(item.id)
                    if (!loaded && body.childCount == 0) onLoad(item.id)
                }
                refresh()
            }
        }

        init {
            val layout = column().apply {
                setPaddingRelative(context.dp(4), 0, context.dp(8), 0)
                addView(line().apply {
                    minimumHeight = context.dp(56)
                    addView(check, LayoutParams(context.dp(48), context.dp(48)))
                    addView(title, LayoutParams(0, WRAP_CONTENT, 1f))
                })
                addView(body)
            }
            val card = EditorUi.card(context, layout)
            if (item.current) card.setCardBackgroundColor(context.settingsColor(com.google.android.material.R.attr.colorSurfaceContainerHigh))
            content.addView(card, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = context.dp(8) })
            refresh()
        }

        private fun select(enabled: Boolean) {
            check.isChecked = item.selected
            if (deploying || pending.isNotEmpty() || closed || enabled == item.selected || (enabled && item.failed)) return
            if (!enabled && !item.failed && items.count { it.selected && !it.failed } <= minimum) {
                context.toast(context.getString(R.string.generic_multiselect_min, minimum))
                return
            }
            if (enabled) expanded.add(item.id) else expanded.remove(item.id)
            check.isChecked = enabled
            deploying = true
            cards.values.forEach { it.refresh() }
            onSelectionChanged(items.map { if (it.id == item.id) it.copy(selected = enabled) else it })
        }

        fun refreshSelection() {
            // A deployment replaces the workspace that all outstanding writes target.
            check.isEnabled = !deploying && !closed && pending.isEmpty() && (item.selected || !item.failed)
        }

        fun refresh() {
            val open = item.id in expanded
            refreshSelection()
            title.isEnabled = !deploying && !closed && expandable
            if (deploying) body.allViews.filter { it.isClickable }.forEach { it.isEnabled = false }
            if (expandable) title.showExpansion(icon, open)
            body.isVisible = open
            refreshKeyboard()
            if (open && !loaded && body.childCount == 0) {
                body.addView(ProgressBar(context, null, android.R.attr.progressBarStyleSmall).apply {
                    contentDescription = context.getString(R.string.rime_scheme_list_loading)
                }, LayoutParams(context.dp(24), context.dp(24)))
            }
        }

        fun showOptions(groups: List<RuntimeSetting>?, legacy: Boolean) {
            val ordered = groups?.inSchemeDisplayOrder()
            // A value change can affect other groups. Keep the live headers and pending indicators
            // when the same groups remain visible in the same order.
            if (ordered != null && keyboardSummary != null && legacy == legacyOptions &&
                ordered.size == rows.size && rows.values.withIndex().all { (index, row) ->
                    val old = row.setting
                    val next = ordered[index]
                    old.id == next.id && old.label == next.label && old.fixed == next.fixed && old.multiple == next.multiple
                }
            ) {
                for (next in ordered) {
                    val row = rows.getValue(next.id)
                    if (row.setting == next) continue
                    row.setting = next
                    row.summary.text = settingSummary(next)
                }
                refreshKeyboard()
                return
            }
            legacyOptions = legacy
            rows.clear()
            body.removeAllViews()
            loaded = true
            keyboardSummary = null
            if (ordered == null) {
                body.addView(label(context.getString(R.string.rime_runtime_settings_retry), 14f, primary).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    clickSurface {
                        if (parent !== body || item.id !in expanded) return@clickSurface
                        body.removeAllViews()
                        loaded = false
                        refresh()
                        onLoad(item.id)
                    }
                })
            } else {
                val inputType = ordered.firstOrNull { it.id == "input_types" }
                if (inputType != null) addSetting(inputType, legacy)
                val (row, summary) = settingHeader(context.getString(R.string.rime_schema_keyboard), "")
                keyboardSummary = summary
                row.addView(arrow())
                row.clickSurface { onChooseKeyboard(item.id) }
                ordered.filterNot { it === inputType }.forEach { addSetting(it, legacy) }
                if (ordered.isEmpty()) {
                    body.addView(label(context.getString(R.string.rime_scheme_settings_empty), 14f, secondary))
                }
            }
            refresh()
        }

        fun refreshKeyboard() {
            val profile = SchemaKeyboardBindings.profile(item.id)
            val name = keyboardName(profile)
            if (keyboardSummary?.text != name) keyboardSummary?.text = name
            // Only report a confirmed input type. Collapsing a card never starts a native read.
            val summary = if (item.id in expanded || item.failed) "" else buildList {
                val types = rows["input_types"]?.setting?.values.orEmpty().filter { it.selected }
                if (types.isNotEmpty()) add(types.first().label + if (types.size > 1) " +${types.size - 1}" else "")
                if (profile != null) add(context.getString(R.string.rime_schema_keyboard_summary, name))
            }.joinToString(" · ")
            collapsedSummary.isVisible = summary.isNotEmpty()
            if (collapsedSummary.text != summary) collapsedSummary.text = summary
        }

        private fun settingHeader(name: String, summary: String): Pair<LinearLayout, TextView> {
            val header = line()
            val labels = if (stacked) column() else line()
            fun weight() = if (stacked) LayoutParams(MATCH_PARENT, WRAP_CONTENT) else LayoutParams(0, WRAP_CONTENT, 1f)
            labels.addView(label(name, 15f), weight().apply { if (!stacked) marginEnd = context.dp(8) })
            val value = label(summary, 14f, secondary).apply { gravity = if (stacked) Gravity.START else Gravity.END }
            labels.addView(value, weight())
            header.addView(labels, LayoutParams(0, WRAP_CONTENT, 1f))
            header.minimumHeight = context.dp(52)
            body.addView(header)
            return header to value
        }

        private fun settingSummary(setting: RuntimeSetting): String {
            val selected = setting.values.filter { it.selected }
            val value = when {
                selected.isEmpty() -> context.getString(R.string.none)
                setting.multiple && selected.size > 3 -> context.getString(R.string.rime_settings_selected_count, selected.size)
                else -> selected.joinToString("、") { it.label }
            }
            return if (setting.fixed) context.getString(R.string.rime_setting_fixed_value, value) else value
        }

        private fun addSetting(initial: RuntimeSetting, legacy: Boolean) {
            val (header, summary) = settingHeader(initial.label, settingSummary(initial))
            val row = SettingRow(initial, summary)
            rows[initial.id] = row
            if (initial.fixed) {
                if (legacy) body.addView(label(context.getString(R.string.rime_input_types_evo_only), 14f, secondary))
                return
            }
            val indicator = arrow()
            header.addView(indicator)
            header.clickSurface {
                if (dialog != null || header.parent !== body || item.id !in expanded) return@clickSurface
                val setting = row.setting
                val selected = setting.values.filter { it.selected }
                val labels = setting.values.map { it.label }.toTypedArray()
                val builder = MaterialAlertDialogBuilder(context)
                    .setTitle(setting.label)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setOnDismissListener { dialog = null }
                if (setting.multiple) {
                    val draft = BooleanArray(labels.size) { setting.values[it].selected }
                    builder.setMultiChoiceItems(labels, draft) { _, index, checked -> draft[index] = checked }
                    builder.setPositiveButton(android.R.string.ok) { _, _ ->
                        val values = setting.values.filterIndexed { index, _ -> draft[index] }
                        if (values != selected) submit(row, setting, values.map { it.id }, legacy)
                    }
                    dialog = builder.show()
                } else {
                    val current = setting.values.indexOfFirst { it.selected }
                    builder.setSingleChoiceItems(labels, current) { choice, index ->
                        choice.dismiss()
                        if (current != index) submit(row, setting, listOf(setting.values[index].id), legacy)
                    }
                    dialog = builder.show().also { if (current >= 0) it.listView.setSelection(current) }
                }
            }
            val progress = ProgressBar(context, null, android.R.attr.progressBarStyleSmall).apply {
                contentDescription = context.getString(R.string.rime_scheme_settings_applying)
                isVisible = false
            }
            header.addView(progress, LayoutParams(context.dp(24), context.dp(24)))
            row.showSaving = { busy ->
                progress.isVisible = busy
                indicator.isVisible = !busy
                header.isEnabled = !busy
            }
            if (item.id to initial.id in pending) showSaving(initial.id, true)
        }

        fun showSaving(group: String, busy: Boolean) {
            rows[group]?.showSaving?.invoke(busy)
        }

        private fun submit(row: SettingRow, setting: RuntimeSetting, values: List<String>, legacy: Boolean) {
            // Another group's readback can rebuild this card while a draft is open.
            if (rows[setting.id] !== row || row.setting !== setting) {
                if (!closed) context.toast(context.getString(R.string.rime_scheme_settings_changed))
                return
            }
            if (deploying || closed || !pending.add(item.id to setting.id)) return
            showSaving(setting.id, true)
            if (pending.size == 1) cards.values.forEach { it.refreshSelection() }
            onChange(item.id, setting, values, legacy)
        }
    }
}
