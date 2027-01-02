/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.input.RecentInput
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestShadow
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class])
class WebDavSyncWorkerTest {
    @Test fun restoredPasswordMustBeReenteredInsteadOfSendingAnEmptySecret() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val preferences = WebDavSyncPreferences(context)
        val server = WebDavConfig("https://example.org/", "sync", "person", "")
        preferences.save(server)
        preferences.saveSchedule(WebDavSchedule(enabled = true))
        preferences.nextSyncAt = 42L
        try {
            // An intentional empty password is valid. An unreadable restored secret isn't.
            assertEquals(server, server.withSavedPassword(preferences.load()))
            val storage = context.getSharedPreferences("webdav_sync", Context.MODE_PRIVATE)
            storage.edit().putString("password", "AQID").apply()
            val restored = requireNotNull(preferences.load())
            assertTrue(restored.passwordUnavailable)
            assertNull(server.withSavedPassword(restored))
            val corrected = server.copy(password = "new-password")
            assertEquals(corrected, corrected.withSavedPassword(restored))
            val worker = TestListenableWorkerBuilder.from(context, WebDavSyncWorker::class.java).build()
            val result = worker.doWork() as ListenableWorker.Result.Failure
            assertEquals(context.getString(R.string.webdav_password_unavailable), result.outputData.getString(WebDavSyncWorker.OUT_ERROR))
            assertEquals(42L, preferences.nextSyncAt)
            assertEquals("AQID", storage.getString("password", null))
        } finally {
            preferences.clearConnection()
        }
    }

    @Test fun recentTypingDefersScheduledSyncBeforeOpeningTheEngineOrMovingTheDeadline() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val preferences = WebDavSyncPreferences(context)
        preferences.save(WebDavConfig("https://example.org/", "sync", "", ""))
        preferences.saveSchedule(WebDavSchedule(enabled = true))
        preferences.nextSyncAt = 42L
        val worker = TestListenableWorkerBuilder.from(context, WebDavSyncWorker::class.java).build()
        val previous = ReflectionHelpers.getStaticField<Long>(RecentInput::class.java, "lastInteraction")
        try {
            RecentInput.mark()
            assertTrue(worker.doWork() is ListenableWorker.Result.Retry)
            assertEquals(42L, preferences.nextSyncAt)
        } finally {
            ReflectionHelpers.setStaticField(RecentInput::class.java, "lastInteraction", previous)
            preferences.clearConnection()
        }
    }
}
