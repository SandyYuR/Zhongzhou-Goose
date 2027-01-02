/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input

import android.os.Build
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** A key ticket can observe an updated read for its own caret, never a newer location. */
internal class InputEditorContext(val generation: Long, val id: Long, val selection: Selection) :
    AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<InputEditorContext>
    enum class Selection { Unknown, Caret, Range }

    // Do not expose editor content in data-class or coroutine diagnostics.
    class Text(val before: String?, val after: String?) {
        val identity = Any()
    }
    @Volatile var text: Text? = Text(null, null)
}

/** Owned by the IME main thread. The native owner never waits for editor IPC. */
internal class EditorContextReader {
    private var request: Job? = null
    private var continuity = 1L
    private var current: InputEditorContext? = null
    private var source: InputConnection? = null
    private var selectionStart = -1
    private var selectionEnd = -1

    fun existing(generation: Long, connection: InputConnection): InputEditorContext? {
        if (current != null && (current?.generation != generation || source !== connection)) invalidate()
        return current
    }

    // Forward delete and replacement shortcuts can edit text without moving the caret.
    fun onForwardedKey(keyCode: Int) {
        if (current != null && !KeyEvent.isModifierKey(keyCode)) invalidate()
    }

    fun invalidate(discontinuity: Boolean = true) {
        if (discontinuity) continuity++
        request?.cancel()
        request = null
        current?.text = null
        current = null
        source = null
    }

    fun capture(
        scope: CoroutineScope, generation: Long, connection: InputConnection, start: Int, end: Int,
        initial: EditorInfo? = null, stillCurrent: () -> Boolean,
    ): InputEditorContext {
        val selection = when {
            start < 0 || end < 0 -> InputEditorContext.Selection.Unknown
            start == end -> InputEditorContext.Selection.Caret
            else -> InputEditorContext.Selection.Range
        }
        existing(generation, connection)?.let {
            if (start == selectionStart && end == selectionEnd) return it
            invalidate()
        }
        source = connection
        selectionStart = start
        selectionEnd = end
        val sample = InputEditorContext(generation, continuity, selection)
        current = sample
        // A selection can be the entire document. Only its presence is relevant to EVO.
        if (selection != InputEditorContext.Selection.Caret) return sample
        val info = initial?.takeIf { it.initialSelStart == start && it.initialSelEnd == end }
        val known = try {
            bounded(info?.getInitialTextBeforeCursor(WINDOW, 0), info?.getInitialTextAfterCursor(WINDOW, 0), start)
        } catch (_: RuntimeException) {
            // An editor may supply an inconsistent initial selection and text window.
            bounded(null, null, start)
        }
        sample.text = known
        if (known.before != null && known.after != null) return sample
        request = scope.launch {
            val content = try {
                withContext(reader) { read(connection, start, known) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                // Some host editors reject surrounding-text requests.
                null
            }
            if (current !== sample) return@launch
            if (!stillCurrent()) invalidate()
            else if (content != null) sample.text = content
        }
        return sample
    }

    private suspend fun read(
        connection: InputConnection, expected: Int, known: InputEditorContext.Text,
    ): InputEditorContext.Text? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val result = connection.getSurroundingText(WINDOW, WINDOW, 0)
            if (result != null) {
                val caret = result.selectionStart
                if (caret != result.selectionEnd || caret !in 0..result.text.length ||
                    result.offset >= 0 && result.offset.toLong() + caret != expected.toLong()) return null
                return bounded(
                    known.before ?: result.text.subSequence((caret - WINDOW).coerceAtLeast(0), caret),
                    known.after ?: result.text.subSequence(caret, caret + minOf(WINDOW, result.text.length - caret)),
                    expected,
                )
            }
        }
        currentCoroutineContext().ensureActive()
        val before = known.before ?: connection.getTextBeforeCursor(WINDOW, 0)
        currentCoroutineContext().ensureActive()
        return bounded(before, known.after ?: connection.getTextAfterCursor(WINDOW, 0), expected)
    }

    companion object {
        private const val WINDOW = 32
        private val reader = Dispatchers.IO.limitedParallelism(1)

        internal fun bounded(before: CharSequence?, after: CharSequence?, start: Int): InputEditorContext.Text {
            // Only an empty slice at the actual start confirms a left document boundary.
            val left = if (start == 0) "" else before?.takeLast(WINDOW)?.toString()
                ?.trimStart(Char::isLowSurrogate)?.trimEnd(Char::isHighSurrogate)?.ifEmpty { null }
            val right = after?.take(WINDOW)?.toString()?.let {
                if (it.isEmpty()) "" else it.trimStart(Char::isLowSurrogate).trimEnd(Char::isHighSurrogate).ifEmpty { null }
            }
            return InputEditorContext.Text(left, right)
        }
    }
}
