/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.clipboardsync.network.HashUtils
import org.fcitx.fcitx5.android.data.RimeUserDictionaryFiles
import org.fcitx.fcitx5.android.utils.FilePathGuard
import java.io.File

/**
 * Mirrors user dictionary snapshots under the Rime `sync` directory against a WebDAV collection.
 *
 * Conflicts normally use the newer copy. The local device's own dictionary is an exception:
 * a remote change under that ID must match it byte for byte, regardless of timestamps.
 * A missing copy is never interpreted as a deletion.
 */
class WebDavSyncEngine(
    config: WebDavConfig,
    private val localDir: File,
    private val syncId: String,
    private val stateStore: WebDavSyncStateStore,
    private val client: WebDavClient = WebDavClient(config)
) {
    data class Outcome(
        val uploaded: Int,
        val downloaded: Int,
        val conflicts: List<String>,
        val failures: List<String>,
        val unchanged: Int = 0
    ) {
        val total: Int get() = uploaded + downloaded
    }

    suspend fun run(
        onProgress: (done: Int, total: Int, path: String) -> Unit = { _, _, _ -> }
    ): Outcome = withContext(Dispatchers.IO) {
        require(RimeUserDictionaryFiles.validSyncId(syncId)) { "无效的本机同步 ID" }
        check(localDir.isDirectory) { "local sync directory does not exist" }

        // Android may distinguish PC from pc even when another device or its NAS cannot.
        // Include empty device directories before deciding which files to transfer.
        val spellings = sortedMapOf<String, String>(String.CASE_INSENSITIVE_ORDER)
        fun checkSpelling(path: String) {
            val previous = spellings.putIfAbsent(path, path)
            check(previous == null || previous == path) { "同步路径仅大小写不同，请核对同步 ID 或词典名：$previous、$path" }
        }
        checkSpelling(syncId)
        val local = RimeUserDictionaryFiles.syncSnapshots(localDir, ::checkSpelling)
            .associate { file ->
                val path = file.relativeTo(localDir).invariantSeparatorsPath
                checkSpelling(path)
                path to LocalSnapshot(
                    file.length(),
                    file.lastModified(),
                    sha256Of(file)
                )
            }
        val entries = client.listSnapshots(::checkSpelling)
        val remote = entries.associate { entry ->
            checkSpelling(entry.path)
            entry.path to RemoteSnapshot(entry.size, entry.lastModified, entry.etag)
        }
        check(remote.size == entries.size) { "WebDAV 目录返回了重复的用户词典快照" }

        val previousState = stateStore.load()
        val records = previousState.files.filterKeys(RimeUserDictionaryFiles::isSyncSnapshotPath).toMutableMap()
        var pendingMerge = previousState.pendingMerge
        val plan = WebDavSyncPlanner.plan(local, remote, records)
        var unchanged = (local.keys + remote.keys).size - plan.size
        // Rime rewrites snapshots even when their content is unchanged. Refresh only skipped
        // files here, so a failed transfer cannot change its previous comparison baseline.
        val transferring = plan.mapTo(mutableSetOf()) { it.path }
        local.forEach { (path, snapshot) ->
            if (path in transferring) return@forEach
            val record = records[path] ?: return@forEach
            records[path] = record.copy(
                localModified = snapshot.lastModified,
                localSha256 = snapshot.sha256 ?: record.localSha256,
                remoteSize = remote[path]?.size?.takeIf { it >= 0 } ?: record.remoteSize
            )
        }
        var uploaded = 0
        var downloaded = 0
        val conflicts = mutableListOf<String>()
        val failures = mutableListOf<String>()

        fun saveProgress() = stateStore.save(previousState.copy(files = records, pendingMerge = pendingMerge))

        plan.forEachIndexed { index, item ->
            ensureActive()
            val path = item.path
            try {
                val file = resolveLocalPath(path)
                val observed = remote[path]
                val previous = local[path]
                val own = path.substringBefore('/').equals(syncId, ignoreCase = true)
                val verify = item.action == SyncAction.VERIFY || (own && item.action != SyncAction.UPLOAD)
                val remoteHash = if (verify) {
                    check(previous != null) { ID_CONFLICT }
                    client.snapshotHash(path, requireNotNull(observed))
                } else null
                val action = if (remoteHash == null) item.action else compareContent(
                    own, checkNotNull(previous?.sha256) { "无法校验本地快照" }, remoteHash,
                    records[path]?.localSha256, requireNotNull(observed)
                )
                var localHash = previous?.sha256
                val version = when (action) {
                    null -> {
                        checkLocalFile(file, previous)
                        unchanged++
                        requireNotNull(observed)
                    }
                    SyncAction.UPLOAD, SyncAction.CONFLICT_UPLOAD -> {
                        val hash = checkNotNull(previous?.sha256) { "无法校验本地快照" }
                        val written = client.uploadSnapshot(file, path, observed, hash) {
                            checkLocalFile(file, previous)
                            ensureActive()
                        }
                        checkLocalFile(file, previous)
                        uploaded++
                        written
                    }
                    SyncAction.DOWNLOAD, SyncAction.CONFLICT_DOWNLOAD -> {
                        val remoteVersion = requireNotNull(observed)
                        localHash = client.download(path, file, localDir, observed = remoteVersion, expectedHash = remoteHash) {
                            checkLocalFile(file, previous)
                            ensureActive()
                        }
                        pendingMerge = true
                        downloaded++
                        if (remoteVersion.lastModified > 0) file.setLastModified(remoteVersion.lastModified)
                        remoteVersion
                    }
                    SyncAction.VERIFY -> error("Unresolved snapshot comparison")
                }
                if (action == SyncAction.CONFLICT_UPLOAD || action == SyncAction.CONFLICT_DOWNLOAD) {
                    conflicts.add(path)
                }
                records[path] = SyncRecord(
                    localSize = file.length(),
                    localModified = file.lastModified(),
                    remoteEtag = version.etag,
                    remoteModified = version.lastModified,
                    localSha256 = localHash,
                    remoteSize = version.size.takeIf { it >= 0 }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures.add("$path: ${e.message ?: e.javaClass.simpleName}")
            }
            // Don't announce progress or start another file until this version and any
            // outstanding Rime merge are durable. History write failures must abort the run.
            saveProgress()
            onProgress(index + 1, plan.size, path)
        }
        if (plan.isEmpty() && previousState.files != records) saveProgress()
        Outcome(uploaded, downloaded, conflicts, failures, unchanged)
    }

    /** A missing timestamp cannot break a tie. Only a proven one-sided edit can be copied. */
    private fun compareContent(
        own: Boolean,
        localHash: String,
        remoteHash: String,
        baseline: String?,
        observed: RemoteSnapshot
    ): SyncAction? = when {
        localHash == remoteHash -> null
        remoteHash == baseline -> {
            check(isStrongEtag(observed.etag) || observed.lastModified > 0) {
                "服务器未提供可用于安全更新的版本标识或修改时间，已保留两端快照"
            }
            SyncAction.UPLOAD
        }
        // A freshly rewritten local file can win the mtime tie even on the first sync.
        // Never overwrite either side of a same-ID conflict just because it is newer.
        own -> error(ID_CONFLICT)
        localHash == baseline -> SyncAction.DOWNLOAD
        else -> error("两端快照不同且缺少远端修改时间，已保留两端快照")
    }

    private fun checkLocalFile(file: File, previous: LocalSnapshot?) {
        val unchanged = if (previous == null) !file.exists()
            else previous.sha256 != null && previous.sha256 == sha256Of(file)
        check(unchanged) { "本地快照已变化，请重新同步" }
    }

    /** Resolve an item beneath the mirror root, rejecting traversal and symlink escapes. */
    private fun resolveLocalPath(path: String): File {
        require(RimeUserDictionaryFiles.isSyncSnapshotPath(path)) { "Invalid user dictionary snapshot path" }
        return FilePathGuard.resolveWritePath(File(localDir, path), localDir)
    }

    private fun sha256Of(file: File): String? = runCatching {
        file.inputStream().use { HashUtils.sha256AndSize(it).second }
    }.getOrNull()

    private companion object {
        const val ID_CONFLICT = "远端已有同一同步 ID 的不同快照，请为每台设备设置不同的同步 ID"
    }
}
