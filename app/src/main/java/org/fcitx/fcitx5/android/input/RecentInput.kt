/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.input

import android.os.SystemClock

/** Only the last interaction time is needed to delay automatic maintenance. */
internal object RecentInput {
    private const val IDLE_MILLIS = 30_000L
    @Volatile private var lastInteraction = -IDLE_MILLIS

    fun mark() {
        lastInteraction = SystemClock.elapsedRealtime()
    }

    fun isBusy() = SystemClock.elapsedRealtime() - lastInteraction < IDLE_MILLIS

    // User-requested downloads only need to avoid the gap between adjacent keystrokes.
    fun isTyping() = SystemClock.elapsedRealtime() - lastInteraction < 1_500L
}
