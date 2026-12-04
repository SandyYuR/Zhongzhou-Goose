/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class, shadows = [EditorApplicationShadow::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NinePatchThemeTest {
    @Test fun foxyArchiveKeepsSourceMarkersAndRendersFixedCornersAfterExport() {
        val image = sourceImage()
        val imported = importTheme(archive(image)).getOrThrow().second
        try {
            val key = imported.surfaceDrawable(ThemeSurface.KEY)!!
            val rendered = Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888)
            key.setBounds(0, 0, rendered.width, rendered.height)
            key.draw(Canvas(rendered))
            assertEquals(Color.BLUE, rendered.getPixel(0, 0))
            assertEquals(Color.RED, rendered.getPixel(15, 10))
            assertEquals(Color.BLUE, rendered.getPixel(29, 19))
            assertNull(imported.surfaceDrawable(ThemeSurface.KEY, useNinePatch = false))

            val exported = ByteArrayOutputStream()
            ThemeFilesManager.exportTheme(imported.copy(candidateBarUsesNinePatch = false), exported).getOrThrow()
            val reimported = ThemeFilesManager.importTheme(exported.toByteArray().inputStream(), "nine-patch-copy")
                .getOrThrow().second
            try {
                assertArrayEquals(image, File(reimported.surfaceImages.getValue(ThemeSurface.KEY)).readBytes())
                assertEquals(false, reimported.candidateBarUsesNinePatch)
                assertEquals(reimported, ThemeFilesManager.listThemes().first { it.name == reimported.name })
            } finally {
                ThemeFilesManager.deleteThemeFiles(reimported)
            }

            assertTrue(importTheme(archive(byteArrayOf(1, 2, 3))).isFailure)
            assertEquals(imported, ThemeFilesManager.listThemes().first { it.name == imported.name })
            assertArrayEquals(image, File(imported.surfaceImages.getValue(ThemeSurface.KEY)).readBytes())
        } finally {
            ThemeFilesManager.deleteThemeFiles(imported)
        }
    }

    private fun importTheme(archive: ByteArray) =
        ThemeFilesManager.importTheme(archive.inputStream(), "nine-patch-test")

    private fun sourceImage(): ByteArray {
        val markers = Bitmap.createBitmap(5, 5, Bitmap.Config.ARGB_8888)
        for (y in 1..3) for (x in 1..3) markers.setPixel(x, y, Color.BLUE)
        markers.setPixel(2, 2, Color.RED)
        markers.setPixel(2, 0, Color.BLACK)
        markers.setPixel(0, 2, Color.BLACK)
        return ByteArrayOutputStream().also { markers.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun archive(image: ByteArray): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            out.putNextEntry(ZipEntry("theme.json"))
            out.write(
                """{"type":"foxy.keyboard-theme","name":"nine-patch-test","light":{"keyBackgroundImage":"art/key.9.png"}}"""
                    .toByteArray()
            )
            out.closeEntry()
            out.putNextEntry(ZipEntry("art/key.9.png"))
            out.write(image)
            out.closeEntry()
        }
        return bytes.toByteArray()
    }
}
