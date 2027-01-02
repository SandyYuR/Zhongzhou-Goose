/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.behavior.webdav

import android.content.Context
import android.os.Looper
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.descendants
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputLayout
import org.fcitx.fcitx5.android.FcitxApplication
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.webdav.WebDavConfig
import org.fcitx.fcitx5.android.data.webdav.WebDavSchedule
import org.fcitx.fcitx5.android.data.webdav.WebDavSecretStore
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncPreferences
import org.fcitx.fcitx5.android.data.webdav.WebDavSyncScheduler
import org.fcitx.fcitx5.android.testing.FcitxDaemonTestShadow
import org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.EditorApplicationShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowDialog
import java.util.concurrent.TimeUnit

@Implements(WebDavSecretStore::class, isInAndroidSdk = false)
internal class RestoredWebDavSecretShadow {
    @Implementation fun encrypt(plain: String): String {
        check(plain == "replacement")
        return "new-device-secret"
    }

    @Implementation fun decrypt(encoded: String): String? = if (encoded == "new-device-secret") "replacement" else null
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FcitxApplication::class,
    shadows = [EditorApplicationShadow::class, FcitxDaemonTestShadow::class, RestoredWebDavSecretShadow::class])
class WebDavSyncActivityTest {
    private fun periodicWork() = WorkManager.getInstance(RuntimeEnvironment.getApplication())
        .getWorkInfosForUniqueWork(WebDavSyncScheduler.WORK_NAME).get(5, TimeUnit.SECONDS)
        .filterNot { it.state.isFinished }

    private fun awaitScheduledWork() {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (periodicWork().isEmpty()) {
            check(System.nanoTime() < deadline) { "Missing WebDAV periodic request" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    @Test fun aRestoredUsableConnectionRecoversItsMissingPeriodicRequest() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = WebDavSyncPreferences(context)
        preferences.save(WebDavConfig("https://saved.example/dav/", "sync", "", ""))
        preferences.saveSchedule(WebDavSchedule(enabled = true, intervalMinutes = 90))
        val deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(40)
        preferences.nextSyncAt = deadline
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        try {
            WebDavSyncScheduler.ensureScheduled(context)
            awaitScheduledWork()
            val work = periodicWork().single()
            assertEquals(TimeUnit.MINUTES.toMillis(90), work.periodicityInfo?.repeatIntervalMillis)
            assertEquals(deadline, preferences.nextSyncAt)
        } finally {
            preferences.clearConnection()
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @Test fun savingAReplacementPasswordRestoresMissingWorkWithoutTogglingTheSchedule() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = WebDavSyncPreferences(context)
        preferences.save(WebDavConfig("https://saved.example/dav/", "sync", "alice", ""))
        preferences.saveSchedule(WebDavSchedule(enabled = true, intervalMinutes = 90))
        preferences.nextSyncAt = 1L
        context.getSharedPreferences("webdav_sync", Context.MODE_PRIVATE).edit()
            .putString("password", "old-device-secret").apply()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val controller = Robolectric.buildActivity(WebDavSyncActivity::class.java).setup()
        try {
            val root = controller.get().findViewById<ViewGroup>(android.R.id.content)
            assertTrue(requireNotNull(preferences.load()).passwordUnavailable)
            assertTrue(periodicWork().isEmpty())
            val password = root.descendants.filterIsInstance<TextInputLayout>()
                .single { it.hint.toString() == context.getString(R.string.webdav_sync_password_label) }
            requireNotNull(password.editText).setText("replacement")
            root.descendants.filterIsInstance<MaterialButton>()
                .single { it.text == context.getString(R.string.save) }.performClick()
            awaitScheduledWork()
            assertEquals("replacement", preferences.load()?.password)
            assertEquals(1, periodicWork().size)
            assertTrue(preferences.nextSyncAt > System.currentTimeMillis())
        } finally {
            controller.pause().stop().destroy()
            preferences.clearConnection()
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @Test fun recreationRestoresTheConnectionDraftWithoutThePasswordOrSavingIt() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = WebDavSyncPreferences(context)
        val saved = WebDavConfig("https://old.example/dav/", "saved", "alice", "")
        preferences.save(saved)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val controller = Robolectric.buildActivity(WebDavSyncActivity::class.java).setup()
        try {
            fun root() = controller.get().findViewById<ViewGroup>(android.R.id.content)
            fun field(label: Int) = requireNotNull(root().descendants.filterIsInstance<TextInputLayout>()
                .single { it.hint.toString() == context.getString(label) }.editText)
            val server = field(R.string.webdav_sync_server_label)
            server.setText("http://draft.example:8080/my%20dav/")
            server.onFocusChangeListener.onFocusChange(server, false)
            field(R.string.webdav_sync_remote_dir_label).setText("custom")
            field(R.string.webdav_sync_username_label).setText("bob")
            field(R.string.webdav_sync_password_label).setText("unsaved-password")
            controller.recreate()

            assertEquals("draft.example", field(R.string.webdav_sync_server_label).text.toString())
            assertEquals("8080", field(R.string.webdav_sync_port).text.toString())
            assertEquals("custom", field(R.string.webdav_sync_remote_dir_label).text.toString())
            assertEquals("bob", field(R.string.webdav_sync_username_label).text.toString())
            assertTrue(field(R.string.webdav_sync_password_label).text.isEmpty())
            assertTrue(root().descendants.filterIsInstance<TextView>().any {
                it.text.contains("http://draft.example:8080/my%20dav/custom/")
            })
            assertEquals(saved, preferences.load())
        } finally {
            controller.pause().stop().destroy()
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @Test fun pastedUrlKeepsItsPathAndPortHintThroughFocusChangeAndSave() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = WebDavSyncPreferences(context)
        val previous = WebDavConfig("https://old.example/dav/", "sync", "", "")
        prefs.save(previous)
        prefs.saveSchedule(WebDavSchedule(enabled = true))
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        WebDavSyncScheduler.apply(context, prefs.loadSchedule())
        val periodicId = periodicWork().single().id
        prefs.nextSyncAt = 1_234_567L
        val controller = Robolectric.buildActivity(WebDavSyncActivity::class.java).setup()
        try {
            val activity = controller.get()
            val root = activity.findViewById<ViewGroup>(android.R.id.content)
            fun field(label: Int) = root.descendants.filterIsInstance<TextInputLayout>()
                .single { it.hint.toString() == activity.getString(label) }
            val server = requireNotNull(field(R.string.webdav_sync_server_label).editText)
            val port = field(R.string.webdav_sync_port)
            val password = requireNotNull(field(R.string.webdav_sync_password_label).editText)
            assertEquals("443", port.placeholderText.toString())
            password.setText("typed-for-old-server")
            server.setText("http://new.example/custom%20path/")
            assertTrue(password.text.isEmpty())
            assertEquals("80", port.placeholderText.toString())
            server.onFocusChangeListener.onFocusChange(server, false)
            assertEquals("new.example", server.text.toString())
            assertTrue(port.editText!!.text.isEmpty())
            val url = "http://new.example/custom%20path/sync/"
            assertTrue(root.descendants.filterIsInstance<TextView>().any { it.text.contains(url) })
            controller.pause()
            assertEquals(previous, prefs.load())
            controller.resume()
            val save = root.descendants.filterIsInstance<MaterialButton>().single { it.text == activity.getString(R.string.save) }
            save.performClick()
            assertEquals(url, prefs.load()?.rootUrl)
            assertEquals(periodicId, periodicWork().single().id)
            assertEquals(1_234_567L, prefs.nextSyncAt)
            root.descendants.filterIsInstance<MaterialButton>()
                .single { it.text == activity.getString(R.string.webdav_clear_connection) }.performClick()
            val clear = ShadowDialog.getLatestDialog() as AlertDialog
            clear.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertNull(prefs.load())
            assertFalse(prefs.loadSchedule().enabled)
            assertEquals(0L, prefs.nextSyncAt)
            controller.pause()
        } finally {
            controller.stop().destroy()
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }
}
