/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.assistant

import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantProtocolTest {
    @Test fun mapsBaseAndFullEndpointsAndRejectsCredentialBearingUrls() {
        assertEquals("https://model.example/v1/chat/completions", AssistantProtocol.endpoint(
            AssistantConnection("https://model.example/v1", "model")).toString())
        assertEquals("https://model.example/v1/responses", AssistantProtocol.endpoint(
            AssistantConnection("https://model.example/v1/chat/completions", "model", "responses")).toString())
        assertEquals("https://model.example/v1/messages", AssistantProtocol.endpoint(
            AssistantConnection("https://model.example/v1/messages/", "model", "anthropic")).toString())
        for (url in listOf("http://model.example/v1", "https://key@model.example/v1", "https://model.example/v1?key=x", "https://model.example/v1#key")) {
            assertTrue(url, runCatching { AssistantProtocol.endpoint(AssistantConnection(url, "model")) }.isFailure)
        }
    }

    @Test fun allProtocolsKeepHistoryAsTextAndHaveOnlyOneSystemInstruction() {
        val messages = listOf(AssistantMessage("user", "previous request"), AssistantMessage("assistant", "reference only"), AssistantMessage("user", "current context"))
        for (protocol in AssistantProtocol.protocols) {
            val body = AssistantProtocol.request(AssistantConnection("https://model.example/v1", "chosen", protocol), "contract", messages)
            assertTrue(body.getValue("stream").jsonPrimitive.boolean)
            assertEquals("chosen", body.getValue("model").jsonPrimitive.content)
            when (protocol) {
                "chat" -> {
                    val entries = body.getValue("messages").jsonArray
                    assertEquals(4, entries.size)
                    assertEquals("system", entries.first().jsonObject.getValue("role").jsonPrimitive.content)
                }
                "responses" -> {
                    assertFalse(body.getValue("store").jsonPrimitive.boolean)
                    assertEquals("contract", body.getValue("instructions").jsonPrimitive.content)
                    assertEquals(3, body.getValue("input").jsonArray.size)
                }
                "anthropic" -> {
                    assertEquals("contract", body.getValue("system").jsonPrimitive.content)
                    assertEquals(8192, body.getValue("max_tokens").jsonPrimitive.int)
                    assertEquals(3, body.getValue("messages").jsonArray.size)
                }
            }
        }
    }

    @Test fun unstructuredMixedOrOversizedRepliesCannotProduceAProposal() {
        val valid = "{\"message\":\"review\",\"operations\":[]}"
        assertEquals("review", AssistantProtocol.reply(valid).getValue("message").jsonPrimitive.content)
        for (invalid in listOf("plain reply", "{\"message\":5}", "{\"message\":\"x\",\"execute\":true}",
            "{\"message\":\"x\",\"operations\":[{}],\"read\":[{}]}", "{\"message\":\"x\",\"operations\":\"run\"}",
            buildJsonObject { put("message", "x".repeat(32 * 1024 + 1)) }.toString())) {
            assertTrue(invalid.take(100), runCatching { AssistantProtocol.reply(invalid) }.isFailure)
        }
        val preview = AssistantProtocol.messagePreview("{\"message\":\"first\\nsecond\\u4e2d")
        assertEquals("first\nsecond中", preview)
    }

    @Test fun completeLookingJsonWithoutStreamCompletionIsRejected() {
        val reply = "{\"message\":\"ok\"}"
        val decoder = AssistantStreamDecoder("chat")
        decoder.accept("message", buildJsonObject {
            put("choices", buildJsonArray { add(buildJsonObject { put("delta", buildJsonObject { put("content", reply) }) }) })
        }.toString())
        assertEquals(reply, decoder.text)
        assertFalse(decoder.completed)
        assertTrue(runCatching { decoder.finish() }.isFailure)
        decoder.accept("message", "[DONE]")
        assertEquals(reply, decoder.finish())
    }

    @Test fun completionMarkersAreSpecificToTheSelectedProtocol() {
        for (protocol in listOf("responses", "anthropic")) {
            assertTrue(runCatching { AssistantStreamDecoder(protocol).accept("message", "[DONE]") }.isFailure)
        }
        val responses = AssistantStreamDecoder("responses")
        assertTrue(runCatching { responses.accept("message", "{\"type\":\"response.completed\",\"response\":{\"status\":\"incomplete\"}}") }.isFailure)
    }

    @Test fun jsonFallbackRequiresAnExplicitSuccessfulCompletion() {
        val missing = mapOf("chat" to "{\"choices\":[{\"message\":{\"content\":\"text\"}}]}",
            "responses" to "{\"output\":[]}", "anthropic" to "{\"content\":[]}")
        missing.forEach { (protocol, body) ->
            val decoder = AssistantStreamDecoder(protocol)
            decoder.accept("line", body)
            assertTrue(protocol, runCatching { decoder.finish() }.isFailure)
        }
        val complete = mapOf("chat" to "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"text\"}}]}",
            "responses" to "{\"status\":\"completed\",\"output\":[]}",
            "anthropic" to "{\"stop_reason\":\"end_turn\",\"content\":[]}")
        complete.forEach { (protocol, body) ->
            val decoder = AssistantStreamDecoder(protocol)
            decoder.accept("line", body)
            assertTrue(protocol, runCatching { decoder.finish() }.isSuccess)
        }
    }

    @Test fun tokenLimitStopsAreRejectedForAllProtocols() {
        val events = mapOf(
            "chat" to "{\"choices\":[{\"delta\":{},\"finish_reason\":\"length\"}]}",
            "responses" to "{\"type\":\"response.incomplete\"}",
            "anthropic" to "{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"max_tokens\"}}",
        )
        events.forEach { (protocol, event) -> assertTrue(runCatching { AssistantStreamDecoder(protocol).accept("message", event) }.isFailure) }
    }

    @Test fun historyIsBoundedAndCannotLoadSystemContextOrOperations() {
        assertNotEquals(AssistantHistoryCodec.key("layout"), AssistantHistoryCodec.key("rime"))
        val encoded = AssistantHistoryCodec.encode((0..50).map { AssistantMessage(if (it % 2 == 0) "user" else "assistant", "x".repeat(20000)) } +
            AssistantMessage("system", "secret system context"))
        val decoded = AssistantHistoryCodec.decode(encoded)
        assertTrue(decoded.size <= AssistantHistoryCodec.MAX_MESSAGES)
        assertTrue(decoded.sumOf { it.text.length } <= AssistantHistoryCodec.MAX_CHARS)
        assertFalse(encoded.contains("secret system context"))
        assertTrue(AssistantHistoryCodec.decode("[{\"role\":\"assistant\",\"text\":\"old\",\"operations\":[{}]}]").isEmpty())
        assertTrue(AssistantHistoryCodec.decode("[{\"role\":\"system\",\"text\":\"context\"}]").isEmpty())
    }

    @Test fun cancelledSupersededAndClosedRequestsCannotPublishOrApplyLate() = runBlocking {
        val gate = AssistantRequestGate()
        val old = gate.begin()
        val release = CompletableDeferred<Unit>()
        val late = async { release.await(); gate.current(old) }
        gate.invalidate()
        val current = gate.begin()
        release.complete(Unit)
        assertFalse(late.await())
        assertTrue(gate.current(current))
        gate.close()
        assertFalse(gate.current(current))
        assertTrue(runCatching { gate.begin() }.isFailure)
    }
}
