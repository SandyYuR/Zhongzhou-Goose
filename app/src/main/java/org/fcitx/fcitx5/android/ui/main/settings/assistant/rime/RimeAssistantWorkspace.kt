/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant.rime

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.RimeAssistantFiles
import org.fcitx.fcitx5.android.ui.main.settings.assistant.AssistantProposal
import org.fcitx.fcitx5.android.ui.main.settings.assistant.AssistantSnapshot
import org.fcitx.fcitx5.android.ui.main.settings.assistant.AssistantWorkspace
import java.io.File

/** Every conversation and confirmed proposal remains bound to the page's original profile. */
internal class RimeAssistantWorkspace(
    private val context: Context,
    private val target: RimeAssistantFiles.Target,
    private val currentTarget: suspend () -> RimeAssistantFiles.Target,
    private val save: suspend (RimeAssistantFiles.Snapshot, Map<String, String>) -> Unit,
) : AssistantWorkspace {
    override val kind = "rime"
    @Volatile private var valid = true
    private var baseline: RimeAssistantFiles.Snapshot? = null
    private val readRanges = mutableMapOf<String, MutableList<IntRange>>()

    fun invalidate() { valid = false }

    private suspend fun requireTarget() {
        check(valid && currentTarget() == target) { context.getString(R.string.rime_assistant_stale) }
    }

    override suspend fun capture(): AssistantSnapshot {
        requireTarget()
        val copy = withContext(Dispatchers.IO) { RimeAssistantFiles.capture(target) }
        requireTarget()
        baseline = copy
        readRanges.clear()
        return AssistantSnapshot(
            target = "rime:${target.profile}:${RimeAssistantFiles.digest(target.path.toByteArray())}",
            fingerprint = copy.fingerprint,
            context = buildJsonObject {
                put("profile", target.profile)
                put("canonicalPath", target.path)
                put("files", buildJsonArray {
                    copy.files.forEach { (name, document) -> add(buildJsonObject {
                        put("path", name); put("expectedSha256", document.sha256); put("bytes", document.bytes)
                        put("lines", document.content.lines().size)
                    }) }
                })
                put("limits", buildJsonObject {
                    put("files", RimeAssistantFiles.MAX_FILES); put("fileBytes", RimeAssistantFiles.MAX_FILE_BYTES)
                    put("totalBytes", RimeAssistantFiles.MAX_TOTAL_BYTES); put("writes", RimeAssistantFiles.MAX_WRITES)
                    put("readRequests", MAX_READ_REQUESTS); put("readLines", MAX_READ_LINES); put("readCharacters", MAX_READ_CHARACTERS)
                })
            },
        )
    }

    private fun bound(snapshot: AssistantSnapshot): RimeAssistantFiles.Snapshot {
        val copy = checkNotNull(baseline) { context.getString(R.string.rime_assistant_stale) }
        check(valid && snapshot.fingerprint == copy.fingerprint &&
            snapshot.target == "rime:${target.profile}:${RimeAssistantFiles.digest(target.path.toByteArray())}") {
            context.getString(R.string.rime_assistant_stale)
        }
        return copy
    }

    override suspend fun isCurrent(snapshot: AssistantSnapshot): Boolean = try {
        val copy = bound(snapshot)
        requireTarget()
        withContext(Dispatchers.IO) { RimeAssistantFiles.verify(File(target.path), copy.expected) }
        requireTarget()
        true
    } catch (error: CancellationException) { throw error }
    catch (_: Exception) { false }

    override suspend fun systemPrompt(): String = withContext(Dispatchers.IO) {
        listOf("system.md", "SKILL.md", "references/configuration.md").joinToString("\n\n") { name ->
            context.assets.open("assistants/rime/$name").bufferedReader().use { it.readText() }
        }
    }

    override suspend fun read(requests: JsonArray, snapshot: AssistantSnapshot): JsonObject {
        check(isCurrent(snapshot)) { context.getString(R.string.rime_assistant_stale) }
        require(requests.size in 1..MAX_READ_REQUESTS) { "Too many Rime read requests" }
        val copy = bound(snapshot)
        var characters = 0
        val admittedRanges = mutableMapOf<String, MutableList<IntRange>>()
        val result = buildJsonObject {
            put("files", buildJsonArray {
                requests.forEach { element ->
                    val request = element as? JsonObject ?: error("Invalid Rime read request")
                    require(request.keys.all { it in setOf("type", "path", "startLine", "endLine") })
                    require(string(request, "type") == "read_file") { "Unsupported Rime read request" }
                    val name = string(request, "path")
                    require(RimeAssistantFiles.allowed(name)) { "Unsupported Rime configuration: $name" }
                    val first = lineNumber(request, "startLine", 1)
                    val last = lineNumber(request, "endLine", (first.toLong() + 199).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                    require(first >= 1 && last >= first && last.toLong() - first < MAX_READ_LINES)
                    val document = copy.files[name]
                    add(buildJsonObject {
                        put("path", name); put("exists", document != null)
                        put("expectedSha256", document?.sha256?.let(::JsonPrimitive) ?: JsonNull)
                        if (document != null) {
                            val lines = document.content.lines()
                            require(first <= lines.size) { "Rime read starts after the end of $name" }
                            val end = minOf(last, lines.size)
                            val starts = listOf(0) + Regex("\r\n|\n|\r").findAll(document.content).map { it.range.last + 1 }.toList()
                            val content = document.content.substring(starts[first - 1], starts.getOrElse(end) { document.content.length })
                            require(content.length <= MAX_READ_CHARACTERS - characters) { "Rime read exceeds the context limit" }
                            characters += content.length
                            admittedRanges.getOrPut(name) { mutableListOf() }.add(first..end)
                            put("startLine", first); put("endLine", end); put("totalLines", lines.size)
                            put("truncated", first > 1 || end < lines.size); put("lineEnding", lineEnding(document.content)); put("content", content)
                        }
                    })
                }
            })
        }
        // A rejected batch delivered no context; do not count its earlier items as read.
        admittedRanges.forEach { (name, ranges) -> readRanges.getOrPut(name) { mutableListOf() }.addAll(ranges) }
        return result
    }

    override suspend fun propose(response: JsonObject, snapshot: AssistantSnapshot): AssistantProposal? {
        require(response.keys.all { it in setOf("message", "read", "operations") }) { "Unknown Rime response field" }
        val operations = response["operations"] as? JsonArray ?: return null
        if (operations.isEmpty()) return null
        require((response["read"] as? JsonArray).isNullOrEmpty()) { "Read requests cannot include writes" }
        require(operations.size <= RimeAssistantFiles.MAX_WRITES)
        check(isCurrent(snapshot)) { context.getString(R.string.rime_assistant_stale) }
        val copy = bound(snapshot)
        val changes = linkedMapOf<String, String>()
        operations.forEach { element ->
            val operation = element as? JsonObject ?: error("Invalid Rime operation")
            require(operation.keys == setOf("type", "path", "expectedSha256", "content")) { "Unknown Rime operation field" }
            require(string(operation, "type") == "write_file") { "Unsupported Rime operation" }
            val name = string(operation, "path")
            require(RimeAssistantFiles.allowed(name) && name !in changes) { "Invalid or duplicate Rime filename: $name" }
            val original = copy.files[name]
            val hash = operation.getValue("expectedSha256")
            require(if (original == null) hash == JsonNull else hash is JsonPrimitive && hash.isString && hash.content == original.sha256) {
                "Rime source hash does not match: $name"
            }
            if (original != null) require(readCompletely(name, original.content.lines().size)) {
                "Read the complete original file before replacing $name"
            }
            changes[name] = string(operation, "content")
        }
        withContext(Dispatchers.IO) { RimeAssistantFiles.validateChanges(copy, changes) }
        val summary = (response["message"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            .ifBlank { context.getString(R.string.rime_assistant_proposal, changes.size) }
        val diff = changes.entries.joinToString("\n\n") { (name, text) -> difference(name, copy.files[name]?.content, text) }
        return AssistantProposal(summary, diff, apply = {
            check(isCurrent(snapshot)) { context.getString(R.string.rime_assistant_stale) }
            save(copy, changes.toMap())
            baseline = null
            readRanges.clear()
            context.getString(R.string.rime_assistant_saved, changes.size)
        })
    }

    private fun readCompletely(name: String, lines: Int): Boolean {
        var next = 1
        readRanges[name].orEmpty().sortedBy { it.first }.forEach { range ->
            if (range.first > next) return false
            next = maxOf(next, range.last + 1)
        }
        return next > lines
    }

    private fun difference(name: String, before: String?, after: String): String {
        val old = before?.lines().orEmpty()
        val new = after.lines()
        var first = 0
        while (first < minOf(old.size, new.size) && old[first] == new[first]) first++
        var suffix = 0
        while (suffix < minOf(old.size, new.size) - first && old[old.lastIndex - suffix] == new[new.lastIndex - suffix]) suffix++
        return buildString {
            if (before != null && (lineEnding(before) != lineEnding(after) || (before != after && old == new))) {
                append(context.getString(R.string.rime_assistant_line_endings, lineEnding(before), lineEnding(after))).append('\n')
            }
            append("--- ").append(if (before == null) "/dev/null" else name).append("\n+++ ").append(name).append('\n')
            append("@@ ").append(first + 1).append(" @@\n")
            old.subList(maxOf(0, first - 3), first).forEach { append(' ').append(it).append('\n') }
            old.subList(first, old.size - suffix).forEach { append('-').append(it).append('\n') }
            new.subList(first, new.size - suffix).forEach { append('+').append(it).append('\n') }
            old.subList(old.size - suffix, minOf(old.size, old.size - suffix + 3)).forEach { append(' ').append(it).append('\n') }
        }
    }

    private fun lineEnding(text: String): String {
        val kinds = Regex("\r\n|\n|\r").findAll(text).map { match ->
            when (match.value) { "\r\n" -> "CRLF"; "\r" -> "CR"; else -> "LF" }
        }.toSet()
        return if (kinds.isEmpty()) "none" else kinds.sorted().joinToString("+")
    }

    private fun lineNumber(request: JsonObject, name: String, default: Int): Int {
        val value = request[name] ?: return default
        require(value is JsonPrimitive && !value.isString && value.intOrNull != null) { "Rime $name must be an integer" }
        return value.int
    }

    private fun string(value: JsonObject, name: String): String =
        (value[name] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: error("Rime $name must be a string")

    companion object {
        private const val MAX_READ_REQUESTS = 8
        private const val MAX_READ_LINES = 1000
        private const val MAX_READ_CHARACTERS = 64 * 1024
    }
}
