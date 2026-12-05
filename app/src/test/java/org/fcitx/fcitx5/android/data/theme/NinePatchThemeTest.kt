/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.core.graphics.Insets
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.input.bar.ui.ToolButton
import org.fcitx.fcitx5.android.input.keyboard.AltTextKeyView
import org.fcitx.fcitx5.android.input.keyboard.ImageAltTextKeyView
import org.fcitx.fcitx5.android.input.keyboard.KeyDef
import org.fcitx.fcitx5.android.input.keyboard.KeyView
import org.fcitx.fcitx5.android.input.keyboard.SwipeHintAwareKeyView
import org.fcitx.fcitx5.android.input.keyboard.SwipeSymbolDirection
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.fcitx.fcitx5.android.utils.appContext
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

    @Test fun textAndIconHintsStayInsideNinePatchContentOnFirstLayout() {
        for ((hasContentMarkers, scale) in listOf(true to 1, false to 1, false to 4)) {
            val file = File.createTempFile("key-labels", ".9.png", appContext.cacheDir)
            try {
                keyWithShadow(file, hasContentMarkers, scale)
                val skin = ThemePreset.PixelLight.deriveCustomNoBackground("key-labels")
                    .copy(surfaceImages = mapOf(ThemeSurface.KEY to file.path))
                val textKey = AltTextKeyView(appContext, skin,
                    KeyDef.Appearance.AltText("A", "1", "a", 23f, altText1 = "撤销").apply {
                        directionalSwipeLabels = true
                    })
                val iconKey = ImageAltTextKeyView(appContext, skin,
                    KeyDef.Appearance.ImageAltText(R.drawable.ic_baseline_backspace_24, "清空", altText1 = "删除").apply {
                        directionalSwipeLabels = true
                    })
                for ((key, up, down) in listOf(
                    Triple(textKey, textKey.altText, textKey.altText1),
                    Triple(iconKey, iconKey.altText, iconKey.altText1)
                )) {
                    layout(key)
                    val face = bodyRows(up.parent as View)
                    val top = if (hasContentMarkers) key.vMargin + 9 else face.first
                    val bottom = if (hasContentMarkers) key.height - key.vMargin - 16 else face.last + 1
                    assertEquals(View.VISIBLE, up.visibility)
                    assertEquals(View.VISIBLE, down.visibility)
                    assertTrue("Upper hint must clear the top of the image body at ${scale}x", up.top >= top)
                    assertTrue("Lower hint must clear the bottom shadow at ${scale}x", down.bottom <= bottom)
                    assertTrue((key as SwipeHintAwareKeyView).shouldTriggerAltBySwipe(-10, SwipeSymbolDirection.Up))
                    assertTrue(key.shouldTriggerAltBySwipe(10, SwipeSymbolDirection.Up))
                    val skinnedBottom = down.bottom
                    if (hasContentMarkers) {
                        key.setStickyActive(true)
                        layout(key)
                        assertTrue("Sticky keys use the standard background geometry", down.bottom > skinnedBottom)
                        key.setStickyActive(false)
                        layout(key)
                        assertEquals(skinnedBottom, down.bottom)
                    }
                    key.updateTheme(ThemePreset.PixelLight)
                    layout(key)
                    assertTrue("A reused key should discard the old image padding", down.bottom > skinnedBottom)
                }
            } finally {
                file.delete()
            }
        }
    }

    @Test fun compiledPatchSuppliesItsContentPadding() {
        val file = File.createTempFile("compiled-key", ".png", appContext.cacheDir)
        try {
            // AAPT2 fixture with 6 px of content padding at each side and 9/16 px at top/bottom.
            requireNotNull(javaClass.getResourceAsStream("/theme/key-label-content-aapt2.png")).use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val drawable = ThemeSurfaceImage.drawable(file.path)
            assertEquals(Insets.of(6, 9, 6, 16), ThemeSurfaceImage.keyLabelPadding(drawable, 80, 84))
        } finally {
            file.delete()
        }
    }

    @Test fun activeTextToolButtonHighlightsBothImageStates() {
        val normal = File.createTempFile("tool-normal", ".9.png", appContext.cacheDir)
        val pressed = File.createTempFile("tool-pressed", ".9.png", appContext.cacheDir)
        try {
            normal.writeBytes(sourceImage())
            pressed.writeBytes(sourceImage(Color.MAGENTA))
            val theme = ThemePreset.PixelLight.deriveCustomNoBackground("tool-button").copy(
                surfaceImages = mapOf(ThemeSurface.TOOL to normal.path, ThemeSurface.TOOL_PRESSED to pressed.path)
            )
            val button = ToolButton(appContext, R.drawable.ic_baseline_backspace_24, theme, barStyle = true)
            button.setText("单手")
            fun centerColor(isPressed: Boolean): Int {
                button.isPressed = isPressed
                val bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
                return try {
                    button.background.setBounds(0, 0, bitmap.width, bitmap.height)
                    button.background.draw(Canvas(bitmap))
                    bitmap.getPixel(20, 20)
                } finally {
                    bitmap.recycle()
                }
            }

            assertEquals(Color.RED, centerColor(false))
            assertEquals(Color.MAGENTA, centerColor(true))
            button.setActive(true)
            val activeNormal = centerColor(false)
            val activePressed = centerColor(true)
            assertTrue("The active indicator must tint both skins", activeNormal != Color.RED && activePressed != Color.MAGENTA)
            assertTrue("Normal and pressed skins must still be visible", activeNormal != activePressed)
            assertEquals(255, Color.alpha(activeNormal))
            assertEquals(255, Color.alpha(activePressed))

            button.setIcon(R.drawable.ic_baseline_backspace_24)
            assertEquals(Color.RED, centerColor(false))
            button.setText("单手")
            assertEquals(activeNormal, centerColor(false))
            button.setActive(false)
            assertEquals(Color.MAGENTA, centerColor(true))
        } finally {
            normal.delete()
            pressed.delete()
        }
    }

    private fun layout(key: KeyView) {
        key.measure(View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(84, View.MeasureSpec.EXACTLY))
        key.layout(0, 0, key.measuredWidth, key.measuredHeight)
    }

    private fun bodyRows(face: View): IntRange {
        val rendered = Bitmap.createBitmap(face.width, face.height, Bitmap.Config.ARGB_8888)
        return try {
            face.background.setBounds(0, 0, face.width, face.height)
            face.background.draw(Canvas(rendered))
            val rows = (0 until rendered.height).filter { Color.alpha(rendered.getPixel(rendered.width / 2, it)) >= 224 }
            rows.first()..rows.last()
        } finally {
            rendered.recycle()
        }
    }

    private fun keyWithShadow(file: File, hasContentMarkers: Boolean, scale: Int) {
        val width = 36 * scale
        val height = 44 * scale
        val patch = Bitmap.createBitmap(width + 2, height + 2, Bitmap.Config.ARGB_8888)
        for (y in 0 until height) for (x in 0 until width) {
            val body = x in 4 * scale until width - 4 * scale && y in 7 * scale until height - 13 * scale
            patch.setPixel(x + 1, y + 1, if (body) Color.WHITE else 0x44000000)
        }
        for (x in 11 * scale until width - 11 * scale) patch.setPixel(x + 1, 0, Color.BLACK)
        for (y in 14 * scale until height - 19 * scale) patch.setPixel(0, y + 1, Color.BLACK)
        if (hasContentMarkers) {
            for (x in 6 until width - 6) patch.setPixel(x + 1, height + 1, Color.BLACK)
            for (y in 9 until height - 16) patch.setPixel(width + 1, y + 1, Color.BLACK)
        }
        file.outputStream().use { patch.compress(Bitmap.CompressFormat.PNG, 100, it) }
        patch.recycle()
    }

    private fun importTheme(archive: ByteArray) =
        ThemeFilesManager.importTheme(archive.inputStream(), "nine-patch-test")

    private fun sourceImage(centerColor: Int = Color.RED): ByteArray {
        val markers = Bitmap.createBitmap(5, 5, Bitmap.Config.ARGB_8888)
        for (y in 1..3) for (x in 1..3) markers.setPixel(x, y, Color.BLUE)
        markers.setPixel(2, 2, centerColor)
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
