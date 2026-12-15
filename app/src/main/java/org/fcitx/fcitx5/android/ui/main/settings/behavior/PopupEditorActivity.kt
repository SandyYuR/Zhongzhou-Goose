/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.behavior

import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.dialog.MaterialAlertDialogBuilder

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import org.fcitx.fcitx5.android.ui.common.SettingsUiActivity
import com.google.android.material.appbar.MaterialToolbar as Toolbar
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.input.popup.PopupProfiles
import org.fcitx.fcitx5.android.input.popup.PopupButtonCatalog
import org.fcitx.fcitx5.android.input.popup.PopupComponent
import org.fcitx.fcitx5.android.input.popup.candidate
import org.fcitx.fcitx5.android.input.config.ConfigProviders
import org.fcitx.fcitx5.android.input.config.ConfigProvider
import org.fcitx.fcitx5.android.ui.main.settings.behavior.share.JsonFileQrShareManager
import org.fcitx.fcitx5.android.ui.main.settings.behavior.share.LayoutQrTransferCodec
import org.fcitx.fcitx5.android.ui.main.settings.behavior.share.QrChunkCollector
import org.fcitx.fcitx5.android.ui.main.settings.behavior.share.QrScanOptions
import org.fcitx.fcitx5.android.ui.main.settings.behavior.utils.LayoutJsonUtils
import splitties.dimensions.dp
import org.fcitx.fcitx5.android.utils.FileUtil
import org.fcitx.fcitx5.android.utils.settingsColor
import timber.log.Timber
import splitties.views.backgroundColor
import splitties.views.dsl.core.add
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.wrapContent
import kotlinx.serialization.json.*
import java.io.File

class PopupEditorActivity : SettingsUiActivity() {

    private val toolbar by lazy {
        Toolbar(this).apply {
            backgroundColor = settingsColor(com.google.android.material.R.attr.colorSurfaceContainer)
            elevation = 0f
        }
    }

    private val recyclerView by lazy {
        RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@PopupEditorActivity)
            isNestedScrollingEnabled = false
        }
    }

    private val addRowButton by lazy {
        com.google.android.material.button.MaterialButton(this).apply {
            text = getString(R.string.popup_editor_add_mapping)
            setIconResource(R.drawable.ic_baseline_plus_24)
        }
    }

    private val usageHint by lazy {
        TextView(this).apply {
            text = getString(R.string.popup_editor_hint)
            textSize = 12f
            setTextColor(settingsColor(android.R.attr.textColorSecondary))
            setPadding(0, 0, 0, dp(12))
        }
    }

    private val mainContainer by lazy {
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
            addView(scopeButton)
            addView(addRowButton)
            addView(usageHint)
            addView(recyclerView, LinearLayout.LayoutParams(matchParent, 0, 1f))
        }
    }

    private val ui by lazy {
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                toolbar,
                LinearLayout.LayoutParams(matchParent, wrapContent)
            )
            addView(
                mainContainer,
                LinearLayout.LayoutParams(matchParent, 0).apply { weight = 1f }
            )
        }
    }

    private val provider: ConfigProvider = ConfigProviders.provider

    private val popupFile: File? by lazy { provider.popupPresetFile() }

    private val entries = linkedMapOf<String, MutableList<JsonElement>>()
    private lateinit var original: JsonObject
    private lateinit var profiles: PopupProfiles
    private val catalog = PopupButtonCatalog()
    private var schema = "default"
    private var shifted = false
    private val scopeButton by lazy {
        com.google.android.material.button.MaterialButton(this, null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setOnClickListener { chooseScope() }
        }
    }
    private val picker by lazy { PopupCandidatePicker(this) }

    @kotlinx.serialization.Serializable
    private data class Draft(val file: String?, val baseline: JsonObject, val entries: JsonObject,
                             val schema: String = "default", val shifted: Boolean = false)
    private val draftState by lazy { org.fcitx.fcitx5.android.ui.main.settings.behavior.data.EditorDraftState(this, "popup") }
    private var saveMenuItem: MenuItem? = null
    private var exportMenuItem: MenuItem? = null
    private var savingEntries: JsonObject? = null
    private var adapter: PopupAdapter? = null
    private val qrChunkCollector = QrChunkCollector()

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        importFromQrLongImage(uri)
    }

    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            cameraScanLauncher.launch(QrScanOptions.forPrompt(getString(R.string.text_keyboard_layout_qr_scan_prompt)))
        } else {
            showToast(getString(R.string.text_keyboard_layout_qr_camera_permission_denied))
        }
    }

    private val cameraScanLauncher = registerForActivityResult(com.journeyapps.barcodescanner.ScanContract()) { result ->
        val content = result?.contents ?: return@registerForActivityResult
        addImportedChunkFromText(content)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(ui)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.edit_popup_preset)

        // Intercept back before any state loads, so an unsaved exit is always caught.
        onBackPressedDispatcher.addCallback(this) { attemptExit() }

        picker.register()
        profiles = PopupProfiles.load()
        original = profiles.document
        draftState.read(savedInstanceState)?.let { payload ->
            runCatching { kotlinx.serialization.json.Json.decodeFromString<Draft>(payload) }.onSuccess { draft ->
                if (draft.file == popupFile?.canonicalPath) {
                    profiles = PopupProfiles.validate(draft.entries)
                    original = draft.baseline
                    schema = draft.schema
                    shifted = draft.shifted
                }
            }.onFailure { android.util.Log.w("PopupEditor", "Unable to restore editor draft") }
        }
        loadState()
        setupRecyclerView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        runCatching {
            draftState.save(outState, kotlinx.serialization.json.Json.encodeToString(
                Draft(popupFile?.canonicalPath, original, document(), schema, shifted)))
        }.onFailure { draftState.retain(outState) }
    }

    override fun onDestroy() {
        if (isFinishing) draftState.delete()
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        saveMenuItem = menu.add(Menu.NONE, MENU_SAVE_ID, Menu.NONE, "${getString(R.string.save)}")
        saveMenuItem?.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_WITH_TEXT)
        exportMenuItem = menu.add(Menu.NONE, MENU_QR_EXPORT_ID, Menu.NONE, getString(R.string.text_keyboard_layout_qr_export))
        exportMenuItem?.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        menu.add(Menu.NONE, MENU_QR_IMPORT_SCAN_ID, Menu.NONE, getString(R.string.text_keyboard_layout_qr_import_scan))
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        menu.add(Menu.NONE, MENU_QR_IMPORT_IMAGE_ID, Menu.NONE, getString(R.string.text_keyboard_layout_qr_import_image))
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        updateSaveButtonState()
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            attemptExit()
            true
        }
        MENU_SAVE_ID, MENU_QR_EXPORT_ID -> {
            savePopupPreset(export = item.itemId == MENU_QR_EXPORT_ID)
            true
        }
        MENU_QR_IMPORT_SCAN_ID -> {
            startCameraScanImport()
            true
        }
        MENU_QR_IMPORT_IMAGE_ID -> {
            pickImageLauncher.launch("image/*")
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun loadState() {
        entries.clear()
        profiles.entries(schema, shifted).toSortedMap().forEach { (key, values) -> entries[key] = values.toMutableList() }
        val state = getString(if (shifted) R.string.popup_shifted else R.string.popup_normal)
        scopeButton.text = getString(R.string.popup_scope, profiles.selected, schema, state)
        adapter?.notifyDataSetChanged()
        updateSaveButtonState()
    }

    private fun chooseScope() {
        profiles = PopupProfiles(document())
        val states = listOf(R.string.popup_profile, R.string.popup_schema,
            if (shifted) R.string.popup_switch_normal else R.string.popup_switch_shifted)
        MaterialAlertDialogBuilder(this).setTitle(scopeButton.text)
            .setItems(states.map { getString(it) }.toTypedArray()) { _, index ->
                when (index) {
                    0 -> chooseName(true)
                    1 -> chooseName(false)
                    else -> {
                        shifted = !shifted
                        loadState()
                    }
                }
            }.show()
    }

    private fun chooseName(profile: Boolean) {
        val title = if (profile) R.string.popup_profile else R.string.popup_schema
        val names = if (profile) profiles.profiles.keys.toList() else (listOf("default") + profiles.schemas.keys).distinct()
        val current = if (profile) profiles.selected else schema
        fun select(name: String) {
            if (profile) {
                val selected = profiles.profiles[name]?.jsonObject ?: profiles.active
                profiles = PopupProfiles(profiles.select(name, selected))
                schema = "default"
                shifted = false
            } else schema = name
            loadState()
        }
        val chooser = MaterialAlertDialogBuilder(this).setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), names.indexOf(current)) { dialog, index ->
                dialog.dismiss()
                select(names[index])
            }.setPositiveButton(if (profile) R.string.popup_duplicate else R.string.add) { _, _ ->
                val edit = TextInputEditText(this).apply { setSingleLine() }
                MaterialAlertDialogBuilder(this).setTitle(title).setView(edit)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val name = edit.text.toString().trim()
                        if (name in names) showToast(getString(R.string.popup_editor_key_exists, name))
                        else if (name.isNotEmpty()) select(name)
                    }.setNegativeButton(android.R.string.cancel, null).show()
            }
        if (profile && names.size > 1) {
            chooser.setNeutralButton(R.string.popup_delete_profile) { _, _ ->
                MaterialAlertDialogBuilder(this).setMessage(getString(R.string.popup_confirm_delete_profile, current))
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        profiles = PopupProfiles(profiles.removeSelected())
                        select(profiles.selected)
                    }.setNegativeButton(android.R.string.cancel, null).show()
            }
        }
        chooser.show()
    }

    private fun setupRecyclerView() {
        adapter = PopupAdapter()
        recyclerView.adapter = adapter
        recyclerView.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(outRect: android.graphics.Rect, view: android.view.View, parent: RecyclerView, state: RecyclerView.State) {
                outRect.bottom = dp(1)
            }
        })
        addRowButton.setOnClickListener { openEditor(null) }
    }

    private fun openEditor(originalKey: String?) {
        val currentKey = originalKey.orEmpty()
        val values = entries[originalKey].orEmpty().toMutableList()

        fun acceptCandidate(candidate: JsonElement): Boolean {
            if (runCatching { profiles.candidate(candidate) }.isSuccess) return true
            showToast(getString(R.string.popup_invalid_action))
            return false
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(12)
            setPadding(pad, pad, pad, pad)
        }

        val keyLabel = TextView(this).apply {
            text = getString(R.string.popup_editor_key)
            textSize = 13f
            setTextColor(settingsColor(android.R.attr.textColorSecondary))
        }

        var currentKeyValue = currentKey

        val keyEdit = TextView(this@PopupEditorActivity).apply {
            text = currentKeyValue.ifEmpty { getString(R.string.popup_editor_key_input_hint) }
            textSize = 16f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(settingsColor(com.google.android.material.R.attr.colorPrimaryContainer))
                setStroke(dp(1), settingsColor(com.google.android.material.R.attr.colorOutlineVariant))
                cornerRadius = dp(12).toFloat()
            }
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnPrimaryContainer))
            setOnClickListener {
                val edit = TextInputEditText(this@PopupEditorActivity).apply {
                    setText(currentKeyValue)
                    setSelection(text?.length ?: 0)
                    hint = getString(R.string.popup_editor_key_input_hint)
                }
                MaterialAlertDialogBuilder(this@PopupEditorActivity)
                    .setTitle(R.string.popup_editor_key)
                    .setView(edit)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val newKey = edit.text.toString().trim()
                        if (newKey.isNotEmpty()) {
                            currentKeyValue = newKey
                            text = newKey
                        }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }

        container.addView(keyLabel)
        container.addView(keyEdit)

        val valueLabel = TextView(this).apply {
            text = "${getString(R.string.popup_editor_values)} (${getString(R.string.popup_editor_hint_click_edit_long_press_delete)})"
            textSize = 13f
            setPadding(0, dp(10), 0, 0)
            setTextColor(settingsColor(android.R.attr.textColorSecondary))
        }
        container.addView(valueLabel)

        val candidatesFlow = DraggableFlowLayout(this).apply {
            dragStartHoldTimeMs = 180L
        }
        val candidateLongPressDeleteMs = 650L
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        var pendingDeleteRunnable: Runnable? = null
        fun cancelPendingDelete() {
            pendingDeleteRunnable?.let { candidatesFlow.removeCallbacks(it) }
            pendingDeleteRunnable = null
        }
        container.addView(candidatesFlow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(8)
        })

        // 构建候选词列表 - 只构建一次
        fun buildCandidates() {
            candidatesFlow.removeAllViews()
            values.forEachIndexed { index, value ->
                val candidateChip = TextView(this@PopupEditorActivity).apply {
                    text = profiles.candidate(value).caption(this@PopupEditorActivity, catalog)
                    textSize = 14f
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    gravity = android.view.Gravity.CENTER
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(settingsColor(android.R.attr.colorButtonNormal))
                        setStroke(dp(1), settingsColor(com.google.android.material.R.attr.colorOutlineVariant))
                        cornerRadius = dp(12).toFloat()
                    }
                    // 设置固定高度确保所有候选词高度一致
                    // dp(40) 能容纳大多数特殊字符（阿拉伯文、梵文等），gravity=CENTER 确保文字垂直居中
                    layoutParams = ViewGroup.MarginLayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(40)
                    ).apply {
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                    // 使用 tag 标记原始索引，用于拖拽结束后追踪
                    tag = index
                    var downX = 0f
                    var downY = 0f
                    var longPressTriggered = false
                    setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> {
                                downX = event.x
                                downY = event.y
                                longPressTriggered = false
                                cancelPendingDelete()
                                val task = Runnable {
                                    pendingDeleteRunnable = null
                                    if (candidatesFlow.isDragging) return@Runnable
                                    longPressTriggered = true
                                    candidatesFlow.cancelPendingDrag()
                                    performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                    MaterialAlertDialogBuilder(this@PopupEditorActivity)
                                        .setTitle(R.string.delete)
                                        .setMessage(getString(R.string.popup_editor_delete_candidate_confirm, text))
                                        .setPositiveButton(R.string.delete) { _, _ ->
                                            values.removeAt(index)
                                            buildCandidates()
                                        }
                                        .setNegativeButton(android.R.string.cancel, null)
                                        .show()
                                }
                                pendingDeleteRunnable = task
                                candidatesFlow.postDelayed(task, candidateLongPressDeleteMs)
                            }
                            android.view.MotionEvent.ACTION_MOVE -> {
                                if (kotlin.math.abs(event.x - downX) > touchSlop ||
                                    kotlin.math.abs(event.y - downY) > touchSlop) {
                                    cancelPendingDelete()
                                }
                            }
                            android.view.MotionEvent.ACTION_UP,
                            android.view.MotionEvent.ACTION_CANCEL -> {
                                cancelPendingDelete()
                            }
                        }
                        false
                    }
                    setOnClickListener {
                        if (longPressTriggered || candidatesFlow.isDragging) return@setOnClickListener
                        picker.edit(value) { replacement ->
                            if (!acceptCandidate(replacement)) return@edit
                            values[index] = replacement
                            buildCandidates()
                        }
                    }
                }
                candidatesFlow.addView(candidateChip)
            }

            // 添加按钮 - 与候选词保持一致的高度和样式
            val addChip = TextView(this@PopupEditorActivity).apply {
                // Excluded from dragging: it has no entry in `values`, so dropping a candidate
                // past it produced an index the data side rejects (see C13, same as the row
                // editor's "+" chip).
                tag = DraggableFlowLayout.TAG_NOT_DRAGGABLE
                text = getString(R.string.popup_editor_add_candidate_button)
                textSize = 14f
                setPadding(dp(10), dp(5), dp(10), dp(5))  // 与候选词相同的 padding
                gravity = android.view.Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(settingsColor(com.google.android.material.R.attr.colorPrimaryContainer))
                    setStroke(dp(1), settingsColor(com.google.android.material.R.attr.colorOutlineVariant))
                    cornerRadius = dp(12).toFloat()
                }
                setTextColor(settingsColor(com.google.android.material.R.attr.colorOnPrimaryContainer))
                // 设置固定高度与候选词一致（dp(40) 能容纳特殊字符）
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(40)
                ).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    picker.choose { newValue ->
                        if (!acceptCandidate(newValue)) return@choose
                        values.add(newValue)
                        buildCandidates()
                    }
                }
            }
            candidatesFlow.addView(addChip)
        }

        buildCandidates()

        // 设置拖拽监听器
        candidatesFlow.onDragListener = object : DraggableFlowLayout.OnDragListener {
            override fun onDragStarted(view: View, position: Int) {
                cancelPendingDelete()
            }

            override fun onDragPositionChanged(from: Int, to: Int) {
                // 不在这里更新数据，只在 onDragEnded 时根据最终位置更新
            }

            override fun onDragMoved(view: View, rawX: Float, rawY: Float) {}

            override fun onDragEnded(view: View, position: Int) {
                // 等待 Drag 动画完成后重建 UI
                candidatesFlow.postDelayed({
                    // 根据 FlowLayout 中视图的最终顺序更新数据
                    val newOrder = mutableListOf<JsonElement>()
                    for (i in 0 until candidatesFlow.childCount) {
                        val child = candidatesFlow.getChildAt(i)
                        if (child is TextView) {
                            // Skip the add button by tag, not by comparing its label: a candidate
                            // whose text happened to equal that label was dropped from the list.
                            if (child.tag == DraggableFlowLayout.TAG_NOT_DRAGGABLE) continue
                            values.getOrNull(child.tag as? Int ?: continue)?.let(newOrder::add)
                        }
                    }
                    // 验证：新列表长度应该等于原列表长度，且内容相同（顺序可能不同）
                    if (newOrder.size == values.size && 
                        newOrder.groupingBy { it }.eachCount() == values.groupingBy { it }.eachCount()) {
                        values.clear()
                        values.addAll(newOrder)
                        updateSaveButtonState()
                    }
                    buildCandidates()
                }, 300)
            }
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (originalKey == null) R.string.add else R.string.edit)
            .setView(android.widget.ScrollView(this).apply { addView(container) })
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newKey = currentKeyValue
                if (newKey.isBlank() || newKey == getString(R.string.popup_editor_key_input_hint)) {
                    showToast(getString(R.string.popup_editor_key_empty))
                    return@setOnClickListener
                }
                if (newKey != currentKey && entries.containsKey(newKey)) {
                    showToast(getString(R.string.popup_editor_key_exists, newKey))
                    return@setOnClickListener
                }

                val positionChanged = originalKey != null && originalKey != newKey
                val oldPosition = if (positionChanged) {
                    entries.keys.indexOf(originalKey)
                } else {
                    entries.keys.indexOf(newKey)
                }

                if (positionChanged) {
                    entries.remove(originalKey)
                }
                entries[newKey] = values

                // 通知 adapter 数据变化
                adapter?.let { adapter ->
                    if (positionChanged && oldPosition >= 0) {
                        // Key 改变：先删除旧位置，再插入新位置
                        adapter.notifyItemRemoved(oldPosition)
                        val newPosition = entries.keys.indexOf(newKey)
                        adapter.notifyItemInserted(newPosition)
                    } else if (originalKey == null) {
                        // 新增条目
                        val newPosition = entries.keys.indexOf(newKey)
                        adapter.notifyItemInserted(newPosition)
                    } else {
                        // 仅值改变
                        adapter.notifyItemChanged(oldPosition)
                    }
                }

                updateSaveButtonState()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmDelete(key: String) {
        val position = entries.keys.indexOf(key)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete)
            .setMessage(getString(R.string.popup_editor_delete_confirm, key))
            .setPositiveButton(R.string.delete) { _, _ ->
                entries.remove(key)
                adapter?.notifyItemRemoved(position)
                updateSaveButtonState()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun savePopupPreset(export: Boolean) {
        if (savingEntries != null) return
        val file = popupFile ?: run {
            showToast(getString(R.string.cannot_resolve_popup_preset))
            return
        }

        // Editing can continue during IO. Only the snapshot that reaches disk becomes the baseline.
        val snapshot = document()
        val changed = snapshot != original
        savingEntries = snapshot
        updateSaveButtonState()
        lifecycleScope.launch {
            try {
                val written = withContext(Dispatchers.IO) {
                    if (!changed && file.isFile && file.length() > 0) return@withContext false
                    PopupProfiles.validate(snapshot)
                    FileUtil.writeAtomically(file, LayoutJsonUtils.formatJsonCompact(snapshot) + "\n")
                    true
                }
                if (written) {
                    original = snapshot
                    PopupComponent.invalidatePopupPresetCache()
                    ConfigProviders.ensureWatching()
                    showToast(getString(R.string.popup_preset_saved_at))
                }
                if (export) exportPopupAsQrLongImage(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save popup preset %s", file.name)
                showToast(getString(R.string.save_failed))
            } finally {
                savingEntries = null
                updateSaveButtonState()
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private suspend fun exportPopupAsQrLongImage(file: File) {
        try {
            val (longImage, _) = withContext(Dispatchers.Default) {
                JsonFileQrShareManager.encodeSavedJsonFileToLongImage(
                    file = file,
                    transferType = LayoutQrTransferCodec.TRANSFER_TYPE_POPUP,
                    typeLabel = getString(R.string.qr_payload_type_popup),
                    nameLabel = file.name
                )
            }
            val uri = JsonFileQrShareManager.saveLongImageToShareCache(this, longImage, "popup-preset-qr")
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, getString(R.string.text_keyboard_layout_qr_share_title)))
            showToast(getString(R.string.text_keyboard_layout_qr_exported))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showToast(getString(R.string.text_keyboard_layout_qr_export_failed, e.localizedMessage ?: ""))
        }
    }

    private fun startCameraScanImport() {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraScanLauncher.launch(QrScanOptions.forPrompt(getString(R.string.text_keyboard_layout_qr_scan_prompt)))
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun importFromQrLongImage(uri: Uri) {
        lifecycleScope.launch {
            try {
                val chunks = withContext(Dispatchers.Default) {
                    JsonFileQrShareManager.decodeQrChunksFromImage(this@PopupEditorActivity, uri)
                }
                if (chunks.isEmpty()) {
                    showToast(getString(R.string.text_keyboard_layout_qr_import_no_chunk))
                    return@launch
                }
                val firstChunk = runCatching { LayoutQrTransferCodec.parseChunk(chunks.first()) }.getOrNull()
                val detectedType = firstChunk?.let { LayoutQrTransferCodec.detectTransferType(it.transferId) }
                if (detectedType != null && detectedType != LayoutQrTransferCodec.TRANSFER_TYPE_POPUP) {
                    showToast(
                        getString(
                            R.string.text_keyboard_layout_qr_type_mismatch,
                            getString(R.string.qr_payload_type_popup),
                            when (detectedType) {
                                LayoutQrTransferCodec.TRANSFER_TYPE_THEME -> getString(R.string.qr_payload_type_theme)
                                LayoutQrTransferCodec.TRANSFER_TYPE_LAYOUT -> getString(R.string.qr_payload_type_layout)
                                LayoutQrTransferCodec.TRANSFER_TYPE_POPUP -> getString(R.string.qr_payload_type_popup)
                                else -> getString(R.string.qr_payload_type_unknown)
                            }
                        )
                    )
                    return@launch
                }
                val json = JsonFileQrShareManager.decodeChunksToJson(chunks)
                applyImportedPopupJson(json)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                showToast(getString(R.string.text_keyboard_layout_qr_import_failed, error.localizedMessage ?: ""))
            }
        }
    }

    private fun addImportedChunkFromText(raw: String) {
        val headerChunk = JsonFileQrShareManager.parseQrPayload(raw)
        val headerType = headerChunk?.let { LayoutQrTransferCodec.detectTransferType(it.transferId) }
        if (headerType != null && headerType != LayoutQrTransferCodec.TRANSFER_TYPE_POPUP) {
            showToast(
                getString(
                    R.string.text_keyboard_layout_qr_type_mismatch,
                    getString(R.string.qr_payload_type_popup),
                    when (headerType) {
                        LayoutQrTransferCodec.TRANSFER_TYPE_THEME -> getString(R.string.qr_payload_type_theme)
                        LayoutQrTransferCodec.TRANSFER_TYPE_LAYOUT -> getString(R.string.qr_payload_type_layout)
                        LayoutQrTransferCodec.TRANSFER_TYPE_POPUP -> getString(R.string.qr_payload_type_popup)
                        else -> getString(R.string.qr_payload_type_unknown)
                    }
                )
            )
            return
        }
        val progress = runCatching { qrChunkCollector.addAndMaybeAssemble(raw) }.getOrNull()
        if (progress == null) {
            showToast(getString(R.string.text_keyboard_layout_qr_invalid_payload))
            return
        }
        if (progress.duplicate) {
            showToast(getString(R.string.text_keyboard_layout_qr_duplicate_chunk))
        }
        showToast(getString(R.string.text_keyboard_layout_qr_scan_progress, progress.current, progress.total))
        progress.completedJson?.let {
            applyImportedPopupJson(it)
            return
        }
        cameraScanLauncher.launch(QrScanOptions.forPrompt(getString(R.string.text_keyboard_layout_qr_scan_prompt)))
    }

    private fun applyImportedPopupJson(json: String) {
        runCatching {
            PopupProfiles.validate(Json.parseToJsonElement(json).jsonObject).also { require(it.names.isNotEmpty()) }
        }.onSuccess { parsed ->
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.text_keyboard_layout_qr_import_confirm_title)
                .setMessage(getString(R.string.text_keyboard_layout_qr_import_confirm_message, parsed.names.size))
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    profiles = parsed
                    schema = "default"
                    shifted = false
                    loadState()
                    showToast(getString(R.string.text_keyboard_layout_qr_import_success))
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }.onFailure {
            val message = it.message.orEmpty()
            if (message.startsWith("type_mismatch:")) {
                val type = message.removePrefix("type_mismatch:").firstOrNull()
                showToast(
                    getString(
                        R.string.text_keyboard_layout_qr_type_mismatch,
                        getString(R.string.qr_payload_type_popup),
                        when (type) {
                            LayoutQrTransferCodec.TRANSFER_TYPE_THEME -> getString(R.string.qr_payload_type_theme)
                            LayoutQrTransferCodec.TRANSFER_TYPE_LAYOUT -> getString(R.string.qr_payload_type_layout)
                            LayoutQrTransferCodec.TRANSFER_TYPE_POPUP -> getString(R.string.qr_payload_type_popup)
                            else -> getString(R.string.qr_payload_type_unknown)
                        }
                    )
                )
            } else {
                showToast(getString(R.string.text_keyboard_layout_qr_import_failed, it.localizedMessage ?: ""))
            }
        }
    }

    private fun document() = profiles.replace(schema, shifted, entries)

    private fun hasChanges(): Boolean {
        // Reverting to the old baseline during a write still leaves a draft if the write succeeds.
        val pending = savingEntries
        return (pending != null && pending != original) || document() != original
    }

    private fun updateSaveButtonState() {
        saveMenuItem?.isEnabled = savingEntries == null && hasChanges()
        exportMenuItem?.isEnabled = savingEntries == null
    }

    /**
     * Leave the editor, asking first when the preset was edited but never saved.
     *
     * Both the toolbar home button and the system back gesture come through here: with
     * predictive back enabled, an [android.app.Activity.onBackPressed] override is never called.
     */
    private fun attemptExit() {
        if (!hasChanges()) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.unsaved_changes_title)
            .setMessage(R.string.unsaved_changes_message)
            .setPositiveButton(R.string.unsaved_changes_discard) { _, _ -> finish() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * RecyclerView Adapter for popup entries
     */
    private inner class PopupAdapter : RecyclerView.Adapter<PopupAdapter.ViewHolder>() {

        private val sortedKeys: List<String>
            get() = entries.keys.toList()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val container = LinearLayout(this@PopupEditorActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(matchParent, wrapContent).apply {
                    bottomMargin = dp(8)
                }
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(settingsColor(com.google.android.material.R.attr.colorSurfaceBright))
                    cornerRadius = dp(16).toFloat()
                }
                clipToOutline = true
            }
            val rowLayout = LinearLayout(this@PopupEditorActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(12), dp(8), dp(8), dp(8))
            }
            container.addView(rowLayout)
            return ViewHolder(container, rowLayout)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val key = sortedKeys[position]
            val values = entries[key].orEmpty()

            holder.bind(key, values)
        }

        override fun getItemCount(): Int = entries.size

        inner class ViewHolder(
            private val container: LinearLayout,
            private val rowLayout: LinearLayout
        ) : RecyclerView.ViewHolder(container) {

            private val keyBadge: TextView
            private val candidatesFlow: FlowLayout

            init {
                keyBadge = TextView(rowLayout.context).apply {
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    gravity = android.view.Gravity.CENTER
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(settingsColor(com.google.android.material.R.attr.colorPrimaryContainer))
                        setStroke(dp(1), settingsColor(com.google.android.material.R.attr.colorOutlineVariant))
                        cornerRadius = dp(12).toFloat()
                    }
                    setTextColor(settingsColor(com.google.android.material.R.attr.colorOnPrimaryContainer))
                }

                candidatesFlow = FlowLayout(rowLayout.context).apply {
                    setPadding(dp(8), 0, 0, 0)
                }

                // keyBadge 设置固定高度与候选词一致
                rowLayout.addView(keyBadge, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(40)
                ).apply {
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setMargins(0, dp(4), dp(8), dp(4))
                })
                rowLayout.addView(candidatesFlow, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    weight = 1f
                    gravity = android.view.Gravity.CENTER_VERTICAL
                })

                rowLayout.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) {
                        openEditor(sortedKeys[pos])
                    }
                }
                rowLayout.setOnLongClickListener {
                    val pos = bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) {
                        confirmDelete(sortedKeys[pos])
                    }
                    true
                }
            }

            fun bind(key: String, values: List<JsonElement>) {
                keyBadge.text = key
                candidatesFlow.removeAllViews()
                values.forEach { value ->
                    val candidateChip = TextView(rowLayout.context).apply {
                        text = profiles.candidate(value).caption(this@PopupEditorActivity, catalog)
                        textSize = 14f
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                        gravity = android.view.Gravity.CENTER
                        background = android.graphics.drawable.GradientDrawable().apply {
                            setColor(settingsColor(android.R.attr.colorButtonNormal))
                            setStroke(dp(1), settingsColor(com.google.android.material.R.attr.colorOutlineVariant))
                            cornerRadius = dp(12).toFloat()
                        }
                        // 设置固定高度确保所有候选词高度一致（dp(40) 能容纳特殊字符）
                        layoutParams = ViewGroup.MarginLayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            dp(40)
                        ).apply {
                            setMargins(dp(4), dp(4), dp(4), dp(4))
                        }
                    }
                    candidatesFlow.addView(candidateChip)
                }
            }
        }
    }

    companion object {
        private const val MENU_SAVE_ID = 2001
        private const val MENU_QR_EXPORT_ID = 2002
        private const val MENU_QR_IMPORT_SCAN_ID = 2003
        private const val MENU_QR_IMPORT_IMAGE_ID = 2004
    }
}
