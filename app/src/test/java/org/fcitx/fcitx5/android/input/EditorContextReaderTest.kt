/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input

import android.view.View
import android.view.KeyEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.text.InputType
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 35], application = android.app.Application::class, manifest = Config.NONE)
class EditorContextReaderTest {
    @Test fun initialWindowIsBoundedAndInvalidatedWithoutReadingSelectedText() = runBlocking {
        val reader = EditorContextReader()
        val connection = object : BaseInputConnection(View(RuntimeEnvironment.getApplication()), false) {
            override fun getTextBeforeCursor(length: Int, flags: Int): CharSequence = error("unexpected read")
            override fun getTextAfterCursor(length: Int, flags: Int): CharSequence = error("unexpected read")
        }
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 50
            initialSelEnd = 50
            setInitialSurroundingText("a".repeat(50) + "b".repeat(50))
        }
        val sample = reader.capture(this, 5, connection, 50, 50, info) { true }
        assertEquals("a".repeat(32), sample.text?.before)
        assertEquals("b".repeat(32), sample.text?.after)
        assertSame(sample, reader.capture(this, 5, connection, 50, 50) { true })
        val range = reader.capture(this, 5, connection, 0, 200_000) { true }
        assertNull(sample.text)
        assertEquals(InputEditorContext.Selection.Range, range.selection)
        assertNull(range.text?.before)
        assertNull(range.text?.after)
        assertNotEquals(range.id, sample.id)
        reader.invalidate()
        assertNull(range.text)
        assertNull(reader.existing(5, connection))
    }

    @Test fun sameCoordinatesOnAnotherConnectionInvalidateThePreviousTicket() = runBlocking {
        val reader = EditorContextReader()
        val view = View(RuntimeEnvironment.getApplication())
        val first = BaseInputConnection(view, false)
        val second = BaseInputConnection(view, false)
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 3
            initialSelEnd = 3
            setInitialSurroundingText("abc")
        }
        val old = reader.capture(this, 5, first, 3, 3, info) { true }
        assertEquals("abc", old.text?.before)
        assertNull(reader.existing(5, second))
        assertNull(old.text)
        val range = reader.capture(this, 5, second, 3, 4) { true }
        assertNotEquals(range.id, reader.capture(this, 5, second, 3, 5) { true }.id)
        assertNull(range.text)
    }

    @Test fun forwardedDeleteInvalidatesTextEvenWhenTheCaretDoesNotMove() = runBlocking {
        val reader = EditorContextReader()
        val connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), false)
        fun read(value: String): InputEditorContext {
            val info = EditorInfo().apply {
                inputType = InputType.TYPE_CLASS_TEXT
                initialSelStart = 1
                initialSelEnd = 1
                setInitialSurroundingText(value)
            }
            return reader.capture(this, 5, connection, 1, 1, info) { true }
        }
        val original = read("abc")
        assertEquals("bc", original.text?.after)
        reader.onForwardedKey(KeyEvent.KEYCODE_SHIFT_LEFT)
        assertSame(original, reader.existing(5, connection))
        reader.onForwardedKey(KeyEvent.KEYCODE_FORWARD_DEL)
        assertNull(original.text)
        val next = read("ac")
        assertNotEquals(original.id, next.id)
        assertEquals("c", next.text?.after)
    }

    @Test fun staleBackgroundReplyDropsTheSampleWhenEditorAccessEnds() = runBlocking {
        val reader = EditorContextReader()
        val connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), false)
        val sample = coroutineScope { reader.capture(this, 5, connection, 0, 0) { false } }
        assertNull(sample.text)
        assertNull(reader.existing(5, connection))
    }

    @Test fun textBoundariesNeverKeepHalfOfASupplementaryCharacter() {
        val left = "a".repeat(31)
        val right = "b".repeat(31)
        val text = EditorContextReader.bounded("😀" + left, right + "😀", 33)
        assertEquals(left, text.before)
        assertEquals(right, text.after)
        assertNull(EditorContextReader.bounded(null, "", 5).before)
        assertNull(EditorContextReader.bounded("", "abc", 5).before)
        assertEquals("", EditorContextReader.bounded(null, null, 0).before)
        assertEquals("", EditorContextReader.bounded(null, "", 5).after)
    }
}
