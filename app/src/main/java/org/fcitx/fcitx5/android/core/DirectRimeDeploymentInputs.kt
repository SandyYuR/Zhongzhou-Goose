/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.core

import org.fcitx.fcitx5.android.data.RimeProfileRestorePlan
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.clipboardsync.network.HashUtils
import org.fcitx.fcitx5.android.utils.FileUtil
import timber.log.Timber
import java.io.File
import java.security.MessageDigest

/** Rime uses whole-second source mtimes. Check configuration content at explicit deployment,
 * outside the input path. Only a successful deployment advances the profile's checkpoint. */
internal class DirectRimeDeploymentInputs(private val directory: File) {
    @Serializable
    internal data class Source(val seconds: Long, val digest: String)

    internal class Check internal constructor(
        private val user: File,
        private val shared: File,
        private val record: File,
        private val sources: Map<String, Source>,
        private val previous: Map<String, Source>?,
    ) {
        val needsRecheck = previous == null || previous.keys.any { it !in sources } || sources.any { (name, value) ->
            val old = previous[name]
            old == null || (value.digest != old.digest && value.seconds <= old.seconds)
        }

        /** Called only with the engine stopped. Keep compiled-only schemes, dictionaries and models. */
        fun invalidateSourceBackedConfigs() {
            if (!needsRecheck) return
            val build = File(user, "build")
            if (!build.exists()) return
            require(build.canonicalFile == build && !RimeProfileRestorePlan.overlap(build, shared)) { "编译目录与其他数据目录重叠" }
            val files = requireNotNull(build.listFiles()) { "无法读取编译目录" }
            for (file in files) {
                if (!file.name.endsWith(".yaml") || !file.isFile || file.canonicalFile != file) continue
                if (File(user, file.name).isFile || File(shared, file.name).isFile) {
                    check(file.delete()) { "无法刷新编译配置：${file.name}" }
                }
            }
        }

        fun completed() {
            if (sources == previous) return
            runCatching { FileUtil.writeAtomically(record, Json.encodeToString(sources)) }
                .onFailure { Timber.w(it, "Could not remember deployed configuration inputs") }
        }
    }

    fun inspect(userDirectory: File, sharedDirectory: File): Check {
        val user = userDirectory.canonicalFile
        val shared = sharedDirectory.canonicalFile
        val id = MessageDigest.getInstance("SHA-256").digest("${user.path}\u0000${shared.path}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val record = File(directory, id)
        val previous = runCatching { Json.decodeFromString<Map<String, Source>>(record.readText()) }.getOrNull()
        val sources = mutableMapOf<String, Source>()
        for ((prefix, root) in listOf("user" to user, "shared" to shared)) {
            if (!root.isDirectory) continue
            val files = root.walkTopDown().onEnter { dir ->
                dir == root || (dir.canonicalFile == dir && dir.name !in setOf("build", "sync", "dicts") &&
                    !dir.name.startsWith('.') && !dir.name.endsWith(".userdb"))
            }.onFail { _, error -> throw error }
            for (file in files) {
                if (!file.name.endsWith(".yaml") || file.name.endsWith(".dict.yaml") ||
                    file.name in setOf("user.yaml", "installation.yaml") || !file.isFile || file.canonicalFile != file) continue
                val name = "$prefix/${file.relativeTo(root).invariantSeparatorsPath}"
                sources[name] = Source(file.lastModified() / 1000, file.inputStream().use { HashUtils.sha256AndSize(it).second })
            }
        }
        return Check(user, shared, record, sources, previous)
    }
}
