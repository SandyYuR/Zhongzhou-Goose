/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.webdav

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkInfo
import com.google.android.material.appbar.MaterialToolbar as Toolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.RimeUserDictionaryFiles
import org.fcitx.fcitx5.android.data.webdav.WebDavAddress
import org.fcitx.fcitx5.android.data.webdav.WebDavClient
import org.fcitx.fcitx5.android.data.webdav.LayoutSnapshot
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.fcitx.fcitx5.android.data.webdav.WebDavConfig
import org.fcitx.fcitx5.android.data.webdav.WebDavRimeSync
import org.fcitx.fcitx5.android.data.webdav.WebDavRun
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncStateStore
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncPreferences
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncScheduler
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncWorker
import org.fcitx.fcitx5.android.ui.common.OperationStatusView
import org.fcitx.fcitx5.android.ui.common.MaterialSpinner
import org.fcitx.fcitx5.android.ui.common.SettingsUiActivity
import org.fcitx.fcitx5.android.ui.common.WrappingActionRow
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorUi
import org.fcitx.fcitx5.android.utils.settingsColor

/**
 * Settings page for mirroring the Rime `sync` directory with a WebDAV collection
 * (Nextcloud, Synology, ...). Scheduling lives on [WebDavScheduleActivity]; both the
 * manual and the scheduled sync run in [WebDavSyncWorker].
 */
class WebDavSyncActivity : SettingsUiActivity() {
    private var serverBasePath = ""
    private lateinit var serverField: TextInputEditText
    private lateinit var protocolField: MaterialSpinner
    private lateinit var portField: TextInputEditText
    private lateinit var portLayout: TextInputLayout
    private lateinit var remoteDirField: TextInputEditText
    private lateinit var remoteDirLayout: TextInputLayout
    private lateinit var urlPreview: TextView
    private lateinit var usernameField: TextInputEditText
    private lateinit var passwordField: TextInputEditText
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var testButton: MaterialButton
    private lateinit var saveButton: MaterialButton
    private lateinit var clearButton: MaterialButton
    private lateinit var syncButton: MaterialButton
    private lateinit var layoutButton: MaterialButton
    private lateinit var scheduleSummary: TextView
    private lateinit var scheduleButton: MaterialButton
    private lateinit var scheduleTarget: TextView
    private lateinit var directoryPath: TextView
    private lateinit var localInfo: TextView
    private lateinit var status: OperationStatusView

    private val preferences by lazy { WebDavSyncPreferences(this) }
    private var savedConfig: WebDavConfig? = null
    private var draftAccount: String? = null
    private var renderingAddress = false
    private var localInfoJob: Job? = null
    private var periodicStatus: Int? = null
    private var busy = false
    private var manualRequestId: UUID? = null
    private var pendingManualTarget: String? = null

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            pendingManualTarget?.let(::enqueueManualSync)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        render(preferences.load())
        savedInstanceState?.getBundle("connectionDraft")?.let { draft ->
            usernameField.setText(draft.getString("username", ""))
            renderAddress(WebDavAddress(
                scheme = draft.getString("scheme", "https"),
                host = draft.getString("host", ""),
                port = draft.getString("port", ""),
                directory = draft.getString("directory", ""),
                basePath = draft.getString("basePath", "")
            ))
        }
        pendingManualTarget = savedInstanceState?.getString(WebDavSyncWorker.TARGET)
        manualRequestId = savedInstanceState?.getString("manualRequestId")?.let(UUID::fromString)
        if (pendingManualTarget != null) setBusy(true)
        observeManualSync()
        observeSchedule()
    }

    override fun onResume() {
        super.onResume()
        val current = preferences.load()
        if (savedConfig != current) render(current)
        updateScheduleSummary()
        updateLocalInfo()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        // The password stays out of both the view hierarchy and saved instance state. A
        // pasted, not-yet-validated URL can also contain credentials or a query token.
        val draft = currentAddress()
        val authority = draft.host.substringAfter("://").substringBefore('/')
        outState.putBundle("connectionDraft", Bundle().apply {
            putString("scheme", draft.scheme)
            if ('@' !in authority && '?' !in draft.host && '#' !in draft.host) putString("host", draft.host)
            putString("port", draft.port)
            putString("directory", draft.directory)
            putString("basePath", draft.basePath)
            putString("username", usernameField.text.toString())
        })
        pendingManualTarget?.let { outState.putString(WebDavSyncWorker.TARGET, it) }
        manualRequestId?.let { outState.putString("manualRequestId", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val toolbar = Toolbar(this).apply {
            id = R.id.toolbar
            setTitle(R.string.webdav_sync_title)
            setNavigationIcon(R.drawable.ic_baseline_arrow_back_24)
            setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description)
        }
        root.addView(toolbar)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        root.addView(ScrollView(this).apply { addView(page) }, LinearLayout.LayoutParams(-1, 0, 1f))

        val serverCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        serverCard.addView(sectionTitle(R.string.webdav_sync_section_server))
        serverCard.addView(
            TextView(this).apply {
                setText(R.string.webdav_sync_description)
                textSize = 14f
                setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
        )
        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        serverCard.addView(addressRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        protocolField = MaterialSpinner(this, cornerRadiusDp = 12).apply {
            contentDescription = getString(R.string.webdav_sync_protocol)
            minimumHeight = dp(56)
            adapter = ArrayAdapter(
                this@WebDavSyncActivity,
                android.R.layout.simple_spinner_item,
                listOf("https", "http")
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        addressRow.addView(protocolField, LinearLayout.LayoutParams(-2, -2))
        serverField = addField(
            addressRow,
            R.string.webdav_sync_server_label,
            0,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) }
        )
        serverCard.addView(TextView(this).apply {
            setText(R.string.webdav_sync_server_hint)
            textSize = 12f
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        portField = addField(
            serverCard,
            R.string.webdav_sync_port,
            0,
            InputType.TYPE_CLASS_NUMBER,
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) }
        ).apply { minimumWidth = dp(128) }
        remoteDirField = addField(
            serverCard,
            R.string.webdav_sync_remote_dir_label,
            R.string.webdav_sync_remote_dir_hint,
            InputType.TYPE_CLASS_TEXT
        )
        urlPreview = TextView(this).apply {
            textSize = 12f
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        }
        serverCard.addView(urlPreview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        usernameField = addField(
            serverCard,
            R.string.webdav_sync_username_label,
            R.string.webdav_sync_username_hint,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )
        passwordField = addField(
            serverCard,
            R.string.webdav_sync_password_label,
            R.string.webdav_sync_password_hint,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        ).apply {
            isSaveEnabled = false
            doAfterTextChanged { passwordLayout.error = null }
        }

        val actions = WrappingActionRow(this)
        testButton = EditorUi.button(this, R.string.webdav_sync_test, tonal = true, action = ::testConnection)
        saveButton = EditorUi.button(this, R.string.save, tonal = true) {
            val config = saveDraft() ?: return@button
            showStatus(getString(R.string.saved), config.rootUrl, OperationStatusView.State.SUCCESS)
        }
        syncButton = EditorUi.button(this, R.string.webdav_save_sync, action = ::startManualSync)
        actions.addView(testButton)
        actions.addView(saveButton)
        actions.addView(syncButton)
        serverCard.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
        val secondaryActions = WrappingActionRow(this)
        clearButton = EditorUi.button(this, R.string.webdav_clear_connection, tonal = true, action = ::confirmClear)
        secondaryActions.addView(clearButton)
        layoutButton = MaterialButton(this).apply {
            text = "手动同步布局…"
            minHeight = dp(48)
            setOnClickListener { chooseLayoutTransfer() }
        }
        secondaryActions.addView(layoutButton)
        serverCard.addView(secondaryActions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        status = OperationStatusView(this).apply { visibility = View.GONE }
        serverCard.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        page.addView(EditorUi.card(this, serverCard), LinearLayout.LayoutParams(-1, -2))

        val scheduleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scheduleCard.addView(sectionTitle(R.string.webdav_sync_schedule_title))
        scheduleTarget = TextView(this).apply {
            textSize = 13f
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        }
        scheduleCard.addView(scheduleTarget, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        scheduleSummary = TextView(this).apply {
            textSize = 16f
            setTextColor(settingsColor(androidx.appcompat.R.attr.colorPrimary))
        }
        scheduleCard.addView(
            scheduleSummary,
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
        )
        scheduleButton = MaterialButton(this).apply {
            setText(R.string.webdav_sync_schedule_open)
            isAllCaps = false
            textSize = 14f
            minHeight = dp(48)
            setOnClickListener {
                startActivity(Intent(this@WebDavSyncActivity, WebDavScheduleActivity::class.java))
            }
        }
        scheduleCard.addView(
            scheduleButton,
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        )
        page.addView(
            EditorUi.card(this, scheduleCard),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
        )

        val directoryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        directoryCard.addView(sectionTitle(R.string.webdav_sync_directory_title))
        directoryPath = TextView(this).apply {
            textSize = 14f
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurface))
            setTextIsSelectable(true)
            setText(R.string.webdav_sync_directory_loading)
        }
        directoryCard.addView(directoryPath, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        directoryCard.addView(
            TextView(this).apply {
                setText(R.string.webdav_local_snapshot_types)
                textSize = 14f
                setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
        )
        localInfo = TextView(this).apply {
            textSize = 13f
            setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        }
        directoryCard.addView(localInfo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        page.addView(
            EditorUi.card(this, directoryCard),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) }
        )

        setContentView(root)
        setSupportActionBar(toolbar)
        listOf(serverField, portField, remoteDirField, usernameField).forEach { field ->
            field.doAfterTextChanged { updateAddressPreview() }
        }
        serverField.setOnFocusChangeListener { _, focused ->
            if (!focused) currentAddress().resolve()?.let(::renderAddress)
        }
        protocolField.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateAddressPreview()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        updateAddressPreview()
    }

    private fun addField(
        parent: LinearLayout,
        labelRes: Int,
        hintRes: Int,
        inputType: Int,
        params: LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
    ): TextInputEditText {
        val layout = TextInputLayout(this).apply {
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            hint = getString(labelRes)
            if (hintRes != 0) helperText = getString(hintRes)
        }
        val field = TextInputEditText(this).apply { this.inputType = inputType }
        layout.addView(field, LinearLayout.LayoutParams(-1, -2))
        parent.addView(layout, params)
        if (labelRes == R.string.webdav_sync_port) {
            portLayout = layout
            layout.isExpandedHintEnabled = false
        }
        if (labelRes == R.string.webdav_sync_remote_dir_label) remoteDirLayout = layout
        if (labelRes == R.string.webdav_sync_password_label) passwordLayout = layout
        return field
    }

    private fun sectionTitle(res: Int): TextView = TextView(this).apply {
        setText(res)
        textSize = 16f
        setTextColor(settingsColor(com.google.android.material.R.attr.colorOnSurface))
    }

    private fun render(config: WebDavConfig?) {
        if (savedConfig != config) localInfo.text = ""
        savedConfig = config
        clearButton.visibility = if (config == null) View.GONE else View.VISIBLE
        passwordField.text?.clear()
        passwordLayout.error = null
        usernameField.setText(config?.username.orEmpty())
        val address = config?.let { WebDavAddress.fromUrl(it.baseUrl)?.copy(directory = it.normalizedRemoteDir) }
        renderAddress(address ?: WebDavAddress())
    }

    private fun currentAddress() = WebDavAddress(
        scheme = if (protocolField.selectedItemPosition == 1) "http" else "https",
        host = serverField.text?.toString().orEmpty(),
        port = portField.text?.toString().orEmpty(),
        directory = remoteDirField.text?.toString().orEmpty(),
        basePath = serverBasePath
    )

    private fun renderAddress(address: WebDavAddress) {
        // Splitting a pasted URL into the visible fields must retain its collection path.
        renderingAddress = true
        serverBasePath = address.basePath
        protocolField.setSelection(if (address.scheme == "http") 1 else 0)
        if (serverField.text?.toString() != address.host) serverField.setText(address.host)
        if (portField.text?.toString() != address.port) portField.setText(address.port)
        if (remoteDirField.text?.toString() != address.directory) remoteDirField.setText(address.directory)
        renderingAddress = false
        updateAddressPreview()
    }

    private fun updateAddressPreview() {
        if (renderingAddress) return
        val draft = currentAddress()
        val address = draft.resolve()
        val account = address?.let { WebDavConfig(it.origin, "", usernameField.text.toString(), "").accountKey }
        if (account != draftAccount) {
            draftAccount = account
            passwordField.text?.clear()
            passwordLayout.error = null
        }
        val sameAccount = savedConfig?.takeIf { account != null && it.accountKey == account }
        passwordLayout.helperText = getString(when {
            sameAccount?.passwordUnavailable == true -> R.string.webdav_password_unavailable
            !sameAccount?.password.isNullOrEmpty() -> R.string.webdav_password_saved
            else -> R.string.webdav_sync_password_hint
        })
        val portHint = (address ?: draft).portHint
        if (portLayout.placeholderText != portHint) portLayout.placeholderText = portHint
        val directory = address?.relativeDirectory()
        val badDirectory = draft.directory.isNotBlank() && draft.relativeDirectory() == null
        remoteDirLayout.error = if (badDirectory) getString(R.string.webdav_sync_invalid_remote_dir) else null
        urlPreview.text = if (address != null && directory != null) {
            val preview = WebDavConfig(address.origin, directory, "", "").rootUrl
            getString(R.string.webdav_sync_url_preview, preview)
        } else {
            getString(R.string.webdav_sync_url_example)
        }
    }

    private fun collectConfig(): WebDavConfig? {
        val address = currentAddress().resolve()
        if (address == null) {
            showStatus(getString(R.string.webdav_sync_invalid_url), "", OperationStatusView.State.ERROR)
            return null
        }
        renderAddress(address)
        val directory = address.relativeDirectory()
        if (directory == null) {
            remoteDirLayout.error = getString(R.string.webdav_sync_invalid_remote_dir)
            return null
        }
        if (preferences.load() != savedConfig) {
            showStatus(getString(R.string.webdav_sync_target_changed), "", OperationStatusView.State.ERROR)
            return null
        }
        val draft = WebDavConfig(address.origin, directory, usernameField.text.toString().trim(), passwordField.text.toString())
        return draft.withSavedPassword(savedConfig) ?: run {
            passwordLayout.error = getString(
                if (savedConfig?.passwordUnavailable == true) R.string.webdav_password_unavailable
                else R.string.webdav_account_changed
            )
            null
        }
    }

    private fun updateScheduleSummary() {
        if (!::scheduleSummary.isInitialized) return
        val schedule = preferences.loadSchedule()
        scheduleTarget.text = savedConfig?.let { getString(R.string.webdav_saved_target, it.rootUrl) }
            ?: getString(R.string.webdav_target_unsaved)
        scheduleSummary.text = if (schedule.enabled && savedConfig != null && periodicStatus != null) {
            getString(checkNotNull(periodicStatus))
        } else WebDavScheduleText.nextSync(this, schedule, preferences.nextSyncAt)
    }

    private fun testConnection() {
        if (busy) return
        val config = collectConfig() ?: return
        setBusy(true)
        showStatus(getString(R.string.webdav_sync_testing), "", OperationStatusView.State.WORKING, 0)
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { WebDavClient(config).checkConnection() }
                showStatus(
                    getString(R.string.webdav_sync_test_ok),
                    config.rootUrl,
                    OperationStatusView.State.SUCCESS
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showStatus(getString(R.string.webdav_sync_test_failed, describe(e)), "", OperationStatusView.State.ERROR)
            } finally {
                setBusy(false)
            }
        }
    }

    private fun chooseLayoutTransfer() {
        if (busy) return
        val config = collectConfig() ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("手动同步布局")
            .setMessage("只传输布局文件、全局与方案选择、数字及文本编辑布局偏好。文件含按键宏和自定义文本，请仅使用可信服务器。此操作不加入词库自动同步。\n\n${config.fileUrl(LayoutSnapshot.REMOTE)}")
            .setPositiveButton("上传…") { _, _ -> prepareLayoutTransfer(config, upload = true) }
            .setNeutralButton("下载…") { _, _ -> prepareLayoutTransfer(config, upload = false) }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun prepareLayoutTransfer(config: WebDavConfig, upload: Boolean) {
        val client = WebDavClient(config)
        layoutTask("正在检查布局…") {
            val (snapshot, previous) = withContext(Dispatchers.IO) {
                if (upload) LayoutSnapshot.capture() to client.stat(LayoutSnapshot.REMOTE)
                else LayoutSnapshot.download(client) to null
            }
            status.visibility = View.GONE
            val impact = when {
                !upload -> "应用后将替换全局布局、方案选择及用途偏好，未绑定的方案跟随全局。同名且内容不同的文件另存为副本，本机原文件保留。"
                previous != null -> "将覆盖该服务器已有的布局快照。若其他设备已更新快照，本次上传会中止。"
                else -> "将在服务器新建布局快照。"
            }
            MaterialAlertDialogBuilder(this@WebDavSyncActivity)
                .setTitle(if (upload) "上传布局快照？" else "应用下载的布局？")
                .setMessage("当前布局：${snapshot.global}\n套装：${snapshot.profiles.size} 个，方案绑定：${snapshot.bindings.size} 个\n${snapshot.profiles.keys.joinToString()}\n\n$impact")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(if (upload) "确认上传" else "应用到本机") { _, _ ->
                    layoutTask("正在同步布局…") {
                        val message = withContext(Dispatchers.IO) {
                            if (upload) {
                                client.ensureDirectory("")
                                snapshot.upload(client, previous)
                                "已上传 ${snapshot.profiles.size} 套布局"
                            } else {
                                val installed = snapshot.install()
                                "当前布局：${installed.getValue(snapshot.global)}，另存副本 ${installed.count { it.key != it.value }} 套"
                            }
                        }
                        showStatus("布局同步完成", message, OperationStatusView.State.SUCCESS)
                    }
                }.show()
        }
    }

    private fun layoutTask(title: String, action: suspend () -> Unit) {
        if (busy) return
        setBusy(true)
        showStatus(title, "", OperationStatusView.State.WORKING, 0)
        lifecycleScope.launch {
            try {
                action()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                showStatus("布局同步失败", describe(error), OperationStatusView.State.ERROR)
            } finally {
                setBusy(false)
            }
        }
    }

    private fun startManualSync() {
        if (busy) return
        val config = saveDraft() ?: return
        setBusy(true)
        showStatus(getString(R.string.webdav_sync_directory_loading), "", OperationStatusView.State.WORKING)
        lifecycleScope.launch {
            val target = withContext(Dispatchers.IO) {
                WebDavRimeSync.withCurrentTarget { WebDavSyncStateStore.fileForTarget(filesDir, config, it).name }
            }
            if (target == null || preferences.load() != config) {
                setBusy(false)
                val reason = if (target == null) R.string.webdav_sync_no_local_dir else R.string.webdav_sync_target_changed
                showStatus(getString(reason), "", OperationStatusView.State.ERROR)
            } else if (needsNotificationPermission()) {
                pendingManualTarget = target
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                enqueueManualSync(target)
            }
        }
    }

    private fun enqueueManualSync(target: String) {
        pendingManualTarget = null
        setBusy(true)
        showStatus(getString(R.string.webdav_sync_syncing), "", OperationStatusView.State.WORKING, 0)
        manualRequestId = WebDavSyncScheduler.enqueueManual(this, target)
    }

    private fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

    private fun observeSchedule() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WebDavSyncScheduler.periodicWorkFlow(this@WebDavSyncActivity).map { infos ->
                    val task = infos.firstOrNull { !it.state.isFinished }
                    task?.id to when {
                        task?.state == WorkInfo.State.RUNNING -> R.string.webdav_scheduled_running
                        task != null && task.runAttemptCount > 0 -> R.string.webdav_scheduled_deferred
                        else -> null
                    }
                }.distinctUntilChanged().collect { (_, state) ->
                    periodicStatus = state
                    updateScheduleSummary()
                    updateLocalInfo()
                }
            }
        }
    }

    private fun observeManualSync() {
        lifecycleScope.launch {
            WebDavSyncScheduler.manualWorkFlow(this@WebDavSyncActivity).collect { infos ->
                // Unique work can contain old, cancelled requests in any order.
                val expected = manualRequestId
                val info = infos.firstOrNull {
                    if (expected != null) it.id == expected else !busy && it.state == WorkInfo.State.RUNNING
                } ?: return@collect
                manualRequestId = info.id
                when (info.state) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                        setBusy(true)
                        showStatus(
                            getString(R.string.webdav_sync_syncing),
                            getString(
                                if (info.runAttemptCount > 0) R.string.webdav_sync_waiting_for_input
                                else R.string.webdav_sync_manual_queued
                            ),
                            OperationStatusView.State.WORKING,
                            0
                        )
                    }

                    WorkInfo.State.RUNNING -> {
                        setBusy(true)
                        val phase = info.progress.getString(WebDavSyncWorker.PROGRESS_PHASE).orEmpty()
                        val done = info.progress.getInt(WebDavSyncWorker.PROGRESS_DONE, 0)
                        val total = info.progress.getInt(WebDavSyncWorker.PROGRESS_TOTAL, 0)
                        val item = info.progress.getString(WebDavSyncWorker.PROGRESS_ITEM).orEmpty()
                        val percent = if (total > 0) done * 100 / total else 0
                        showStatus(
                            getString(R.string.webdav_sync_syncing),
                            when {
                                phase == WebDavSyncWorker.PHASE_RIME ->
                                    getString(R.string.webdav_sync_rime_sync)
                                item.isBlank() -> ""
                                else -> getString(R.string.webdav_sync_progress, done, total, item)
                            },
                            OperationStatusView.State.WORKING,
                            if (total > 0) percent else null
                        )
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        manualRequestId = null
                        setBusy(false)
                        val uploaded = info.outputData.getInt(WebDavSyncWorker.OUT_UPLOADED, 0)
                        val downloaded = info.outputData.getInt(WebDavSyncWorker.OUT_DOWNLOADED, 0)
                        val conflicts = info.outputData.getInt(WebDavSyncWorker.OUT_CONFLICTS, 0)
                        val empty = info.outputData.getBoolean(WebDavSyncWorker.OUT_EMPTY, false)
                        val details = if (conflicts > 0) {
                            getString(R.string.webdav_sync_conflicts, conflicts)
                        } else {
                            ""
                        }
                        val unchanged = info.outputData.getInt(WebDavSyncWorker.OUT_UNCHANGED, 0)
                        showStatus(
                            when {
                                empty && unchanged > 0 ->
                                    getString(R.string.webdav_sync_nothing_unchanged, unchanged)
                                empty -> getString(R.string.webdav_sync_nothing)
                                else -> getString(R.string.webdav_sync_done, uploaded, downloaded)
                            },
                            details,
                            OperationStatusView.State.SUCCESS
                        )
                        updateLocalInfo()
                    }

                    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                        manualRequestId = null
                        setBusy(false)
                        val error = info.outputData.getString(WebDavSyncWorker.OUT_ERROR).orEmpty()
                        val failed = info.outputData.getInt(WebDavSyncWorker.OUT_FAILED, 0)
                        val uploaded = info.outputData.getInt(WebDavSyncWorker.OUT_UPLOADED, 0)
                        val downloaded = info.outputData.getInt(WebDavSyncWorker.OUT_DOWNLOADED, 0)
                        showStatus(
                            if (failed > 0) getString(R.string.webdav_history_counts, uploaded, downloaded,
                                info.outputData.getInt(WebDavSyncWorker.OUT_CONFLICTS, 0), failed)
                            else getString(R.string.webdav_notify_failed_title),
                            error,
                            OperationStatusView.State.ERROR
                        )
                        updateLocalInfo()
                    }
                }
            }
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        saveButton.isEnabled = !value
        clearButton.isEnabled = !value
        testButton.isEnabled = !value
        syncButton.isEnabled = !value
        layoutButton.isEnabled = !value
        scheduleButton.isEnabled = !value
        serverField.isEnabled = !value
        protocolField.isEnabled = !value
        portField.isEnabled = !value
        remoteDirField.isEnabled = !value
        usernameField.isEnabled = !value
        passwordField.isEnabled = !value
    }

    private fun updateLocalInfo() {
        val config = savedConfig
        localInfoJob?.cancel()
        localInfoJob = lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                WebDavRimeSync.withCurrentTarget { target ->
                    target.root.absolutePath to snapshotSummary(target, config)
                }
            }
            directoryPath.text = info?.first ?: getString(R.string.webdav_sync_directory_unavailable)
            localInfo.text = info?.second.orEmpty()
        }
    }

    private fun snapshotSummary(target: WebDavRimeSync.Target, config: WebDavConfig?): String = try {
        val count = RimeUserDictionaryFiles.syncSnapshots(target.root).size
        val history = config?.let {
            WebDavSyncStateStore(WebDavSyncStateStore.fileForTarget(filesDir, it, target)).load()
        }
        buildList {
            add(getString(R.string.webdav_local_snapshot_count, count))
            if (history?.pendingMerge == true) add(getString(R.string.webdav_history_pending))
            history?.lastManual?.let { add(formatRun(R.string.webdav_history_manual, it)) }
            history?.lastScheduled?.let { add(formatRun(R.string.webdav_history_scheduled, it)) }
        }.joinToString("\n")
    } catch (_: java.io.IOException) {
        getString(R.string.webdav_target_loading_failed)
    }

    private fun formatRun(label: Int, run: WebDavRun): String {
        val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(run.finishedAt))
        val result = when {
            !run.completed -> R.string.webdav_history_failure
            run.failed == 0 -> R.string.webdav_history_success
            run.uploaded + run.downloaded > 0 -> R.string.webdav_history_partial
            else -> R.string.webdav_history_failure
        }
        val title = "${getString(label)} $time · ${getString(result)}"
        if (!run.completed) return title
        val counts = getString(R.string.webdav_history_counts, run.uploaded, run.downloaded, run.conflicts, run.failed)
        return "$title\n$counts"
    }

    private fun describe(e: Exception): String =
        e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName

    private fun showStatus(
        title: CharSequence,
        message: CharSequence,
        state: OperationStatusView.State,
        percent: Int? = null
    ) {
        status.visibility = View.VISIBLE
        status.show(title, message, state, percent)
    }

    private fun saveDraft(): WebDavConfig? {
        val config = collectConfig() ?: return null
        val previous = savedConfig
        val candidate = WebDavAddress.fromUrl(config.baseUrl)
        val oldAddress = previous?.let { WebDavAddress.fromUrl(it.baseUrl) }
        val sameBase = candidate != null && oldAddress != null && candidate.scheme == oldAddress.scheme &&
            candidate.host.equals(oldAddress.host, ignoreCase = true) && candidate.port == oldAddress.port &&
            candidate.basePath == oldAddress.basePath
        val effective = if (previous != null && oldAddress != null) config.copy(
            baseUrl = if (sameBase) previous.baseUrl else config.baseUrl,
            remoteDir = if (previous.normalizedRemoteDir == config.remoteDir) previous.remoteDir else config.remoteDir
        ) else config
        if (previous != effective) {
            try {
                preferences.save(effective)
            } catch (e: Exception) {
                showStatus(getString(R.string.save_failed), describe(e), OperationStatusView.State.ERROR)
                return null
            }
        }
        WebDavSyncScheduler.ensureScheduled(applicationContext)
        render(effective)
        updateScheduleSummary()
        updateLocalInfo()
        return effective
    }

    private fun confirmClear() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.webdav_clear_connection)
            .setMessage(R.string.webdav_clear_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.webdav_clear_connection) { _, _ ->
                preferences.clearConnection()
                manualRequestId = null
                WebDavSyncScheduler.cancelSync(this)
                render(null)
                updateScheduleSummary()
                updateLocalInfo()
                showStatus(getString(R.string.webdav_server_cleared), "", OperationStatusView.State.SUCCESS)
            }.show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
