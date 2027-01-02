/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data.webdav

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.RimeUserDataSyncDeferred
import org.fcitx.fcitx5.android.input.RecentInput
import timber.log.Timber

/**
 * WebDAV sync run by [WebDavSyncScheduler], either as the periodic background job or as a manual
 * one-shot that keeps running after the settings page is closed and shows its progress in a
 * foreground notification.
 */
class WebDavSyncWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    private var lastForegroundUpdate = 0L
    private val preferences by lazy { WebDavSyncPreferences(applicationContext) }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(0, 0, "")

    override suspend fun doWork(): Result = syncMutex.withLock {
        val manual = inputData.getBoolean(MANUAL, false)
        val schedule = preferences.loadSchedule()
        if (!manual && !schedule.enabled) return@withLock Result.success()
        try {
            val config = preferences.load()
            check(config != null && config.isValid()) { applicationContext.getString(R.string.webdav_sync_invalid_url) }
            check(!config.passwordUnavailable) { applicationContext.getString(R.string.webdav_password_unavailable) }
            if (manual) runCatching { setForeground(foregroundInfo(0, 0, "")) }
            checkIdle(manual)
            reportRimePhase(manual)
            var history: WebDavSyncStateStore? = null
            WebDavRimeSync.withSyncSession(whenIdle = true, deferRecentInput = !manual, beforeExport = { target ->
                val file = WebDavSyncStateStore.fileForTarget(applicationContext.filesDir, config, target)
                // Older queued manual requests have no target. Never silently redirect them.
                check((!manual || file.name == inputData.getString(TARGET)) && preferences.load() == config) {
                    applicationContext.getString(R.string.webdav_sync_target_changed)
                }
                history = WebDavSyncStateStore(file)
                checkIdle(manual)
            }) { target, synchronizeAgain ->
                val state = checkNotNull(history) {
                    applicationContext.getString(R.string.webdav_sync_no_local_dir)
                }
                val result = syncAndRecord(state, config, target, manual, synchronizeAgain)
                // A denied lease, cancellation or an input deferral must leave preferences alone.
                currentCoroutineContext().ensureActive()
                if (!manual && schedule == preferences.loadSchedule()) {
                    preferences.finishScheduledRun(schedule.nextRunAt(System.currentTimeMillis()))
                }
                result
            }
        } catch (_: RimeUserDataSyncDeferred) {
            // A retry must not move the deadline, lose a pending merge or overwrite the last result.
            return@withLock Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            reportFailure(manual, e)
        }
    }

    private fun checkIdle(manual: Boolean) {
        if (!manual && RecentInput.isBusy()) throw RimeUserDataSyncDeferred()
    }

    /** Record both success and failure while withSyncSession still excludes backup and restore. */
    private suspend fun syncAndRecord(
        state: WebDavSyncStateStore,
        config: WebDavConfig,
        target: WebDavRimeSync.Target?,
        manual: Boolean,
        synchronizeAgain: suspend (Boolean) -> WebDavRimeSync.Target?
    ): Result {
        val outcome = try {
            check(target != null && (target.root.isDirectory || target.root.mkdirs())) {
                applicationContext.getString(R.string.webdav_sync_no_local_dir)
            }
            val engine = WebDavSyncEngine(config, target.root, target.syncId, state)
            val transfers = mirror(engine, manual)
            if (state.load().pendingMerge) {
                reportRimePhase(manual)
                checkIdle(manual)
                check(synchronizeAgain(true) == target) {
                    applicationContext.getString(R.string.webdav_sync_merge_failed)
                }
                state.markMerged()
            }
            currentCoroutineContext().ensureActive()
            state.recordResult(manual, transfers)
            transfers
        } catch (e: Exception) {
            if (e is CancellationException || e is RimeUserDataSyncDeferred) throw e
            currentCoroutineContext().ensureActive()
            runCatching { state.recordResult(manual, null) }
                .onFailure { Timber.w(it, "Failed to record WebDAV result") }
            return reportFailure(manual, e)
        }
        return reportOutcome(manual, outcome)
    }

    private suspend fun reportRimePhase(manual: Boolean) {
        runCatching { setProgress(workDataOf(PROGRESS_PHASE to PHASE_RIME)) }
        if (manual) runCatching { setForeground(rimeForegroundInfo()) }
    }

    private suspend fun mirror(engine: WebDavSyncEngine, manual: Boolean) = coroutineScope {
        runCatching { setProgress(workDataOf(PROGRESS_PHASE to PHASE_MIRROR)) }
        if (manual) runCatching { setForeground(foregroundInfo(0, 0, "")) }
        val progress = Channel<Progress>(Channel.CONFLATED)
        val pump = launch {
            for (event in progress) {
                runCatching {
                    setProgress(workDataOf(PROGRESS_DONE to event.done, PROGRESS_TOTAL to event.total, PROGRESS_ITEM to event.path))
                }
                if (!manual) continue
                val now = SystemClock.elapsedRealtime()
                if (now - lastForegroundUpdate < FOREGROUND_UPDATE_INTERVAL_MS && event.done < event.total) continue
                lastForegroundUpdate = now
                runCatching { setForeground(foregroundInfo(event.done, event.total, event.path)) }
            }
        }
        try {
            engine.run { done, total, path -> progress.trySend(Progress(done, total, path)) }
        } finally {
            progress.close()
            pump.join()
        }
    }

    private fun reportOutcome(
        manual: Boolean,
        outcome: WebDavSyncEngine.Outcome
    ): Result {
        val context = applicationContext
        val noChanges = outcome.total == 0 && outcome.failures.isEmpty()
        val error = outcome.failures.take(MAX_ERROR_ITEMS).joinToString("\n").take(2_000)
        if (manual || preferences.notifyOnResult) {
            val partial = outcome.failures.isNotEmpty()
            val title = if (partial) R.string.webdav_notify_partial_title else R.string.webdav_notify_result_title
            val text = when {
                partial -> context.getString(
                    R.string.webdav_notify_partial_text, outcome.uploaded, outcome.downloaded, outcome.failures.size, error
                )
                noChanges -> context.getString(R.string.webdav_sync_nothing)
                else -> context.getString(R.string.webdav_notify_result_text, outcome.uploaded, outcome.downloaded)
            }
            WebDavNotifications.showResult(context, context.getString(title), text)
        }
        val data = workDataOf(
            OUT_UPLOADED to outcome.uploaded,
            OUT_DOWNLOADED to outcome.downloaded,
            OUT_CONFLICTS to outcome.conflicts.size,
            OUT_EMPTY to noChanges,
            OUT_UNCHANGED to outcome.unchanged,
            OUT_FAILED to outcome.failures.size,
            OUT_ERROR to error
        )
        return if (outcome.failures.isEmpty()) Result.success(data) else Result.failure(data)
    }

    private fun reportFailure(manual: Boolean, error: Exception): Result {
        Timber.w(error, "WebDAV sync failed")
        val message = error.message?.takeIf { it.isNotBlank() }?.take(2_000) ?: error.javaClass.simpleName
        if (manual || preferences.notifyOnResult) {
            WebDavNotifications.showResult(
                applicationContext,
                applicationContext.getString(R.string.webdav_notify_failed_title),
                message
            )
        }
        return Result.failure(workDataOf(OUT_ERROR to message))
    }

    private fun foregroundInfo(done: Int, total: Int, item: String): ForegroundInfo =
        wrapForeground(WebDavNotifications.progress(applicationContext, done, total, item))

    private fun rimeForegroundInfo(): ForegroundInfo =
        wrapForeground(
            WebDavNotifications.phase(
                applicationContext,
                applicationContext.getString(R.string.webdav_sync_rime_sync)
            )
        )

    private fun wrapForeground(notification: android.app.Notification): ForegroundInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                WebDavNotifications.PROGRESS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(WebDavNotifications.PROGRESS_NOTIFICATION_ID, notification)
        }

    private data class Progress(val done: Int, val total: Int, val path: String)

    companion object {
        const val MANUAL = "manual"
        const val TARGET = "target"
        const val PROGRESS_DONE = "done"
        const val PROGRESS_TOTAL = "total"
        const val PROGRESS_ITEM = "item"
        const val PROGRESS_PHASE = "phase"
        const val PHASE_RIME = "rime"
        const val PHASE_MIRROR = "mirror"
        const val OUT_UPLOADED = "uploaded"
        const val OUT_DOWNLOADED = "downloaded"
        const val OUT_CONFLICTS = "conflicts"
        const val OUT_FAILED = "failed"
        const val OUT_ERROR = "error"
        const val OUT_EMPTY = "empty"
        const val OUT_UNCHANGED = "unchanged"
        private const val FOREGROUND_UPDATE_INTERVAL_MS = 400L
        private const val MAX_ERROR_ITEMS = 3
        internal val syncMutex = Mutex()
    }
}
