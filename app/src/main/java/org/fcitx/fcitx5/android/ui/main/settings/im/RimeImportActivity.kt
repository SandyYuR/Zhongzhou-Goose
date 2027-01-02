/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.im

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar as Toolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.data.RimeSchemeAddition
import org.fcitx.fcitx5.android.ui.main.ShareReceiveDirectoryPicker
import org.fcitx.fcitx5.android.ui.common.SettingsUiActivity
import org.fcitx.fcitx5.android.ui.common.OperationStatusView
import org.fcitx.fcitx5.android.ui.common.OperationStatusView.State
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorUi
import org.fcitx.fcitx5.android.utils.ExternalRimeStorage
import org.fcitx.fcitx5.android.utils.FilePathGuard
import org.fcitx.fcitx5.android.utils.settingsColor
import org.fcitx.fcitx5.android.utils.singleTopLevelDirectory
import splitties.dimensions.dp
import java.io.File
import java.util.zip.ZipFile

/** Import an entire profile or add missing scheme resources to the active profile. */
class RimeImportActivity : SettingsUiActivity() {
    private val connection by lazy { FcitxDaemon.connect(javaClass.name) }
    private lateinit var status: OperationStatusView
    private var statusTitle = ""
    private var statusDetails = ""
    private var statusState = State.IDLE
    private lateinit var choose: MaterialButton
    private var pendingArchivePath: String? = null
    private var pendingDestinationPath: String? = null
    private var pendingFallbackMessage: String? = null
    private var pendingSelectionStep: String? = null
    private var canAddSchemes = false
    private val appDirectoryPicker by lazy { ShareReceiveDirectoryPicker(this) }

    private val zipPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyArchiveAndChooseDestination(uri)
    }

    private val destinationPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val archive = pendingArchiveFile()
        if (archive == null) {
            pendingArchivePath = null
            pendingDestinationPath = null
            pendingSelectionStep = null
            choose.isEnabled = true
            showStatus(R.string.direct_rime_archive_missing, State.ERROR)
            return@registerForActivityResult
        }
        if (uri == null) {
            cancelPendingImport()
            return@registerForActivityResult
        }
        val destination = resolveDestination(uri)
        if (destination == null) {
            failPendingImport(getString(R.string.addon_dir_profile_external_dir_invalid))
            return@registerForActivityResult
        }
        pendingSelectionStep = null
        requestStorageAccess(destination)
    }

    private val allFilesAccessLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (hasExternalStorageAccess()) {
            pendingDestinationPath?.let { importPendingArchive(it) }
                ?: failPendingImport(getString(R.string.addon_dir_profile_external_dir_invalid))
        } else {
            offerAppDirectoryFallback(getString(R.string.addon_dir_profile_all_files_permission_required))
        }
    }

    private val legacyStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingDestinationPath?.let { importPendingArchive(it) }
                ?: failPendingImport(getString(R.string.addon_dir_profile_external_dir_invalid))
        }
        else offerAppDirectoryFallback(getString(R.string.addon_dir_profile_storage_permission_required))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingArchivePath = savedInstanceState?.getString(STATE_PENDING_ARCHIVE)
            ?.takeIf(::isPendingArchive)
        pendingDestinationPath = if (pendingArchivePath != null) {
            savedInstanceState?.getString(STATE_PENDING_DESTINATION)
        } else null
        pendingSelectionStep = if (pendingArchivePath != null) {
            savedInstanceState?.getString(STATE_PENDING_SELECTION_STEP)
        } else null
        canAddSchemes = savedInstanceState?.getBoolean(STATE_CAN_ADD) == true
        pendingFallbackMessage = if (pendingArchivePath != null) {
            savedInstanceState?.getString(STATE_PENDING_FALLBACK)
        } else null
        connection
        val padding = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val toolbar = Toolbar(this).apply {
            id = R.id.toolbar
            setTitle(R.string.direct_rime_import)
            setNavigationIcon(R.drawable.ic_baseline_arrow_back_24)
            setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description)
            setNavigationOnClickListener { finish() }
        }
        root.addView(toolbar)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        content.addView(TextView(this).apply {
            setText(R.string.rime_scheme_zip_description)
            textSize = 16f
        })
        choose = MaterialButton(this).apply {
            setText(R.string.direct_rime_choose_zip)
            isEnabled = pendingArchivePath == null
            setOnClickListener {
                zipPicker.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
            }
        }
        content.addView(choose)
        status = OperationStatusView(this).apply {
            show(getString(R.string.direct_rime_choose_zip))
        }
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = padding / 2
            bottomMargin = padding
        })
        savedInstanceState?.getString("ui_status_title")?.let { title ->
            statusTitle = title
            statusDetails = savedInstanceState.getString("ui_status_details").orEmpty()
            statusState = if (savedInstanceState.getBoolean("ui_status_error")) State.ERROR else State.IDLE
            status.show(statusTitle, statusDetails, statusState)
        }
        content.addView(TextInputLayout(this).apply {
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            hint = getString(R.string.direct_rime_test_input)
            addView(TextInputEditText(context).apply {
                id = R.id.direct_rime_test_editor
                minLines = 3
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            }, LinearLayout.LayoutParams(-1, -2))
        })
        root.addView(ScrollView(this).apply { addView(content) })
        setContentView(root)
        setSupportActionBar(toolbar)
        when {
            pendingFallbackMessage != null -> offerAppDirectoryFallback(pendingFallbackMessage!!)
            pendingSelectionStep == STEP_DESTINATION_CHOICE -> showDestinationChoice()
            pendingSelectionStep == STEP_ADD_PREVIEW -> previewAddition()
            pendingSelectionStep == STEP_APP_DIRECTORY -> chooseAppDirectory()
        }
    }

    private fun copyArchiveAndChooseDestination(uri: Uri) {
        choose.isEnabled = false
        showStatus(R.string.direct_rime_reading_archive, State.WORKING)
        lifecycleScope.launch {
            var archive: File? = null
            try {
                val folder = File(cacheDir, "rime-import").apply {
                    check(isDirectory || mkdirs()) { "无法创建临时目录" }
                }
                val copiedArchive = File.createTempFile("profile-", ".zip", folder)
                archive = copiedArchive
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        copiedArchive.outputStream().use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var bytes = 0L
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                bytes += count
                                require(bytes <= RimeSchemeAddition.MAX_ARCHIVE_BYTES) {
                                    getString(R.string.direct_rime_archive_too_large)
                                }
                                output.write(buffer, 0, count)
                            }
                        }
                    } ?: error("无法读取所选 ZIP")
                }
                showStatus(R.string.direct_rime_validating_archive, State.WORKING)
                val contents = withContext(Dispatchers.IO) { validateRimeArchive(copiedArchive) }
                pendingArchivePath = copiedArchive.absolutePath
                canAddSchemes = contents.schemas
                if (contents.profile) showDestinationChoice() else previewAddition()
            } catch (e: kotlinx.coroutines.CancellationException) {
                archive?.delete()
                throw e
            } catch (e: Exception) {
                archive?.delete()
                pendingArchivePath = null
                pendingDestinationPath = null
                pendingSelectionStep = null
                pendingFallbackMessage = null
                choose.isEnabled = true
                showStatus(R.string.ui_operation_failed, State.ERROR,
                    getString(R.string.direct_rime_import_failed, e.message.orEmpty()))
            }
        }
    }

    /**
     * Accept the same layouts the extractor accepts: the profile directly at the archive root or,
     * when a packer stored the whole folder, inside one wrapper directory. The rule lives in
     * [singleTopLevelDirectory] so this early check never disagrees with the extraction.
     */
    private fun validateRimeArchive(archive: File): ArchiveContents {
        val contents = runCatching {
            ZipFile(archive).use { zip ->
                require(zip.size() <= 20_000)
                val entries = zip.entries()
                val topLevel = HashSet<String>()
                var hasRootFile = false
                val rootConfigs = HashSet<String>()
                val schemaRoots = HashSet<String>()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val segments = entry.name.split('/').filter { it.isNotEmpty() && it != "." }
                    val safeRootPath = !entry.name.startsWith('/') && '\\' !in entry.name &&
                        '\u0000' !in entry.name && segments.none { it == ".." || ':' in it }
                    require(safeRootPath && segments.isNotEmpty())
                    topLevel += segments.first()
                    if (!entry.isDirectory) {
                        if (segments.size == 1) hasRootFile = true
                        if (segments.last() in setOf("default.yaml", "default.custom.yaml")) {
                            rootConfigs += segments.dropLast(1).joinToString("/")
                        }
                        if (RimeSchemeAddition.isSchema(segments.last())) {
                            schemaRoots += segments.dropLast(1).joinToString("/")
                        }
                    }
                }
                val root = singleTopLevelDirectory(topLevel, hasRootFile).orEmpty()
                ArchiveContents(root in rootConfigs, root in schemaRoots)
            }
        }.getOrNull()
        require(contents != null && (contents.profile || contents.schemas)) { getString(R.string.rime_scheme_zip_required) }
        return contents
    }

    private fun showDestinationChoice() {
        pendingSelectionStep = STEP_DESTINATION_CHOICE
        showStatus(R.string.direct_rime_choose_destination)
        val destinations = buildList {
            add(getString(R.string.direct_rime_app_directory))
            add(getString(R.string.direct_rime_external_directory))
            if (canAddSchemes) add(getString(R.string.rime_scheme_zip_add))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.direct_rime_choose_destination)
            .setItems(destinations.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        pendingSelectionStep = STEP_APP_DIRECTORY
                        chooseAppDirectory()
                    }
                    1 -> {
                        pendingSelectionStep = STEP_EXTERNAL_PICKER
                        destinationPicker.launch(null)
                    }
                    2 -> previewAddition()
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ -> cancelPendingImport() }
            .setOnCancelListener { cancelPendingImport() }
            .show()
    }

    private fun previewAddition() {
        val archive = pendingArchiveFile() ?: return failPendingImport(getString(R.string.direct_rime_archive_missing))
        pendingSelectionStep = STEP_ADD_PREVIEW
        showStatus(R.string.direct_rime_validating_archive, State.WORKING)
        lifecycleScope.launch {
            try {
                val (target, plan) = FcitxDaemon.controlPlaneLease().use {
                    val workspace = connection.runOnReady { getAddonSubConfig("rime", "scheme-import-target") }
                    val target = workspace["Target"]
                    val plan = runInterruptible(Dispatchers.IO) {
                        RimeSchemeAddition.preview(FilePathGuard.resolveWritePath(archive, cacheDir),
                            File(target["Path"].value), File(workspace["Shared"].value))
                    }
                    target to plan
                }
                showAdditionPlan(archive, target, plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failPendingImport(getString(R.string.direct_rime_import_failed, e.message.orEmpty()))
            }
        }
    }

    private fun showAdditionPlan(archive: File, target: RawConfig, plan: RimeSchemeAddition.Plan) {
        val path = target["Path"].value
        if (!plan.hasNewSchema) {
            cancelPendingImport()
            showStatus(R.string.rime_scheme_zip_nothing, State.IDLE, path)
            return
        }
        showStatus(R.string.rime_scheme_zip_add, State.IDLE, path)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.rime_scheme_zip_add)
            .setView(schemeAdditionPreview(target, plan))
            .setPositiveButton(R.string.rime_scheme_zip_confirm) { _, _ ->
                val request = RawConfig(arrayOf(target, RawConfig("Archive", archive.absolutePath),
                    RawConfig("Signature", plan.signature)))
                importArchive(archive, path, null, request)
            }
            .setNegativeButton(android.R.string.cancel) { _, _ -> cancelPendingImport() }
            .setOnCancelListener { cancelPendingImport() }
            .show()
    }

    private fun chooseAppDirectory() {
        pendingSelectionStep = STEP_APP_DIRECTORY
        lifecycleScope.launch {
            try {
                val relativePath = appDirectoryPicker.chooseTargetDirectory(
                    appDirectoryPicker.lastDirectoryOr("shared")
                )
                if (relativePath == null) {
                    cancelPendingImport()
                    return@launch
                }
                val directory = appDirectoryPicker.resolveDirectory(relativePath)
                pendingSelectionStep = null
                importPendingArchive(directory.absolutePath, relativePath)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failPendingImport(getString(R.string.direct_rime_import_failed, e.message.orEmpty()))
            }
        }
    }

    private fun requestStorageAccess(destination: String) {
        pendingDestinationPath = destination
        pendingSelectionStep = STEP_EXTERNAL_PERMISSION
        when (ExternalRimeStorage.accessForSdk(Build.VERSION.SDK_INT)) {
            ExternalRimeStorage.Access.LegacyPermission -> {
                if (hasExternalStorageAccess()) importPendingArchive(destination)
                else legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            ExternalRimeStorage.Access.Unsupported ->
                offerAppDirectoryFallback(getString(R.string.addon_dir_profile_android10_unsupported))
            ExternalRimeStorage.Access.AllFilesPermission -> {
                if (hasExternalStorageAccess()) importPendingArchive(destination)
                else requestAllFilesAccess()
            }
        }
    }

    private fun offerAppDirectoryFallback(message: String) {
        pendingFallbackMessage = message
        pendingSelectionStep = STEP_APP_FALLBACK
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.direct_rime_choose_destination)
            .setMessage(message)
            .setPositiveButton(R.string.direct_rime_choose_app_directory) { _, _ ->
                pendingFallbackMessage = null
                pendingSelectionStep = STEP_APP_DIRECTORY
                chooseAppDirectory()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                pendingFallbackMessage = null
                cancelPendingImport()
            }
            .setOnCancelListener {
                pendingFallbackMessage = null
                cancelPendingImport()
            }
            .show()
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            failPendingImport(getString(R.string.addon_dir_profile_all_files_permission_required))
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName")
        )
        try {
            allFilesAccessLauncher.launch(intent)
        } catch (_: Exception) {
            try {
                allFilesAccessLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (e: Exception) {
                offerAppDirectoryFallback(e.message ?: getString(R.string.addon_dir_profile_all_files_permission_required))
            }
        }
    }

    private fun hasExternalStorageAccess(): Boolean = when (ExternalRimeStorage.accessForSdk(Build.VERSION.SDK_INT)) {
        ExternalRimeStorage.Access.LegacyPermission -> ContextCompat.checkSelfPermission(
            this, Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        ExternalRimeStorage.Access.Unsupported -> false
        ExternalRimeStorage.Access.AllFilesPermission ->
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }

    private fun resolveDestination(uri: Uri): String? = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(uri)
        ExternalRimeStorage.absolutePath(
            uri.authority,
            documentId,
            Environment.getExternalStorageDirectory().absolutePath
        )?.let { File(it).canonicalPath }
    }.getOrNull()

    private fun isPendingArchive(path: String): Boolean = runCatching {
        val file = File(path)
        file.isFile && file.canonicalFile.parentFile == File(cacheDir, "rime-import").canonicalFile
    }.getOrDefault(false)

    private fun pendingArchiveFile(): File? = pendingArchivePath?.takeIf(::isPendingArchive)?.let(::File)

    private fun importPendingArchive(destination: String?, appRelativePath: String? = null) {
        val archive = pendingArchiveFile()
        if (archive == null) {
            pendingArchivePath = null
            pendingDestinationPath = null
            pendingSelectionStep = null
            choose.isEnabled = true
            showStatus(R.string.direct_rime_archive_missing, State.ERROR)
            return
        }
        importArchive(archive, destination.orEmpty(), appRelativePath)
    }

    private fun importArchive(archive: File, destination: String, appRelativePath: String?, addition: RawConfig? = null) {
        pendingArchivePath = null
        pendingDestinationPath = null
        pendingFallbackMessage = null
        pendingSelectionStep = null
        val target = getString(R.string.ui_import_destination,
            destination.ifBlank { appRelativePath ?: getString(R.string.direct_rime_app_directory) })
        showStatus(R.string.direct_rime_importing, State.WORKING, target)
        lifecycleScope.launch {
            try {
                connection.runOnReady {
                    if (addition != null) setAddonSubConfig("rime", "add-schemes", addition)
                    else setAddonSubConfig(
                        "rime",
                        "import-profile",
                        RawConfig(arrayOf(
                            RawConfig("Archive", archive.absolutePath),
                            RawConfig("Destination", destination)
                        ))
                    )
                }
                appRelativePath?.let(appDirectoryPicker::rememberDirectory)
                showStatus(if (addition == null) R.string.direct_rime_imported else R.string.rime_scheme_zip_added,
                    State.SUCCESS, target)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                showStatus(R.string.ui_operation_failed, State.ERROR,
                    getString(R.string.direct_rime_import_failed, e.message.orEmpty()) + "\n" + target)
            } finally {
                archive.delete()
                choose.isEnabled = true
            }
        }
    }

    private fun cancelPendingImport() {
        pendingArchiveFile()?.delete()
        pendingArchivePath = null
        pendingDestinationPath = null
        pendingFallbackMessage = null
        pendingSelectionStep = null
        choose.isEnabled = true
        showStatus(R.string.direct_rime_import_cancelled)
    }

    private fun failPendingImport(message: String) {
        cancelPendingImport()
        showStatus(R.string.ui_operation_failed, State.ERROR, message)
    }

    private fun showStatus(title: Int, state: State = State.IDLE, details: String = "") {
        statusTitle = getString(title)
        statusDetails = details
        statusState = state
        status.show(statusTitle, statusDetails, state)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        // An interrupted operation must not be restored as a permanently spinning UI.
        if (statusState != State.WORKING && statusTitle.isNotEmpty()) {
            outState.putString("ui_status_title", statusTitle)
            outState.putString("ui_status_details", statusDetails)
            outState.putBoolean("ui_status_error", statusState == State.ERROR)
        }
        outState.putString(STATE_PENDING_ARCHIVE, pendingArchivePath)
        outState.putString(STATE_PENDING_DESTINATION, pendingDestinationPath)
        outState.putString(STATE_PENDING_FALLBACK, pendingFallbackMessage)
        outState.putString(STATE_PENDING_SELECTION_STEP, pendingSelectionStep)
        outState.putBoolean(STATE_CAN_ADD, canAddSchemes)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (isFinishing) pendingArchiveFile()?.delete()
        super.onDestroy()
        FcitxDaemon.disconnect(javaClass.name)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private companion object {
        const val STATE_PENDING_ARCHIVE = "pending_rime_import_archive"
        const val STATE_PENDING_DESTINATION = "pending_rime_import_destination"
        const val STATE_PENDING_FALLBACK = "pending_rime_import_fallback"
        const val STATE_PENDING_SELECTION_STEP = "pending_rime_import_selection_step"
        const val STEP_DESTINATION_CHOICE = "destination_choice"
        const val STEP_APP_DIRECTORY = "app_directory"
        const val STEP_APP_FALLBACK = "app_fallback"
        const val STEP_EXTERNAL_PICKER = "external_picker"
        const val STEP_EXTERNAL_PERMISSION = "external_permission"
        const val STATE_CAN_ADD = "rime_import_has_schemas"
        const val STEP_ADD_PREVIEW = "scheme_addition_preview"
    }
}

/** The confirmation stays open while a group displays its paths, with only visible rows inflated. */
internal fun Context.schemeAdditionPreview(target: RawConfig, plan: RimeSchemeAddition.Plan): ScrollView {
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(12), dp(24), dp(8))
    }
    fun note(value: String) {
        content.addView(TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(context.settingsColor(com.google.android.material.R.attr.colorOnSurface))
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }
    fun group(label: Int, paths: List<String>) {
        if (paths.isEmpty()) return
        val title = getString(label, paths.size)
        val button = EditorUi.button(this, label, tonal = true) {
            MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setAdapter(SchemePathAdapter(paths), null)
                .setNegativeButton(R.string.rime_scheme_zip_back, null)
                .show()
        }
        button.text = title
        button.setIconResource(R.drawable.ic_baseline_list_alt_24)
        content.addView(button, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }
    note(target["Profile"].value + "\n" + target["Path"].value)
    note(getString(R.string.rime_scheme_zip_scope))
    group(R.string.rime_scheme_zip_new_files, plan.added)
    group(R.string.rime_scheme_zip_kept_files, plan.kept)
    if (plan.kept.isNotEmpty()) note(getString(R.string.rime_scheme_zip_conflicts))
    group(R.string.rime_scheme_zip_excluded_files, plan.excluded)
    note(getString(R.string.rime_scheme_zip_exclusions))
    return ScrollView(this).apply { addView(content) }
}

private data class ArchiveContents(val profile: Boolean, val schemas: Boolean)

private class SchemePathAdapter(private val paths: List<String>) : BaseAdapter() {
    override fun getCount() = paths.size
    override fun getItem(position: Int) = paths[position]
    override fun getItemId(position: Int) = position.toLong()
    override fun areAllItemsEnabled() = false
    override fun isEnabled(position: Int) = false

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): TextView {
        val row = convertView as? TextView ?: TextView(parent.context).apply {
            textSize = 14f
            setTextColor(context.settingsColor(com.google.android.material.R.attr.colorOnSurface))
            setPadding(context.dp(24), context.dp(8), context.dp(24), context.dp(8))
        }
        row.text = getItem(position)
        return row
    }
}
