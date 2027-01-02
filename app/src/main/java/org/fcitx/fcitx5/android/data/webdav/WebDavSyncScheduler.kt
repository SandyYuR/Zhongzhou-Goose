/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.FcitxApplication
import timber.log.Timber

/** Registers (or cancels) the periodic WebDAV sync job. */
object WebDavSyncScheduler {
    const val WORK_NAME = "webdav-sync-periodic"
    const val MANUAL_WORK_NAME = "webdav-sync-manual"

    /** Restore can bring back the preferences without the separate WorkManager database. */
    internal fun ensureScheduled(context: Context) {
        val application = context.applicationContext as FcitxApplication
        if (application.isDirectBootMode) return
        application.coroutineScope.launch(Dispatchers.IO) {
            try {
                val preferences = WebDavSyncPreferences(application)
                val schedule = preferences.loadSchedule()
                if (!schedule.enabled) return@launch
                val config = preferences.load() ?: return@launch
                if (!schedule.canRunWith(config)) return@launch
                val manager = WorkManager.getInstance(application)
                val existing = manager.getWorkInfosForUniqueWork(WORK_NAME).get()
                if (existing.any { !it.state.isFinished }) return@launch
                // Serialize with saving and clearing the connection on the UI thread.
                withContext(Dispatchers.Main.immediate) {
                    if (schedule == preferences.loadSchedule() && config == preferences.load()) {
                        apply(application, schedule, ExistingPeriodicWorkPolicy.KEEP)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Could not restore WebDAV periodic sync")
            }
        }
    }

    fun apply(
        context: Context,
        schedule: WebDavSchedule,
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
    ) {
        val manager = WorkManager.getInstance(context.applicationContext)
        val preferences = WebDavSyncPreferences(context.applicationContext)
        if (!schedule.enabled) {
            manager.cancelUniqueWork(WORK_NAME)
            preferences.nextSyncAt = 0L
            return
        }
        val daily = schedule.mode == WebDavSchedule.Mode.DAILY
        val now = System.currentTimeMillis()
        val next = preferences.nextSyncAt.takeIf { policy == ExistingPeriodicWorkPolicy.KEEP && it > now }
            ?: schedule.nextRunAt(now)
        val request = PeriodicWorkRequestBuilder<WebDavSyncWorker>(
            if (daily) 1L else schedule.normalizedIntervalMinutes.toLong(),
            if (daily) TimeUnit.DAYS else TimeUnit.MINUTES
        )
            .setInitialDelay(next - now, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        manager.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        preferences.nextSyncAt = next
    }

    /** One-shot sync started from the settings page; keeps running after the page is closed. */
    fun enqueueManual(context: Context, target: String): UUID {
        val request = OneTimeWorkRequestBuilder<WebDavSyncWorker>()
            .setInputData(workDataOf(WebDavSyncWorker.MANUAL to true, WebDavSyncWorker.TARGET to target))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(MANUAL_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        return request.id
    }

    fun cancelSync(context: Context) {
        val manager = WorkManager.getInstance(context.applicationContext)
        manager.cancelUniqueWork(MANUAL_WORK_NAME)
        manager.cancelUniqueWork(WORK_NAME)
    }

    fun manualWorkFlow(context: Context) =
        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(MANUAL_WORK_NAME)

    fun periodicWorkFlow(context: Context) =
        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(WORK_NAME)
}
