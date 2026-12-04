/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.NinePatch
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.LruCache
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object ThemeSurfaceImage {
    private const val MAX_DIMENSION = 2048
    private const val MAX_BYTES = 16 * 1024 * 1024
    private const val CHUNK_HEADER_BYTES = 32
    private const val NO_COLOR = 1

    private data class Image(val bitmap: Bitmap, val patch: NinePatch? = null)

    private val cache = object : LruCache<String, Image>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Image) = value.bitmap.allocationByteCount
    }

    fun validate(file: File) {
        val image = decode(file)
        image.bitmap.recycle()
    }

    private fun load(path: String): Image? = runCatching {
        val file = File(path)
        val key = "$path:${file.lastModified()}:${file.length()}"
        cache[key] ?: decode(file).also { cache.put(key, it) }
    }.getOrNull()

    fun isNinePatch(path: String): Boolean = load(path)?.patch != null

    fun drawable(path: String, useNinePatch: Boolean = true): Drawable? {
        val image = load(path) ?: return null
        if (!useNinePatch && image.patch != null) return null
        // The view owns its layout and padding. The image only draws into its bounds.
        return object : Drawable() {
            private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            override fun draw(canvas: Canvas) {
                val patch = image.patch
                if (patch == null) {
                    canvas.drawBitmap(image.bitmap, null, bounds, paint)
                } else {
                    patch.draw(canvas, bounds, paint)
                }
            }
            override fun setAlpha(alpha: Int) {
                paint.alpha = alpha
                invalidateSelf()
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                paint.colorFilter = colorFilter
                invalidateSelf()
            }
            @Deprecated("Deprecated in Drawable")
            override fun getOpacity() = PixelFormat.TRANSLUCENT
        }
    }

    private fun decode(file: File): Image {
        require(file.isFile && file.length() in 1..MAX_BYTES.toLong()) { "Invalid PNG size" }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        require(options.outMimeType == "image/png" &&
            options.outWidth in 1..MAX_DIMENSION && options.outHeight in 1..MAX_DIMENSION) {
            "Expected a PNG with width and height at most $MAX_DIMENSION pixels"
        }
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }) ?: error("Cannot decode theme PNG")
        bitmap.density = Bitmap.DENSITY_NONE
        val chunk = bitmap.ninePatchChunk
        if (chunk != null) {
            require(validChunk(chunk, bitmap.width, bitmap.height)) { "Invalid compiled nine-patch" }
            return Image(bitmap, NinePatch(bitmap, chunk))
        }
        if (!file.name.endsWith(".9.png", ignoreCase = true)) return Image(bitmap)

        try {
            val width = bitmap.width - 2
            val height = bitmap.height - 2
            require(width > 0 && height > 0) { "Nine-patch needs a one-pixel marker border" }
            val corner = bitmap.getPixel(0, 0)
            require(Color.alpha(corner) == 0 || corner == Color.WHITE) { "Invalid nine-patch border" }
            for (x in listOf(0, width + 1)) {
                for (y in listOf(0, height + 1)) {
                    val pixel = bitmap.getPixel(x, y)
                    require(pixel == corner || (Color.alpha(pixel) == 0 && Color.alpha(corner) == 0)) {
                        "Invalid nine-patch corner"
                    }
                }
            }
            val horizontal = markers(width, corner) { bitmap.getPixel(it + 1, 0) }
            val vertical = markers(height, corner) { bitmap.getPixel(0, it + 1) }
            require(horizontal.isNotEmpty() && vertical.isNotEmpty()) { "Nine-patch is missing stretch markers" }
            val contentX = markers(width, corner, true) { bitmap.getPixel(it + 1, height + 1) }
            val contentY = markers(height, corner, true) { bitmap.getPixel(width + 1, it + 1) }
            require(contentX.size <= 2 && contentY.size <= 2) { "Invalid nine-patch content markers" }
            val x = contentX.ifEmpty { horizontal }
            val y = contentY.ifEmpty { vertical }
            val colors = segmentCount(horizontal, width) * segmentCount(vertical, height)
            require(horizontal.size <= 254 && vertical.size <= 254 && colors <= 255) {
                "Nine-patch has too many regions"
            }
            val serialized = ByteBuffer
                .allocate(CHUNK_HEADER_BYTES + 4 * (horizontal.size + vertical.size + colors))
                .order(ByteOrder.nativeOrder())
                .put(1).put(horizontal.size.toByte()).put(vertical.size.toByte()).put(colors.toByte())
                .putInt(0).putInt(0)
                .putInt(x.first()).putInt(width - x.last())
                .putInt(y.first()).putInt(height - y.last())
                .putInt(0)
            horizontal.forEach { serialized.putInt(it) }
            vertical.forEach { serialized.putInt(it) }
            repeat(colors) { serialized.putInt(NO_COLOR) }
            val cropped = Bitmap.createBitmap(bitmap, 1, 1, width, height)
            return Image(cropped, NinePatch(cropped, serialized.array()))
        } finally {
            bitmap.recycle()
        }
    }

    private fun markers(size: Int, corner: Int, allowOptical: Boolean = false, pixel: (Int) -> Int): List<Int> =
        buildList {
            var previous = false
            repeat(size) { index ->
                val color = pixel(index)
                val marked = color == Color.BLACK
                require(marked || color == corner || (Color.alpha(color) == 0 && Color.alpha(corner) == 0) ||
                    (allowOptical && color == Color.RED)) { "Invalid nine-patch marker" }
                if (marked != previous) add(index)
                previous = marked
            }
            if (previous) add(size)
        }

    private fun segmentCount(divisions: List<Int>, size: Int): Int =
        divisions.size + 1 - (if (divisions.first() == 0) 1 else 0) -
            (if (divisions.last() == size) 1 else 0)

    private fun validChunk(chunk: ByteArray, width: Int, height: Int): Boolean {
        if (chunk.size < CHUNK_HEADER_BYTES || !NinePatch.isNinePatchChunk(chunk)) return false
        val xCount = chunk[1].toInt() and 0xff
        val yCount = chunk[2].toInt() and 0xff
        val colors = chunk[3].toInt() and 0xff
        if (xCount < 2 || yCount < 2 || xCount % 2 != 0 || yCount % 2 != 0 ||
            chunk.size != CHUNK_HEADER_BYTES + 4 * (xCount + yCount + colors)) return false
        val data = ByteBuffer.wrap(chunk).order(ByteOrder.nativeOrder())
        data.position(CHUNK_HEADER_BYTES)
        val x = List(xCount) { data.int }
        val y = List(yCount) { data.int }
        fun validDivisions(values: List<Int>, size: Int) =
            values.first() >= 0 && values.last() <= size && values.zipWithNext().all { (a, b) -> a < b }
        return validDivisions(x, width) && validDivisions(y, height) &&
            colors == segmentCount(x, width) * segmentCount(y, height)
    }
}
