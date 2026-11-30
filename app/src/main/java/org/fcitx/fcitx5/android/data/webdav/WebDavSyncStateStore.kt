/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import org.fcitx.fcitx5.android.utils.FileUtil

@Serializable
data class WebDavSyncState(
    val version: Int = 1,
    val files: Map<String, SyncRecord> = emptyMap()
)

/** Persists what was synced last time, so the next run can tell "changed here" from "changed there". */
class WebDavSyncStateStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): Map<String, SyncRecord> = runCatching {
        val text = file.readText()
        json.decodeFromString(WebDavSyncState.serializer(), text).files
    }.getOrDefault(emptyMap())

    fun save(files: Map<String, SyncRecord>) {
        val text = json.encodeToString(WebDavSyncState.serializer(), WebDavSyncState(files = files))
        val parent = file.absoluteFile.parentFile
        FileUtil.writeAtomically(file, parent) { output ->
            output.write(text.toByteArray(StandardCharsets.UTF_8))
        }
    }

    companion object {
        /** Keep merge history separate for each WebDAV collection and account. */
        fun fileForTarget(directory: File, config: WebDavConfig): File {
            val identity = listOf(
                config.normalizedBaseUrl,
                config.normalizedRemoteDir,
                config.username.trim()
            ).joinToString("\u0000")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(identity.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            return File(directory, "webdav-sync-state-$digest.json")
        }
    }
}
