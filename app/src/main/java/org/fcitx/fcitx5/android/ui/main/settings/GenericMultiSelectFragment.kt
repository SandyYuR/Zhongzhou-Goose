/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.DirectRimeInputTypeOperations
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.core.engine.RimeInputTypes
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.ui.common.BaseDynamicListUi
import org.fcitx.fcitx5.android.ui.common.OperationStatusView
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorUi
import org.fcitx.fcitx5.android.ui.common.withLoadingDialog
import org.fcitx.fcitx5.android.ui.main.MainViewModel
import org.fcitx.fcitx5.android.ui.main.withSettingsPage
import org.fcitx.fcitx5.android.utils.lazyRoute
import org.fcitx.fcitx5.android.utils.toast
import timber.log.Timber

class GenericMultiSelectFragment : Fragment() {
    private data class MultiItem(
        val selected: Boolean,
        val id: String,
        val label: String,
        val inputTypes: RimeInputTypes? = null,
        val inputTypesEditable: Boolean = false,
        val inputTypeTarget: RawConfig? = null,
        val runtimeSettings: List<DirectRimeInputTypeOperations.RuntimeSetting> = emptyList(),
        val runtimeTarget: RawConfig? = null,
        val current: Boolean = false,
        val optionsReadFailed: Boolean = false,
    )

    private val args by lazyRoute<SettingsRoute.MultiSelect>()
    private val viewModel: MainViewModel by activityViewModels()

    private var containerView: FrameLayout? = null
    private var ui: BaseDynamicListUi<MultiItem>? = null
    private var listJob: kotlinx.coroutines.Job? = null
    private var schemaListTarget: RawConfig? = null
    private var loadOptions: Job? = null
    private var dirty = false
    private var isLoading = true

    /** Guards the programmatic re-check that refuses a below-minimum selection. */
    private var revertingCheck = false

    private val isSchemaSelector: Boolean
        get() = args.addon == ADDON_RIME && args.path == PATH_SCHEMA_SELECTOR &&
                args.option == OPTION_SCHEMA_ITEMS

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = FrameLayout(requireContext())
        containerView = root
        return withSettingsPage(root)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadList()
        if (isSchemaSelector) viewLifecycleOwner.lifecycleScope.launch {
            viewModel.fcitx.runOnReady { schemeConfigurationRevision }?.collect { revision ->
                val shown = schemaListTarget?.findByName("ConfigurationRevision")?.value?.toLongOrNull()
                if (!dirty && shown != null && shown != revision) loadList()
            }
        }
    }

    private fun showListStatus(error: String? = null) {
        val root = containerView ?: return
        val ctx = root.context
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(OperationStatusView(ctx).apply {
                if (error == null) show(ctx.getString(R.string.rime_scheme_list_loading), state = OperationStatusView.State.WORKING)
                else show(error, state = OperationStatusView.State.ERROR)
            })
            if (error != null) addView(EditorUi.button(ctx, R.string.ui_retry) { loadList() })
        }
        root.removeAllViews()
        root.addView(panel)
    }

    private fun loadList() {
        listJob?.cancel()
        loadOptions?.cancel()
        if (isSchemaSelector) showListStatus()
        listJob = viewLifecycleOwner.lifecycleScope.launch {
            val (loaded, target) = try {
                viewModel.fcitx.runOnReady {
                    val raw = getAddonSubConfig(args.addon, args.path)
                    val cfg = raw.findByName("cfg") ?: raw
                    cfg.findByName("Error")?.value?.takeIf { it.isNotBlank() }?.let { error(it) }
                    val payload = cfg.findByName(args.option)?.value.orEmpty()
                    val current = cfg.findByName("Schema")?.value
                    Timber.i("GenericMultiSelect load addon=%s path=%s option=%s payloadLen=%d",
                        args.addon, args.path, args.option, payload.length)
                    val entries = parseItems(payload).map { it.copy(current = isSchemaSelector && it.id == current) }
                    entries to cfg.findByName("Target")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Failed to load scheme list")
                showListStatus(error.localizedMessage ?: getString(R.string.rime_engine_preparing_or_unavailable))
                return@launch
            }
            schemaListTarget = target
            dirty = false
            var uiRef: BaseDynamicListUi<MultiItem>? = null
            val listUi = object : BaseDynamicListUi<MultiItem>(
                requireContext(),
                Mode.Custom(),
                loaded,
                enableOrder = false,
                initCheckBox = { item ->
                    visibility = View.VISIBLE
                    // Do not set text, checkbox width is only dp(30), text will overflow
                    // nameText already displays the item label
                    contentDescription = item.label
                    setOnCheckedChangeListener(null)
                    isChecked = item.selected
                    setOnCheckedChangeListener { button, checked ->
                        if (isLoading || revertingCheck) return@setOnCheckedChangeListener
                        val idx = uiRef?.entries?.indexOfFirst { it.id == item.id } ?: -1
                        if (idx < 0) return@setOnCheckedChangeListener
                        // Refuse to drop below the required selection instead of accepting the
                        // edit and throwing it away silently when the page is left.
                        if (!checked && args.min > 0 &&
                            (uiRef?.entries?.count { it.selected } ?: 0) <= args.min
                        ) {
                            requireContext().toast(getString(R.string.generic_multiselect_min, args.min))
                            revertingCheck = true
                            button.isChecked = true
                            revertingCheck = false
                            return@setOnCheckedChangeListener
                        }
                        uiRef?.updateItem(idx, item.copy(selected = checked))
                        dirty = true
                    }
                },
                initActionButton = { item ->
                    if (isSchemaSelector) {
                        visibility = View.VISIBLE
                        isEnabled = true
                        text = if (item.optionsReadFailed) getString(R.string.rime_runtime_settings_retry)
                        else item.runtimeSettings.firstOrNull { it.id == "input_types" }?.values
                            ?.firstOrNull { it.selected }?.label ?: item.inputTypes?.summary() ?: getString(R.string.rime_runtime_settings)
                        contentDescription = "${item.label} · $text"
                        setOnClickListener { openSchemeOptions(item) }
                    } else visibility = View.GONE
                }
            ) {
                override fun showEntry(x: MultiItem): String = x.label

                override fun showSubEntry(x: MultiItem): CharSequence? =
                    if (x.current) getString(R.string.rime_schema_current) else null
            }
            uiRef = listUi
            ui = listUi
            viewModel.disableToolbarEditButton()
            withContext(Dispatchers.Main) {
                containerView?.removeAllViews()
                containerView?.addView(listUi.root)
            }
            isLoading = false
        }
    }

    private fun openSchemeOptions(item: MultiItem) {
        val target = schemaListTarget ?: return
        loadOptions?.cancel()
        loadOptions = viewLifecycleOwner.lifecycleScope.launch {
            val options = try {
                viewModel.fcitx.runOnReady {
                    val runtime = getAddonSubConfig(ADDON_RIME, "runtime-settings/${item.id}")
                    val groups = DirectRimeInputTypeOperations.decodeRuntimeSettings(runtime)
                    val legacy = if (groups.isEmpty()) getAddonSubConfig(ADDON_RIME, "input-types/${item.id}") else RawConfig()
                    val resultTarget = legacy.findByName("Target") ?: runtime.findByName("Target")
                    if (resultTarget != null && resultTarget != target) error(getString(R.string.rime_scheme_settings_changed))
                    item.copy(optionsReadFailed = false, runtimeSettings = groups, runtimeTarget = runtime.findByName("Target"),
                        inputTypes = DirectRimeInputTypeOperations.decode(legacy), inputTypeTarget = legacy.findByName("Target"),
                        inputTypesEditable = legacy.findByName("Editable")?.value == "True")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Failed to read options for scheme %s", item.id)
                ui?.let { list ->
                    val index = list.entries.indexOfFirst { it.id == item.id }
                    if (index >= 0) list.updateItemSilently(index, list.entries[index].copy(optionsReadFailed = true))
                }
                requireContext().toast(error.localizedMessage ?: getString(R.string.rime_scheme_settings_failed))
                return@launch
            }
            val list = ui ?: return@launch
            val index = list.entries.indexOfFirst { it.id == item.id }
            if (index < 0) return@launch
            list.updateItemSilently(index, options.copy(selected = list.entries[index].selected))
            when {
                options.runtimeSettings.isNotEmpty() -> showRuntimeSettings(options)
                options.inputTypesEditable -> showInputTypeDialog(options)
                options.inputTypes != null -> requireContext().toast(R.string.rime_input_types_evo_only)
                else -> requireContext().toast(R.string.rime_scheme_settings_empty)
            }
        }
    }

    private fun showRuntimeSettings(item: MultiItem) {
        val groups = item.runtimeSettings
        if (groups.size == 1 && !groups[0].fixed) {
            showRuntimeSetting(item, groups[0])
            return
        }
        val labels = groups.map { group ->
            val selected = group.values.filter { it.selected }.joinToString("、") { it.label }
            if (selected.isEmpty()) group.label else "${group.label}　$selected"
        }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.label)
            .setItems(labels) { _, which -> showRuntimeSetting(item, groups[which]) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showRuntimeSetting(item: MultiItem, group: DirectRimeInputTypeOperations.RuntimeSetting) {
        val labels = group.values.map { it.label }.toTypedArray()
        val checked = group.values.map { it.selected }.toBooleanArray()
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(group.label)
            .setNegativeButton(android.R.string.cancel, null)
        if (group.fixed) {
            dialog.setMessage(group.values.filter { it.selected }.joinToString("、") { it.label })
        } else if (group.multiple) {
            dialog.setMultiChoiceItems(labels, checked) { _, index, value -> checked[index] = value }
            dialog.setPositiveButton(android.R.string.ok) { _, _ ->
                saveRuntimeSetting(item, group.id, group.values.filterIndexed { index, _ -> checked[index] }.map { it.id })
            }
        } else {
            dialog.setSingleChoiceItems(labels, checked.indexOfFirst { it }) { current, index ->
                current.dismiss()
                if (!checked[index]) saveRuntimeSetting(item, group.id, listOf(group.values[index].id))
            }
        }
        dialog.show()
    }

    private fun saveRuntimeSetting(item: MultiItem, group: String, values: List<String>) {
        val ctx = requireContext()
        val target = item.runtimeTarget ?: return
        viewLifecycleOwner.lifecycleScope.withLoadingDialog(ctx, R.string.rime_scheme_settings_applying) {
            try {
                val raw = withContext(Dispatchers.IO) {
                    val name = "scheme-runtime-setting-${System.nanoTime()}"
                    try {
                        FcitxDaemon.connect(name).runOnReady {
                            setAddonSubConfig(ADDON_RIME, "runtime-setting", RawConfig(arrayOf(
                                RawConfig("Schema", item.id), RawConfig("Group", group), target,
                                RawConfig("Values", values.map { RawConfig(it, "") }.toTypedArray()),
                            )))
                            getAddonSubConfig(ADDON_RIME, "runtime-settings/" + item.id)
                        }
                    } finally {
                        FcitxDaemon.disconnect(name)
                    }
                }
                val index = ui?.entries?.indexOfFirst { it.id == item.id } ?: -1
                val current = ui?.entries?.getOrNull(index)
                if (current != null && raw.findByName("Target") == target && schemaListTarget == target) {
                    ui?.updateItemSilently(index, current.copy(
                        runtimeSettings = DirectRimeInputTypeOperations.decodeRuntimeSettings(raw),
                        runtimeTarget = raw.findByName("Target"),
                    ))
                    ctx.toast(R.string.rime_scheme_settings_applied)
                } else if (current != null) {
                    ctx.toast(R.string.rime_scheme_settings_changed)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Failed to update runtime setting %s", group)
                if (isAdded) ctx.toast(error.localizedMessage ?: ctx.getString(R.string.rime_scheme_settings_failed))
            }
        }
    }

    private fun showInputTypeDialog(item: MultiItem) {
        val types = item.inputTypes ?: return
        if (!item.inputTypesEditable) return
        val choices = types.selectableTypes
        if (choices.isEmpty()) return
        val labels = choices.map { it.label }.toTypedArray()
        val checked = choices.indexOfFirst { it.option == types.current?.option }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.rime_input_types_for_scheme, item.label))
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                dialog.dismiss()
                val option = choices[which].option
                if (option != types.current?.option) {
                    switchInputType(item, types, option)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Persist reset and activate an already deployed input type as one owner transaction. */
    private fun switchInputType(item: MultiItem, types: RimeInputTypes, option: String) {
        val ctx = requireContext()
        val target = item.inputTypeTarget ?: return
        viewLifecycleOwner.lifecycleScope.withLoadingDialog(ctx, R.string.rime_input_types_switching) {
            try {
                val raw = withContext(Dispatchers.IO) {
                    val name = "scheme-input-type-${System.nanoTime()}"
                    try {
                        FcitxDaemon.connect(name).runOnReady {
                            setAddonSubConfig(ADDON_RIME, "input-type", RawConfig(arrayOf(
                                RawConfig("Schema", types.schemaId), RawConfig("Option", option), target,
                            )))
                            getAddonSubConfig(ADDON_RIME, "input-types/" + types.schemaId)
                        }
                    } finally {
                        FcitxDaemon.disconnect(name)
                    }
                }
                val updated = DirectRimeInputTypeOperations.decode(raw)
                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        val index = ui?.entries?.indexOfFirst { it.id == item.id } ?: -1
                        if (updated != null && index >= 0 && raw.findByName("Target") == target && schemaListTarget == target) {
                            ctx.toast(R.string.rime_input_types_switched)
                            val currentItem = ui?.entries?.getOrNull(index) ?: item
                            ui?.updateItemSilently(index, currentItem.copy(
                                inputTypes = updated,
                                inputTypeTarget = raw.findByName("Target"),
                                inputTypesEditable = raw.findByName("Editable")?.value == "True",
                            ))
                        } else if (index >= 0) ctx.toast(R.string.rime_scheme_settings_changed)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Failed to switch input type %s", option)
                if (isAdded) ctx.toast(error.localizedMessage ?: ctx.getString(R.string.rime_input_types_failed))
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val listUi = ui ?: return
        if (!dirty) return
        val selectedCount = listUi.entries.count { it.selected }
        if (selectedCount < args.min) {
            requireContext().toast(getString(R.string.generic_multiselect_min, args.min))
            return
        }

        val payload = encodeItems(listUi.entries)
        val target = schemaListTarget
        val ctx = requireContext().applicationContext
        lifecycleScope.launch(NonCancellable) {
            Timber.i(
                "GenericMultiSelect save addon=%s path=%s option=%s rows=%d payloadLen=%d",
                args.addon,
                args.path,
                args.option,
                listUi.entries.size,
                payload.length
            )
            val config = RawConfig(listOfNotNull(RawConfig(args.option, payload), target).toTypedArray())
            try {
                viewModel.fcitx.runOnReady { setAddonSubConfig(args.addon, args.path, config) }
                if (ui === listUi && payload == encodeItems(listUi.entries)) dirty = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Failed to save scheme selection")
                ctx.toast(error.localizedMessage ?: ctx.getString(R.string.rime_scheme_settings_failed))
            }
        }
    }

    override fun onDestroyView() {
        schemaListTarget = null
        containerView = null
        ui = null
        isLoading = true
        super.onDestroyView()
    }

    private fun parseItems(text: String): List<MultiItem> {
        if (text.isBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('\t', limit = 3)
            if (parts.size < 3) return@mapNotNull null
            MultiItem(
                selected = parts[0] == "1",
                id = parts[1],
                label = sanitizeLabel(parts[2])
            )
        }.toList()
    }

    private fun sanitizeLabel(raw: String): String {
        val cleaned = raw.replace('\t', ' ').replace('|', ' ').trim()
        return cleaned.ifEmpty { raw.trim() }
    }

    private fun encodeItems(items: List<MultiItem>): String =
        items.joinToString("\n") { "${if (it.selected) "1" else "0"}\t${it.id}\t${it.label}" }

    companion object {
        private const val ADDON_RIME = "rime"
        private const val PATH_SCHEMA_SELECTOR = "schema-selector"
        private const val OPTION_SCHEMA_ITEMS = "Items"
    }
}
