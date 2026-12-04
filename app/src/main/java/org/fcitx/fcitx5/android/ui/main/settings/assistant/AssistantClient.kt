/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.fcitx.fcitx5.android.input.voice.js.JsAppHttp
import org.fcitx.fcitx5.android.input.voice.js.JsAppStreams
import org.fcitx.fcitx5.android.input.voice.js.StreamEvent

internal data class AssistantMessage(val role: String, val text: String)

/** A closed or superseded request can never publish a proposal or apply it later. */
internal class AssistantRequestGate {
    private val serial = java.util.concurrent.atomic.AtomicLong()
    private val closed = java.util.concurrent.atomic.AtomicBoolean()
    fun begin(): Long { check(!closed.get()); return serial.incrementAndGet() }
    fun current(ticket: Long) = !closed.get() && serial.get() == ticket
    fun invalidate() { serial.incrementAndGet() }
    fun close() { closed.set(true); invalidate() }
}
internal class AssistantFailure(val reason: String, val status: Int? = null) : Exception(reason)

/** Protocol-only adapter; no mutation and no inherited JS capability or host grant. */
internal class AssistantClient(
    private val client: OkHttpClient = JsAppHttp.CLIENT,
    private val secret: () -> String? = AssistantConfigStore::secret,
    private val authorized: (AssistantConnection) -> Boolean = AssistantConfigStore::authorized,
) {
    suspend fun complete(connection: AssistantConnection, system: String,
        messages: List<AssistantMessage>, onDelta: suspend (String) -> Unit): JsonObject = try {
        withTimeout(180_000) {
            coroutineScope {
                val destination = AssistantProtocol.endpoint(connection)
                val result = CompletableDeferred<JsonObject>()
                val decoder = AssistantStreamDecoder(connection.protocol)
                val streams = JsAppStreams(
                    scope = this,
                    checkUrl = { raw ->
                        val url = raw.toHttpUrl()
                        check(url == destination && authorized(connection)) { "Connection not authorized" }
                        url
                    },
                    secret = { secret()?.takeIf(String::isNotBlank) ?: throw AssistantFailure("key") },
                    approve = { authorized(connection) },
                    authorizeSend = { check(it == destination && authorized(connection)) { "Connection not authorized" } },
                    client = client,
                    maxStreams = 1,
                    dispatch = { event, active ->
                        try {
                            currentCoroutineContext().ensureActive()
                            if (active() && !result.isCompleted) when (event) {
                                is StreamEvent.Chunk -> {
                                    if (!authorized(connection)) throw AssistantFailure("connection_changed")
                                    decoder.accept(event.event, event.data)
                                    onDelta(AssistantProtocol.messagePreview(decoder.text))
                                    if (decoder.completed) result.complete(AssistantProtocol.reply(decoder.text))
                                }
                                is StreamEvent.End -> result.complete(AssistantProtocol.reply(decoder.finish()))
                                is StreamEvent.Failed -> {
                                    val code = Regex("^HTTP ([0-9]{3})$").matchEntire(event.message)
                                        ?.groupValues?.get(1)?.toIntOrNull()
                                    result.completeExceptionally(AssistantFailure(if (code != null) "http" else "network", code))
                                }
                            }
                        } catch (cancel: CancellationException) {
                            result.cancel(cancel)
                            throw cancel
                        } catch (error: Throwable) {
                            result.completeExceptionally(if (error is AssistantFailure) error else AssistantFailure("response"))
                        }
                    },
                )
                try {
                    streams.start(buildJsonObject {
                        put("url", destination.toString()); put("method", "POST"); put("credential", "apiKey")
                        put("authHeader", if (connection.protocol == "anthropic") "x-api-key" else "Authorization")
                        put("authPrefix", if (connection.protocol == "anthropic") "" else "Bearer ")
                        put("headers", buildJsonObject {
                            put("Accept", "text/event-stream"); put("Content-Type", "application/json")
                            if (connection.protocol == "anthropic") put("anthropic-version", "2023-06-01")
                        })
                        put("body", AssistantProtocol.request(connection, system, messages).toString())
                    })
                    result.await()
                } finally { streams.closeAll() }
            }
        }
    } catch (timeout: TimeoutCancellationException) { throw AssistantFailure("timeout") }
}

internal object AssistantProtocol {
    const val MAX_RESPONSE = 512 * 1024
    val protocols = listOf("chat", "responses", "anthropic")
    private val routes = mapOf("chat" to "/chat/completions", "responses" to "/responses", "anthropic" to "/messages")

    fun endpoint(connection: AssistantConnection): HttpUrl {
        require(connection.endpoint.length <= 4096 && connection.protocol in protocols)
        val url = connection.endpoint.trim().toHttpUrl()
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null)
        val path = url.encodedPath.trimEnd('/')
        val base = (routes.values + "/models").firstOrNull { path.endsWith(it) }?.let { path.removeSuffix(it) } ?: path
        return url.newBuilder().encodedPath(base + routes.getValue(connection.protocol)).build()
    }

    fun request(connection: AssistantConnection, system: String, messages: List<AssistantMessage>): JsonObject {
        require(connection.model.isNotBlank() && connection.model.length <= 256)
        require(messages.size <= 64 && messages.all { it.role in setOf("user", "assistant") })
        return buildJsonObject {
            put("model", connection.model); put("stream", true)
            when (connection.protocol) {
                "chat" -> put("messages", buildJsonArray {
                    add(buildJsonObject { put("role", "system"); put("content", system) })
                    messages.forEach { item -> add(buildJsonObject { put("role", item.role); put("content", item.text) }) }
                })
                "responses" -> {
                    put("store", false); put("max_output_tokens", 8192); put("instructions", system)
                    put("input", buildJsonArray {
                        messages.forEach { item -> add(buildJsonObject { put("role", item.role); put("content", item.text) }) }
                    })
                }
                "anthropic" -> {
                    put("max_tokens", 8192); put("system", system)
                    put("messages", buildJsonArray {
                        messages.forEach { item -> add(buildJsonObject { put("role", item.role); put("content", item.text) }) }
                    })
                }
                else -> throw AssistantFailure("configuration")
            }
        }
    }

    fun reply(raw: String): JsonObject {
        require(raw.length <= MAX_RESPONSE)
        val fence = 96.toChar().toString().repeat(3)
        val text = raw.trim().let { if (it.startsWith(fence + "json\n")) it.removePrefix(fence + "json\n").removeSuffix(fence).trim()
            else if (it.startsWith(fence + "\n")) it.removePrefix(fence + "\n").removeSuffix(fence).trim() else it }
        val reply = Json.parseToJsonElement(text).jsonObject
        require(reply.keys.all { it in setOf("message", "read", "operations") })
        val message = reply["message"] as? JsonPrimitive
        require(message != null && message.isString && message.content.length <= 32 * 1024)
        for (field in listOf("read", "operations")) {
            val value = reply[field]
            require(value == null || value is JsonArray)
            require(value !is JsonArray || value.size <= if (field == "read") 16 else 128)
        }
        require(reply["read"]?.jsonArray.isNullOrEmpty() || reply["operations"]?.jsonArray.isNullOrEmpty())
        return reply
    }

    /** Decode only the message string while its enclosing JSON object is still arriving. */
    fun messagePreview(raw: String): String {
        val start = Regex("\"message\"\\s*:\\s*\"").find(raw)?.range?.last?.plus(1) ?: return ""
        val result = StringBuilder()
        var index = start
        while (index < raw.length && result.length < 32 * 1024) {
            val char = raw[index++]
            if (char == '"') break
            if (char != '\\') { result.append(char); continue }
            if (index >= raw.length) break
            when (val escaped = raw[index++]) {
                '"', '\\', '/' -> result.append(escaped)
                'n' -> result.append('\n')
                'r' -> result.append('\r')
                't' -> result.append('\t')
                'b' -> result.append('\b')
                'f' -> result.append('\u000c')
                'u' -> {
                    if (index + 4 > raw.length) break
                    val code = raw.substring(index, index + 4).toIntOrNull(16) ?: break
                    result.append(code.toChar()); index += 4
                }
                else -> break
            }
        }
        return result.toString()
    }

    fun fullText(protocol: String, reply: JsonObject): String = when (protocol) {
        "chat" -> contentText(reply["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject?.get("content"))
        "responses" -> reply["output"]?.jsonArray.orEmpty().joinToString("") { output -> contentText(output.jsonObject["content"]) }
        "anthropic" -> contentText(reply["content"])
        else -> ""
    }

    fun contentText(content: JsonElement?): String = when (content) {
        is JsonPrimitive -> if (content.isString) content.content else ""
        is JsonArray -> content.joinToString("") { block -> block.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
        else -> ""
    }
}

/** Shared SSE framing comes from JsAppStreams; this class only decodes provider events. */
internal class AssistantStreamDecoder(private val protocol: String) {
    private val output = StringBuilder()
    private val body = StringBuilder()
    private var streaming = false
    var completed = false
        private set
    val text get() = output.toString()

    fun accept(event: String, data: String) {
        if (completed) return
        if (event == "line") {
            require(body.length + data.length + 1 <= AssistantProtocol.MAX_RESPONSE)
            body.append(data).append('\n'); return
        }
        streaming = true
        if (data == "[DONE]") { require(protocol == "chat"); completed = true; return }
        val reply = Json.parseToJsonElement(data).jsonObject
        require(reply["error"] == null && event != "error")
        val type = reply["type"]?.jsonPrimitive?.contentOrNull ?: event
        var delta = ""
        when (protocol) {
            "chat" -> reply["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.let { choice ->
                val finish = choice["finish_reason"]?.jsonPrimitive?.contentOrNull
                require(finish == null || finish == "stop")
                delta = AssistantProtocol.contentText(choice["delta"]?.jsonObject?.get("content"))
                if (finish == "stop") completed = true
            }
            "responses" -> when (type) {
                "response.output_text.delta" -> delta = reply["delta"]?.jsonPrimitive?.content.orEmpty()
                "response.completed" -> {
                    val response = reply["response"]!!.jsonObject
                    require(response["status"]?.jsonPrimitive?.contentOrNull == "completed")
                    if (output.isEmpty()) delta = AssistantProtocol.fullText(protocol, response)
                    completed = true
                }
                "response.failed", "response.incomplete", "error" -> throw AssistantFailure("response")
            }
            "anthropic" -> when (type) {
                "content_block_start" -> delta = reply["content_block"]?.jsonObject?.get("text")?.jsonPrimitive?.content.orEmpty()
                "content_block_delta" -> {
                    val block = reply["delta"]!!.jsonObject
                    if (block["type"]?.jsonPrimitive?.content == "text_delta") delta = block["text"]?.jsonPrimitive?.content.orEmpty()
                }
                "message_delta" -> require(reply["delta"]?.jsonObject?.get("stop_reason")?.jsonPrimitive?.contentOrNull in setOf(null, "end_turn", "stop_sequence"))
                "message_stop" -> completed = true
                "error" -> throw AssistantFailure("response")
            }
        }
        require(output.length + delta.length <= AssistantProtocol.MAX_RESPONSE)
        output.append(delta)
    }

    fun finish(): String {
        if (streaming) { require(completed) { "Incomplete stream" }; return text }
        val reply = Json.parseToJsonElement(body.toString()).jsonObject
        require(reply["error"] == null)
        if (protocol == "chat") require(reply["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("finish_reason")?.jsonPrimitive?.contentOrNull == "stop")
        if (protocol == "anthropic") require(reply["stop_reason"]?.jsonPrimitive?.contentOrNull in setOf("end_turn", "stop_sequence"))
        if (protocol == "responses") require(reply["status"]?.jsonPrimitive?.contentOrNull == "completed")
        return AssistantProtocol.fullText(protocol, reply)
    }
}
