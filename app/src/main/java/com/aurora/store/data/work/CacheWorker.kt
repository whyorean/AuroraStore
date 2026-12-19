/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy.KEEP
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.DownloadDao
import com.aurora.store.util.PathUtil
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit.HOURS
import java.util.concurrent.TimeUnit.MINUTES
import kotlin.time.DurationUnit
import kotlin.time.toDuration
import kotlinx.coroutines.flow.first

/**
 * A periodic worker to automatically clear the old downloads cache periodically.
 */
@HiltWorker
class CacheWorker @AssistedInject constructor(
    private val downloadDao: DownloadDao,
    @Assisted private val context: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val TAG = "CleanCacheWorker"
        private const val CLEAN_CACHE_WORKER = "CLEAN_CACHE_WORKER"

        /**
         * Schedules the automated cache cleanup
         * @param context Current [Context]
         * @see [CacheWorker]
         */
        fun scheduleAutomatedCacheCleanup(context: Context) {
            val periodicWorkRequest = PeriodicWorkRequestBuilder<CacheWorker>(
                repeatInterval = 1,
                repeatIntervalTimeUnit = HOURS,
                flexTimeInterval = 30,
                flexTimeIntervalUnit = MINUTES
            ).build()

            Log.i(TAG, "Scheduling periodic cache cleanup!")
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(CLEAN_CACHE_WORKER, KEEP, periodicWorkRequest)
        }
    }

    /**
     * Duration to cache files, defaults to 6 hours
     */
    private val cacheDuration = 6.toDuration(DurationUnit.HOURS)

    override suspend fun doWork(): Result {
        Log.i(TAG, "Cleaning cache")

        // Files for downloads that are still in-flight or downloaded & awaiting install
        // must be protected from the age-based purge, otherwise a download the user hasn't
        // installed yet (e.g. they missed the system prompt) would lose its files and have
        // to be re-downloaded. Keyed by packageName -> versionCode.
        val downloads = runCatching { downloadDao.downloads().first() }.getOrElse {
            // Not knowing what is in flight, nothing may be purged: failing open would delete the
            // directories of running downloads older than the cache duration
            Log.e(TAG, "Failed to read downloads, skipping this cleanup", it)
            return Result.retry()
        }
        val (pending, settled) = downloads.partition {
            it.isActive ||
                it.status in DownloadStatus.installable ||
                it.status == DownloadStatus.INSTALLING
        }
        val protectedVersions = pending.map { it.packageName to it.versionCode }.toSet()

        settled.forEach { download ->
            PathUtil.getObbPartials(download.packageName).forEach { it.deleteIfOld() }
        }

        PathUtil.getOldDownloadDirectories(context).filter { it.exists() }.forEach { dir ->
            // Downloads
            Log.i(TAG, "Deleting old unused download directory: $dir")
            dir.deleteRecursively()
        }

        PathUtil.getDownloadDirectory(context).listFiles()?.forEach { download ->
            // com.example.app
            // Delete if the download directory is empty
            if (download.listFiles().isNullOrEmpty()) {
                Log.i(TAG, "Removing empty download directory for ${download.name}")
                download.deleteRecursively()
                return@forEach
            }

            download.listFiles().orEmpty().forEach { versionCode ->
                // 20240325
                val isProtected = (download.name to versionCode.name.toLongOrNull()) in
                    protectedVersions
                if (versionCode.listFiles().isNullOrEmpty()) {
                    // Purge empty non-accessible directory
                    Log.i(TAG, "Removing empty directory for ${download.name}, ${versionCode.name}")
                    versionCode.deleteRecursively()
                } else if (isProtected) {
                    Log.i(TAG, "Keeping ${download.name} (${versionCode.name}); install pending")
                } else {
                    versionCode.deleteIfOld()
                }
            }
        }

        return Result.success()
    }

    /**
     * Deletes the file if it's older than $[cacheDuration]
     */
    private fun File.deleteIfOld() {
        val elapsedTime = Calendar.getInstance().timeInMillis - this.lastModified()
        if (elapsedTime.toDuration(DurationUnit.MILLISECONDS) > cacheDuration) {
            Log.i(TAG, "Removing $this older than ${cacheDuration.inWholeHours} hours")
            this.deleteRecursively()
        }
    }
}
