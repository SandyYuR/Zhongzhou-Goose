/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.webeditor

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.data.theme.IconThemeManager
import org.fcitx.fcitx5.android.input.config.ButtonIconFile
import org.fcitx.fcitx5.android.data.theme.ThemeManager
import org.fcitx.fcitx5.android.data.theme.ThemePrefs
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Socket
import java.util.Base64
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
class BridgeThemePrefsTest {
    private lateinit var session: ImeWebEditorBridgeServer.Session
    private lateinit var cookie: String

    @Before fun startPairedBridge() {
        ImeWebEditorBridgeServer.stop()
        val prefs = ThemeManager.prefs
        prefs.moveMainTextForAltLabel.setValue(true)
        prefs.altLabelOnSide.setValue(false)
        prefs.altLabelSide.setValue(ThemePrefs.AltLabelSide.Right)
        prefs.showKeyAltLabels.setValue(true)
        session = ImeWebEditorBridgeServer.start()
        val paired = request("POST", "/pair", "code=${session.pairingCode}", authenticated = false)
        assertTrue(paired, paired.startsWith("HTTP/1.1 303"))
        cookie = paired.lineSequence().first { it.startsWith("Set-Cookie: ") }
            .removePrefix("Set-Cookie: ").substringBefore(';')
    }

    @After fun stopBridge() {
        ImeWebEditorBridgeServer.stop()
    }

    private fun request(method: String, path: String, body: String = "", authenticated: Boolean = true): String =
        Socket("127.0.0.1", session.port).use { socket ->
            socket.soTimeout = 5000
            val bytes = body.toByteArray(Charsets.UTF_8)
            val headers = "$method $path HTTP/1.1\r\nHost: 127.0.0.1:${session.port}\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                (if (authenticated) "Cookie: $cookie\r\n" else "") + "\r\n"
            socket.getOutputStream().apply { write(headers.toByteArray()); write(bytes) }
            socket.getInputStream().bufferedReader().readText()
        }

    private fun dataUri(format: Bitmap.CompressFormat): String {
        val image = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val bytes = ByteArrayOutputStream()
        assertTrue(image.compress(format, 100, bytes))
        image.recycle()
        val mime = if (format == Bitmap.CompressFormat.WEBP_LOSSLESS) "webp" else format.name.lowercase()
        return "data:image/$mime;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun pairedEditorPersistsImagesAndMetadataAndRejectsBrokenBatches() {
        val name = "paired-asset-test"
        val path = "/api/v1/icon-theme"
        val png = dataUri(Bitmap.CompressFormat.PNG)
        fun save(value: String, letter: String = png, author: String = "test"): String {
            val icons = """{"toolbar.undo":"$value","keys.letter.a":"$letter"}"""
            return request("PUT", path, """{"name":"$name","author":"$author","icons":$icons,"_uploads":$icons,
                "toolbarIconScale":1.2,"keyIconScale":1.1,"spaceIconScale":1.3,"disabledCategories":["system"],
                "dark_icons":{"keys.letter.a":"<svg/>"}}""")
        }
        fun read() = IconThemeManager.iconThemes.single { it.name == name }
        try {
            for (value in listOf(png, dataUri(Bitmap.CompressFormat.JPEG), dataUri(Bitmap.CompressFormat.WEBP_LOSSLESS))) {
                val response = save(value)
                assertTrue(response.take(500), response.startsWith("HTTP/1.1 200"))
                val theme = read()
                val ref = theme.icons.getValue("toolbar.undo")
                assertTrue(ref, ref.startsWith("file:button_icons/$name/"))
                assertEquals(png, theme.icons["keys.letter.a"])
                assertArrayEquals(Base64.getDecoder().decode(value.substringAfter(',')),
                    File(requireNotNull(ButtonIconFile.resolvePath(ref))).readBytes())
                assertEquals(1, IconThemeManager.pngDirForTheme(name).list()!!.size)
                val catalog = Json.parseToJsonElement(request("GET", path).substringAfter("\r\n\r\n")).jsonObject
                assertTrue(catalog.getValue("capabilities").jsonObject.getValue("iconThemeMetadata").jsonPrimitive.boolean)
                val saved = catalog.getValue("themes").jsonArray.map { it.jsonObject }
                    .single { it.getValue("name").jsonPrimitive.content == name }
                assertEquals(ref, saved.getValue("icons").jsonObject.getValue("toolbar.undo").jsonPrimitive.content)
                assertEquals("1.2", saved.getValue("toolbarIconScale").jsonPrimitive.content)
                assertEquals("1.1", saved.getValue("keyIconScale").jsonPrimitive.content)
                assertEquals("1.3", saved.getValue("spaceIconScale").jsonPrimitive.content)
                assertEquals("system", saved.getValue("disabledCategories").jsonArray.single().jsonPrimitive.content)
                assertEquals("<svg/>", saved.getValue("dark_icons").jsonObject.getValue("keys.letter.a").jsonPrimitive.content)
            }
            val original = read()
            val file = File(requireNotNull(ButtonIconFile.resolvePath(original.icons.getValue("toolbar.undo"))))
            val bytes = file.readBytes()
            assertTrue(save(png, "data:image/png;base64,AAAA").startsWith("HTTP/1.1 500"))
            assertTrue(save(png, author = "a".repeat(1024 * 1024)).startsWith("HTTP/1.1 500"))
            assertEquals(original, read())
            assertArrayEquals(bytes, file.readBytes())
            assertEquals(listOf(file.name), file.parentFile!!.list()!!.toList())
        } finally {
            IconThemeManager.deleteTheme(name)
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun staleUndoCannotReplaceTheNewImageAndExportUsesThePublishedReference() {
        val name = "paired-undo-test"
        val path = "/api/v1/icon-theme"
        fun read() = IconThemeManager.iconThemes.single { it.name == name }
        fun upload(format: Bitmap.CompressFormat): String {
            val icons = """{"toolbar.undo":"${dataUri(format)}"}"""
            val reply = request("PUT", path, """{"name":"$name","icons":$icons,"_uploads":$icons}""")
            assertTrue(reply.take(256), reply.startsWith("HTTP/1.1 200"))
            return read().icons.getValue("toolbar.undo")
        }
        fun saveReference(ref: String) = request("PUT", path, """{
            "name":"$name", "icons":{"toolbar.undo":"$ref"},
            "dark_icons":{"toolbar.undo":"<?xml version='1.0'?><!--night--><svg/>"}
        }""")
        try {
            val first = upload(Bitmap.CompressFormat.PNG)
            val oldTheme = read()
            val replacement = upload(Bitmap.CompressFormat.JPEG)
            val file = File(requireNotNull(ButtonIconFile.resolvePath(replacement)))
            val bytes = file.readBytes()
            assertNull(ButtonIconFile.resolvePath(first))
            assertTrue(saveReference(first).startsWith("HTTP/1.1 500"))
            assertEquals(replacement, read().icons["toolbar.undo"])
            assertArrayEquals(bytes, file.readBytes())
            assertTrue(IconThemeManager.exportThemeToZip(oldTheme, ByteArrayOutputStream()).isFailure)

            val legacy = ButtonIconFile.PREFIX + file.invariantSeparatorsPath
            assertTrue(saveReference(legacy).startsWith("HTTP/1.1 200"))
            assertEquals(replacement, read().icons["toolbar.undo"])
            assertEquals("<svg/>", read().darkIcons["toolbar.undo"])
            val output = ByteArrayOutputStream()
            IconThemeManager.exportThemeToZip(read(), output).getOrThrow()
            ZipInputStream(output.toByteArray().inputStream()).use { zip ->
                assertEquals("$name.json", zip.nextEntry.name)
                val theme = Json.parseToJsonElement(zip.readBytes().decodeToString()).jsonObject
                val ref = theme.getValue("icons").jsonObject.getValue("toolbar.undo").jsonPrimitive.content
                assertEquals(replacement, ref)
                assertEquals(ref, ButtonIconFile.PREFIX + zip.nextEntry.name)
                assertArrayEquals(bytes, zip.readBytes())
                assertNull(zip.nextEntry)
            }
        } finally {
            IconThemeManager.deleteTheme(name)
        }
    }

    private fun readPrefs(): JsonObject {
        val response = request("GET", "/api/v1/theme/prefs")
        assertTrue(response, response.startsWith("HTTP/1.1 200"))
        return Json.parseToJsonElement(response.substringAfter("\r\n\r\n")).jsonObject
    }

    private fun writePrefs(body: String) {
        val response = request("PUT", "/api/v1/theme/prefs", body)
        assertTrue(response, response.startsWith("HTTP/1.1 200"))
        assertTrue(Json.parseToJsonElement(response.substringAfter("\r\n\r\n")).jsonObject.getValue("ok").jsonPrimitive.boolean)
    }

    private fun assertLabels(body: JsonObject, moveMain: Boolean, onSide: Boolean, side: String, show: Boolean) {
        assertEquals(moveMain, body.getValue("moveMainTextForAltLabel").jsonPrimitive.boolean)
        assertEquals(onSide, body.getValue("altLabelOnSide").jsonPrimitive.boolean)
        assertEquals(side, body.getValue("altLabelSide").jsonPrimitive.content)
        assertEquals(show, body.getValue("showKeyAltLabels").jsonPrimitive.boolean)
    }

    @Test fun getReadsCurrentPhonePreferencesAndUsesLowercaseSides() {
        assertLabels(readPrefs(), moveMain = true, onSide = false, side = "right", show = true)
        val prefs = ThemeManager.prefs
        prefs.moveMainTextForAltLabel.setValue(false)
        prefs.altLabelOnSide.setValue(true)
        prefs.altLabelSide.setValue(ThemePrefs.AltLabelSide.Left)
        prefs.showKeyAltLabels.setValue(false)
        assertLabels(readPrefs(), moveMain = false, onSide = true, side = "left", show = false)
    }

    @Test fun pairedPutPersistsAllFourControlsAndCanRestoreThem() {
        writePrefs("""{"moveMainTextForAltLabel":false,"altLabelOnSide":true,"altLabelSide":"left","showKeyAltLabels":false}""")
        val prefs = ThemeManager.prefs
        assertFalse(prefs.moveMainTextForAltLabel.getValue())
        assertTrue(prefs.altLabelOnSide.getValue())
        assertEquals(ThemePrefs.AltLabelSide.Left, prefs.altLabelSide.getValue())
        assertFalse(prefs.showKeyAltLabels.getValue())
        assertLabels(readPrefs(), moveMain = false, onSide = true, side = "left", show = false)
        writePrefs("""{"moveMainTextForAltLabel":true,"altLabelOnSide":false,"altLabelSide":"right","showKeyAltLabels":true}""")
        assertLabels(readPrefs(), moveMain = true, onSide = false, side = "right", show = true)
    }

    @Test fun partialUpdatesAndMalformedControlValuesPreserveOtherPhoneSettings() {
        writePrefs("""{"moveMainTextForAltLabel":false,"altLabelOnSide":true,"altLabelSide":"left","showKeyAltLabels":false}""")
        writePrefs("""{"showKeyAltLabels":true}""")
        assertLabels(readPrefs(), moveMain = false, onSide = true, side = "left", show = true)
        for (side in listOf("\"center\"", "\"Left\"", "\"\"", "null", "{}", "[]", "17")) {
            writePrefs("""{"altLabelSide":$side}""")
            assertEquals(ThemePrefs.AltLabelSide.Left, ThemeManager.prefs.altLabelSide.getValue())
        }
        writePrefs("""{"moveMainTextForAltLabel":"true","altLabelOnSide":0,"showKeyAltLabels":{}}""")
        writePrefs("""{"moveMainTextForAltLabel":null,"altLabelOnSide":[],"showKeyAltLabels":null}""")
        assertLabels(readPrefs(), moveMain = false, onSide = true, side = "left", show = true)
    }

    @Test fun anUnpairedBrowserCannotReadOrChangeTheControls() {
        assertTrue(request("GET", "/api/v1/theme/prefs", authenticated = false).startsWith("HTTP/1.1 401"))
        val body = """{"moveMainTextForAltLabel":false,"altLabelOnSide":true,"altLabelSide":"left","showKeyAltLabels":false}"""
        assertTrue(request("PUT", "/api/v1/theme/prefs", body, authenticated = false).startsWith("HTTP/1.1 401"))
        assertLabels(readPrefs(), moveMain = true, onSide = false, side = "right", show = true)
    }
}
