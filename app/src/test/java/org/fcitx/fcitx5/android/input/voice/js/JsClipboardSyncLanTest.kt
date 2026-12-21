/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input.voice.js

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.InetAddress

class JsClipboardSyncLanTest {

    @Test
    fun privateIpv4IsLan() {
        listOf("10.0.0.1", "172.16.0.1", "172.31.255.254", "192.168.1.10").forEach { host ->
            assertEquals(host, JsClipboardSyncLanAddress.Kind.LAN, JsClipboardSyncLanAddress.classify(InetAddress.getByName(host)))
        }
    }

    @Test
    fun publicIpv4IsDenied() {
        listOf("8.8.8.8", "1.1.1.1", "172.32.0.1", "192.169.0.1").forEach { host ->
            assertEquals(host, JsClipboardSyncLanAddress.Kind.DENIED, JsClipboardSyncLanAddress.classify(InetAddress.getByName(host)))
        }
    }

    @Test
    fun loopbackMulticastAndAnyAreDenied() {
        listOf("127.0.0.1", "0.0.0.0", "224.0.0.1").forEach { host ->
            assertEquals(host, JsClipboardSyncLanAddress.Kind.DENIED, JsClipboardSyncLanAddress.classify(InetAddress.getByName(host)))
        }
    }

    @Test
    fun uniqueLocalIpv6IsLanAndGlobalIsDenied() {
        assertEquals(JsClipboardSyncLanAddress.Kind.LAN, JsClipboardSyncLanAddress.classify(InetAddress.getByName("fd00::1")))
        assertEquals(JsClipboardSyncLanAddress.Kind.LAN, JsClipboardSyncLanAddress.classify(InetAddress.getByName("fc00::1")))
        assertEquals(JsClipboardSyncLanAddress.Kind.DENIED, JsClipboardSyncLanAddress.classify(InetAddress.getByName("2001:4860:4860::8888")))
        assertEquals(JsClipboardSyncLanAddress.Kind.DENIED, JsClipboardSyncLanAddress.classify(InetAddress.getByName("::1")))
    }

    @Test
    fun requireLanRejectsMixedAnswers() {
        try {
            JsClipboardSyncLanAddress.requireLan("mixed.example") {
                arrayOf(InetAddress.getByName("192.168.0.5"), InetAddress.getByName("8.8.8.8"))
            }
            fail("mixed answer must be rejected")
        } catch (e: IllegalArgumentException) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun requireLanRejectsEmptyAnswer() {
        try {
            JsClipboardSyncLanAddress.requireLan("empty.example") { emptyArray() }
            fail("empty answer must be rejected")
        } catch (e: IllegalArgumentException) {
            assertEquals("LAN host does not resolve", e.message)
        }
    }

    @Test
    fun requireLanRejectsNonHostText() {
        listOf("", "  ", "http://192.168.0.1", "192.168.0.1/x", "a b").forEach { host ->
            try {
                JsClipboardSyncLanAddress.requireLan(host) { arrayOf(InetAddress.getByName("192.168.0.1")) }
                fail("must reject " + host)
            } catch (e: IllegalArgumentException) {
                assertNotNull(e.message)
            }
        }
    }

    @Test
    fun requireLanReturnsNormalizedHost() {
        val resolved = JsClipboardSyncLanAddress.requireLan("Peer.Local.") {
            arrayOf(InetAddress.getByName("10.1.2.3"))
        }
        assertEquals("peer.local", resolved)
    }

    @Test
    fun resolveLanReturnsTheAddressThatPassedTheCheck() {
        val resolved = JsClipboardSyncLanAddress.resolveLan("peer.local") {
            arrayOf(InetAddress.getByName("192.168.0.7"))
        }
        assertEquals("peer.local", resolved.host)
        assertEquals("192.168.0.7", resolved.address.hostAddress)
    }

    @Test
    fun resolveLanRejectsWhenAnyAnswerEscapesTheLan() {
        try {
            JsClipboardSyncLanAddress.resolveLan("rebind.example") {
                arrayOf(InetAddress.getByName("192.168.0.7"), InetAddress.getByName("203.0.113.9"))
            }
            fail("a mixed answer must be rejected before any connection")
        } catch (e: IllegalArgumentException) {
            assertEquals("LAN access denied", e.message)
        }
    }

    @Test
    fun malformedResolutionIsRejected() {
        try {
            JsClipboardSyncLanAddress.requireLan("broken.example") { throw IllegalStateException("dns") }
            fail("resolution failure must be rejected")
        } catch (e: IllegalArgumentException) {
            assertEquals("LAN host does not resolve", e.message)
        }
    }

    @Test
    fun normalizeFingerprintAcceptsHexAndColonForms() {
        val bare = "AB".repeat(32)
        val colon = bare.chunked(2).joinToString(":")
        assertEquals(colon, JsClipboardSyncLanTls.normalizeFingerprint(colon))
        assertEquals(colon, JsClipboardSyncLanTls.normalizeFingerprint(bare))
        assertEquals(colon, JsClipboardSyncLanTls.normalizeFingerprint(bare.lowercase()))
        assertEquals("", JsClipboardSyncLanTls.normalizeFingerprint("not-a-fingerprint"))
        assertEquals("", JsClipboardSyncLanTls.normalizeFingerprint("AB:CD"))
    }

    @Test
    fun generatedIdentityIsSelfSignedAndIdentifiable() {
        val identity = JsClipboardSyncLanTls.generateIdentity("foxy-lan")
        identity.certificate.verify(identity.certificate.publicKey)
        val id = JsClipboardSyncLanTls.publicKeyId(identity.certificate)
        assertEquals(64, id.length)
        assertEquals(id, id.lowercase())
        val fingerprint = JsClipboardSyncLanTls.fingerprint(identity.certificate)
        assertEquals(95, fingerprint.length)
        assertEquals(fingerprint, fingerprint.uppercase())
        assertTrue(fingerprint.contains(":"))
        assertEquals(fingerprint, JsClipboardSyncLanTls.normalizeFingerprint(fingerprint))
    }

    @Test
    fun identitySurvivesKeystoreRoundTrip() {
        val identity = JsClipboardSyncLanTls.generateIdentity("foxy-lan")
        val out = ByteArrayOutputStream()
        JsClipboardSyncLanTls.saveIdentity(identity, out)
        val loaded = JsClipboardSyncLanTls.loadIdentity(out.toByteArray())
        assertEquals(
            JsClipboardSyncLanTls.publicKeyId(identity.certificate),
            JsClipboardSyncLanTls.publicKeyId(loaded.certificate),
        )
        assertEquals(
            JsClipboardSyncLanTls.fingerprint(identity.certificate),
            JsClipboardSyncLanTls.fingerprint(loaded.certificate),
        )
    }

    @Test
    fun pemWrapsAtSixtyFourColumns() {
        val identity = JsClipboardSyncLanTls.generateIdentity("foxy-lan")
        val text = JsClipboardSyncLanTls.pem(identity.certificate)
        assertTrue(text.startsWith("-----BEGIN CERTIFICATE-----\n"))
        assertTrue(text.trimEnd().endsWith("-----END CERTIFICATE-----"))
        val body = text.substringAfter("-----BEGIN CERTIFICATE-----\n").substringBefore("-----END CERTIFICATE-----")
        body.lines().filter { it.isNotEmpty() }.forEach { assertTrue(it.length <= 64) }
    }
}
