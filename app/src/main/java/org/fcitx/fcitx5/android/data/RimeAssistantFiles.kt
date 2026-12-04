/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.utils.FileUtil
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/** A bounded, detached configuration workspace. No method here writes to a live profile. */
internal object RimeAssistantFiles {
    const val MAX_FILE_BYTES = 256 * 1024
    const val MAX_TOTAL_BYTES = 2 * 1024 * 1024
    const val MAX_FILES = 128
    const val MAX_WRITES = 16
    const val DIRECTORY = "rime-assistant"
    private val reserved = setOf("user.yaml", "installation.yaml", "shared_data_version.yaml")

    @Serializable data class Target(val profile: String, val path: String)
    data class Document(val content: String, val sha256: String, val bytes: Int)
    data class Snapshot(val target: Target, val files: Map<String, Document>) {
        val expected get() = files.mapValues { it.value.sha256 }
        val fingerprint: String get() = digest(buildString {
            append(target.profile).append('\u0000').append(target.path).append('\u0000')
            files.toSortedMap().forEach { (name, document) ->
                append(name).append('\u0000').append(document.sha256).append('\n')
            }
        }.toByteArray(Charsets.UTF_8))
    }
    @Serializable data class Plan(
        val target: Target,
        val expected: Map<String, String?>,
        val payloadHashes: Map<String, String>,
    )

    /** Only root-level configuration YAML, never dictionaries, metadata or executable files. */
    fun allowed(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return name.isNotEmpty() && name.toByteArray(Charsets.UTF_8).size <= 240 &&
            name.first() != '.' && name.none { it.isISOControl() || it in "/\\:\u0000" } &&
            name == name.trim() && lower.endsWith(".yaml") && !lower.endsWith(".dict.yaml") &&
            lower !in reserved && ".userdb" !in lower
    }

    private fun child(root: File, name: String): File {
        require(allowed(name)) { "Unsupported Rime configuration: $name" }
        return WanxiangPayload.child(root.canonicalFile, name).also {
            require(it.canonicalFile.parentFile == root.canonicalFile) { "Configuration path leaves the current profile" }
        }
    }

    private fun names(root: File): Set<String> {
        require(root.isDirectory && root.canRead()) { "Cannot read the current Rime directory" }
        val entries = requireNotNull(root.listFiles()) { "Cannot list the current Rime directory" }
        val names = entries.filter { allowed(it.name) }.mapNotNull { entry ->
            val safe = child(root, entry.name)
            if (safe.isDirectory) null else {
                require(safe.isFile) { "Configuration is not a regular file: ${entry.name}" }
                entry.name
            }
        }.toSet()
        require(names.size <= MAX_FILES) { "Too many Rime configuration files (maximum $MAX_FILES)" }
        return names
    }

    private fun read(file: File): Document {
        require(file.isFile && file.length() <= MAX_FILE_BYTES) { "Rime configuration exceeds 256 KiB: ${file.name}" }
        val bytes = ByteArrayOutputStream()
        file.inputStream().use { input ->
            val chunk = ByteArray(8192)
            while (true) {
                val count = input.read(chunk)
                if (count < 0) break
                require(count <= MAX_FILE_BYTES - bytes.size()) { "Rime configuration exceeds 256 KiB: ${file.name}" }
                bytes.write(chunk, 0, count)
            }
        }
        val data = bytes.toByteArray()
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString()
        require('\u0000' !in text) { "Configuration contains binary data: ${file.name}" }
        return Document(text, digest(data), data.size)
    }

    fun capture(target: Target): Snapshot {
        require(RimeDataDirectoryState.isValidName(target.profile))
        val root = File(target.path)
        require(root.canonicalPath == target.path) { "Rime configuration target is not canonical" }
        val files = linkedMapOf<String, Document>()
        var bytes = 0
        names(root).sorted().forEach { name ->
            val document = read(child(root, name))
            require(document.bytes <= MAX_TOTAL_BYTES - bytes) { "Rime configurations exceed 2 MiB in total" }
            bytes += document.bytes
            files[name] = document
        }
        return Snapshot(target, files).also { verify(root, it.expected) }
    }

    /** Compare the inventory too: a newly created include must invalidate the old proposal. */
    fun verify(root: File, expected: Map<String, String?>) {
        require(expected.size <= MAX_FILES + MAX_WRITES && expected.keys.all(::allowed))
        require(expected.values.all { it == null || it.matches(Regex("[0-9a-f]{64}")) })
        if (names(root) != expected.filterValues { it != null }.keys) {
            throw WanxiangEditConflict("Rime configuration files changed. Reload the assistant.")
        }
        var bytes = 0
        expected.forEach { (name, hash) ->
            val file = child(root, name)
            val actual = if (file.exists()) read(file) else null
            if (actual?.sha256 != hash) throw WanxiangEditConflict("Rime configuration changed: $name")
            bytes += actual?.bytes ?: 0
            require(bytes <= MAX_TOTAL_BYTES) { "Rime configurations exceed 2 MiB in total" }
        }
    }

    fun validateChanges(snapshot: Snapshot, changes: Map<String, String>) {
        require(changes.size in 1..MAX_WRITES && changes.keys.all(::allowed)) { "Invalid Rime file operations" }
        var bytes = 0
        val yaml = WanxiangYaml()
        changes.forEach { (name, content) ->
            val size = content.toByteArray(Charsets.UTF_8).size
            require(size <= MAX_FILE_BYTES && size <= MAX_TOTAL_BYTES - bytes && '\u0000' !in content) {
                "Rime proposal exceeds the file size limit: $name"
            }
            bytes += size
            yaml.document(content)
            require(snapshot.files[name]?.content != content) { "Rime proposal does not change $name" }
        }
        val resulting = snapshot.files.filterKeys { it !in changes }.values.sumOf { it.bytes } + bytes
        require(resulting <= MAX_TOTAL_BYTES && (snapshot.files.keys + changes.keys).size <= MAX_FILES) {
            "Rime proposal exceeds the workspace limit"
        }
    }

    /** Call only after explicit user confirmation. The live profile stays untouched. */
    fun stage(root: File, snapshot: Snapshot, changes: Map<String, String>): UUID {
        validateChanges(snapshot, changes)
        verify(File(snapshot.target.path), snapshot.expected)
        val id = UUID.randomUUID()
        val job = WanxiangPayload.child(root.canonicalFile, id.toString())
        check(job.mkdirs())
        try {
            val hashes = changes.mapValues { (name, content) ->
                FileUtil.writeAtomically(WanxiangPayload.child(job, "payload/$name"), content)
                digest(content.toByteArray(Charsets.UTF_8))
            }
            val expected: Map<String, String?> = snapshot.expected + changes.keys.filter { it !in snapshot.files }.associateWith { null }
            FileUtil.writeAtomically(WanxiangPayload.child(job, "plan.json"), Json.encodeToString(Plan(snapshot.target, expected, hashes)))
            return id
        } catch (error: Throwable) {
            FileUtil.removeFile(job).exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
    }

    fun readPlan(job: File): Plan {
        val file = WanxiangPayload.child(job, "plan.json")
        require(file.isFile && file.length() <= 256 * 1024) { "Invalid Rime assistant save plan" }
        return Json.decodeFromString<Plan>(file.readText())
    }

    /** Revalidate staged bytes, destinations and all source hashes on the native owner. */
    fun validatedPayload(job: File, user: File, plan: Plan): File {
        require(user.canonicalPath == plan.target.path)
        verify(user, plan.expected)
        require(plan.payloadHashes.size in 1..MAX_WRITES && plan.payloadHashes.keys.all(::allowed))
        require(plan.payloadHashes.keys.all { it in plan.expected })
        val payload = WanxiangPayload.child(job, "payload")
        require(payload.isDirectory)
        val entries = requireNotNull(payload.listFiles())
        require(entries.map { it.name }.toSet() == plan.payloadHashes.keys && entries.size == plan.payloadHashes.size)
        var bytes = 0
        val yaml = WanxiangYaml()
        val changes = linkedMapOf<String, String>()
        plan.payloadHashes.forEach { (name, hash) ->
            val document = read(child(payload, name))
            require(document.sha256 == hash) { "Rime assistant staged file changed: $name" }
            bytes += document.bytes
            require(bytes <= MAX_TOTAL_BYTES)
            yaml.document(document.content)
            changes[name] = document.content
            child(user, name) // Reject links and directory conflicts before stopping the engine.
            require(!File(user, name).exists() || File(user, name).isFile)
        }
        // The owner checks the resulting inventory and size as well as the staged batch.
        // A forged private plan must not bypass the same limits enforced before preview.
        val current = capture(plan.target)
        require(current.expected == plan.expected.filterValues { it != null })
        validateChanges(current, changes)
        return payload
    }

    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }
}
