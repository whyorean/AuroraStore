/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.helper

import android.content.Context
import android.util.Log
import androidx.paging.PagingSource
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.aurora.gplayapi.model.App
import com.aurora.store.AuroraApp
import com.aurora.store.data.AccountRepository
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.DownloadGroup
import com.aurora.store.data.model.DownloadSortBy
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.DownloadDao
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.data.room.download.forVersion
import com.aurora.store.data.room.download.installTarget
import com.aurora.store.data.room.suite.ExternalApk
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.work.DownloadWorker
import com.aurora.store.util.NotificationUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.PathUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_METERED
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DownloadHelper"

internal fun downloadNetworkType(isAutomatic: Boolean, unmeteredOnly: Boolean): NetworkType =
    if (isAutomatic && unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

/**
 * The queued download to start next, in queue order but manual ones first: an automatic one
 * may wait for Wi-Fi, and would hold up everything queued behind it.
 */
/**
 * Whether [download] was left mid-install, its files there but its version not installed. A newer
 * version installed counts only for an older version the user approved.
 */
internal fun isStalledInstall(
    download: Download,
    installedVersionCode: Long,
    hasFiles: Boolean
): Boolean = download.status in setOf(DownloadStatus.COMPLETED, DownloadStatus.INSTALLING) &&
    hasFiles &&
    if (download.olderVersionApproval == OlderVersionApproval.NONE) {
        installedVersionCode < download.versionCode
    } else {
        installedVersionCode != download.versionCode
    }

internal fun nextQueued(downloads: List<Download>): Download? =
    downloads.filter { it.status == DownloadStatus.QUEUED }.minByOrNull { it.isAutomatic }

/**
 * Helper class to work with the [DownloadWorker].
 */
class DownloadHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val appInstaller: AppInstaller,
    private val accountRepository: AccountRepository
) {

    companion object {
        const val DOWNLOAD_WORKER = "DOWNLOAD_WORKER"
        const val PACKAGE_NAME = "PACKAGE_NAME"

        internal const val DOWNLOAD_APP = "DOWNLOAD_APP"
        internal const val DOWNLOAD_UPDATE = "DOWNLOAD_UPDATE"

        internal fun tagsToCancel(updatesOnly: Boolean): List<String> =
            if (updatesOnly) listOf(DOWNLOAD_UPDATE) else listOf(DOWNLOAD_APP, DOWNLOAD_UPDATE)
        const val VERSION_CODE = "VERSION_CODE"

        fun workName(packageName: String, versionCode: Long): String =
            "$DOWNLOAD_WORKER/$packageName/$versionCode"

        private val inFlight = setOf(
            DownloadStatus.QUEUED,
            DownloadStatus.PURCHASING,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.VERIFYING,
            DownloadStatus.COMPLETED,
            DownloadStatus.INSTALLING
        )
    }

    // Single stable StateFlow shared across consumers. Previously a `get()` accessor that
    // returned a new StateFlow on every read, which made `collectAsStateWithLifecycle` re-
    // collect on every recomposition and briefly replay the `emptyList()` initial value —
    // causing the Updates screen's per-item button to flicker between "Update" and "Cancel"
    // on every download tick.
    val downloadsList = downloadDao.downloads()
        .stateIn(AuroraApp.scope, SharingStarted.WhileSubscribed(), emptyList())

    fun pagedDownloads(sortBy: DownloadSortBy, ascending: Boolean): PagingSource<Int, Download> {
        val column = when (sortBy) {
            DownloadSortBy.DATE_DOWNLOADED -> "downloadedAt"
            DownloadSortBy.NAME -> "displayName COLLATE NOCASE"
            DownloadSortBy.SIZE -> "size"
        }
        val direction = if (ascending) "ASC" else "DESC"
        // Grouped first, so work in progress stays on top whatever the sort, and the list's
        // section headers each appear once
        val group = DownloadGroup.sqlOrder("downloadStatus")
        return downloadDao.pagedDownloads(
            SimpleSQLiteQuery(
                "SELECT * FROM download ORDER BY $group, $column $direction, packageName"
            )
        )
    }

    val pendingInstalls = downloadDao.pendingInstalls()
        .stateIn(AuroraApp.scope, SharingStarted.WhileSubscribed(), emptyList())

    /** One-shot read of the download of [packageName] at [versionCode], if any. */
    suspend fun getDownload(packageName: String, versionCode: Long): Download? =
        runCatching { downloadDao.getDownload(packageName, versionCode) }.getOrNull()

    suspend fun getDownloads(packageName: String): List<Download> =
        runCatching { downloadDao.getDownloads(packageName) }.getOrDefault(emptyList())

    /**
     * Whether [enqueue] would actually fetch files for [packageName] at [versionCode], rather
     * than install what an earlier download already left on disk.
     */
    suspend fun needsDownload(packageName: String, versionCode: Long): Boolean {
        val existing = getDownload(packageName, versionCode)
        return existing == null || !existing.canInstall(context)
    }

    /**
     * Removes failed download from the queue and starts observing for newly enqueued apps.
     */
    fun init() {
        AuroraApp.scope.launch {
            val downloads = downloadDao.downloads().firstOrNull() ?: emptyList()
            cancelFailedDownloads(downloads)
            finalizeStaleSelfUpdate(downloads)
            settleFinishedInstalls(downloads)
            recoverStalledInstalls(downloads)
        }.invokeOnCompletion {
            observeDownloads()
            observeInstalls()
        }
    }

    private suspend fun settleFinishedInstalls(downloads: List<Download>) {
        downloads.filter {
            it.packageName != context.packageName &&
                it.status in setOf(
                    DownloadStatus.COMPLETED,
                    DownloadStatus.AWAITING_INSTALL,
                    DownloadStatus.INSTALLING
                ) &&
                PackageUtil.getInstalledVersionCode(context, it.packageName) == it.versionCode
        }.forEach {
            Log.i(TAG, "${it.packageName} was installed while Aurora was away")
            downloadDao.updateStatus(it.packageName, it.versionCode, DownloadStatus.INSTALLED)
            if (it.olderVersionApproval != OlderVersionApproval.NONE) {
                downloadDao.clearOlderVersionApproval(it.packageName, it.versionCode)
            }
            WorkManager.getInstance(context)
                .cancelUniqueWork(workName(it.packageName, it.versionCode))
        }
    }

    private suspend fun recoverStalledInstalls(downloads: List<Download>) {
        downloads.filter {
            it.packageName != context.packageName &&
                isStalledInstall(
                    it,
                    PackageUtil.getInstalledVersionCode(context, it.packageName),
                    it.hasDownloadedFiles(context)
                )
        }.forEach {
            Log.i(TAG, "Recovering stalled install for ${it.packageName}")
            downloadDao.updateStatus(
                it.packageName,
                it.versionCode,
                DownloadStatus.AWAITING_INSTALL
            )
            WorkManager.getInstance(context)
                .cancelUniqueWork(workName(it.packageName, it.versionCode))
        }
    }

    /**
     * Finalizes a self-update download left dangling in [DownloadStatus.INSTALLING]. Replacing
     * the app's own APK kills the process before the installer's "installed" event can advance
     * the row, so on the next launch it would otherwise show as installing forever. Reaching
     * INSTALLING means the install was already committed, so mark it installed; if it actually
     * failed, the periodic update check re-offers and re-enqueues it.
     *
     * The worker is cancelled too: it never got to return a result either, so WorkManager would
     * keep re-running it on every launch, re-installing the app over itself each time.
     */
    private suspend fun finalizeStaleSelfUpdate(downloads: List<Download>) {
        downloads.firstOrNull {
            it.packageName == context.packageName && it.status == DownloadStatus.INSTALLING
        }?.let {
            Log.i(TAG, "Finalizing stale self-update install for ${it.packageName}")
            downloadDao.updateStatus(it.packageName, it.versionCode, DownloadStatus.INSTALLED)
            WorkManager.getInstance(context)
                .cancelUniqueWork(workName(it.packageName, it.versionCode))
        }
    }

    /**
     * Advances a download row through the installer phase so its history reflects whether the
     * app actually installed, not just that the bytes finished downloading:
     * - [InstallerEvent.Installing] moves a [DownloadStatus.COMPLETED] row to
     *   [DownloadStatus.INSTALLING];
     * - [InstallerEvent.Installed] marks it [DownloadStatus.INSTALLED] (kept so the user can
     *   still export the APK);
     * - [InstallerEvent.Failed] reverts an in-progress install to
     *   [DownloadStatus.AWAITING_INSTALL] so the downloaded files can be re-installed without
     *   re-downloading.
     *
     * With several versions of an app downloaded, the event is about the version now installed,
     * else the one last handed to the installer.
     */
    private fun observeInstalls() {
        AuroraApp.events.installerEvent.onEach { event ->
            val packageName = event.packageName
            val rows = getDownloads(packageName)
            val installed = if (event is InstallerEvent.Installed) {
                rows.forVersion(
                    packageName,
                    PackageUtil.getInstalledVersionCode(context, packageName)
                )
            } else {
                null
            }
            val existing = installed
                ?: rows.installTarget(packageName, InstallerBase.installingVersion(packageName))
                ?: return@onEach
            val versionCode = existing.versionCode
            when (event) {
                is InstallerEvent.Installing -> if (existing.status == DownloadStatus.COMPLETED) {
                    downloadDao.updateStatus(packageName, versionCode, DownloadStatus.INSTALLING)
                }

                is InstallerEvent.Installed -> {
                    if (existing.status != DownloadStatus.INSTALLED) {
                        downloadDao.updateStatus(packageName, versionCode, DownloadStatus.INSTALLED)
                    }
                    // Used up: installing this again later must not replace a newer version
                    if (existing.olderVersionApproval != OlderVersionApproval.NONE) {
                        downloadDao.clearOlderVersionApproval(packageName, versionCode)
                    }
                }

                is InstallerEvent.Failed -> if (
                    existing.status in setOf(
                        DownloadStatus.INSTALLING,
                        DownloadStatus.AWAITING_INSTALL
                    )
                ) {
                    downloadDao.updateStatusFailed(
                        packageName,
                        versionCode,
                        if (existing.hasDownloadedFiles(context)) {
                            DownloadStatus.AWAITING_INSTALL
                        } else {
                            DownloadStatus.COMPLETED
                        },
                        event.error?.takeUnless { event.cancelled }
                    )
                }

                else -> {}
            }
        }.launchIn(AuroraApp.scope)
    }

    private fun observeDownloads() {
        downloadDao.downloads().onEach { list ->
            try {
                // Serialize downloads: only start the next queued item once nothing else is
                // actively purchasing/downloading/verifying. Previously this only checked for
                // DOWNLOADING, so a worker in PURCHASING/VERIFYING didn't count and a second
                // download could start concurrently and clobber the shared notification.
                if (list.none { it.status in DownloadStatus.processing }) {
                    nextQueued(list)
                        ?.let { queuedDownload ->
                            Log.i(TAG, "Enqueued download worker for ${queuedDownload.packageName}")
                            trigger(queuedDownload)
                        }
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to enqueue download worker", exception)
            }
        }.launchIn(AuroraApp.scope)
    }

    /**
     * Enqueues an app for download & install
     * @param app [App] to download
     * @param olderVersionApproval what the user agreed to if a newer version is installed
     */
    suspend fun enqueueApp(
        app: App,
        olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
    ) {
        enqueue(Download.fromApp(app).copy(olderVersionApproval = olderVersionApproval))
    }

    /**
     * Enqueues an app for download using a chosen account. Binding to the default clears any
     * existing binding; a non-default account is persisted so future updates use it.
     */
    suspend fun enqueueApp(
        app: App,
        accountId: String,
        olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
    ) {
        accountRepository.bindApp(app.packageName, accountId)
        enqueueApp(app, olderVersionApproval)
    }

    /**
     * Enqueues an update for download & install
     * @param update [Update] to download
     */
    suspend fun enqueueUpdate(update: Update, automatic: Boolean = false) {
        getDownloads(update.packageName)
            .filter { it.isAutomatic && it.isActive && it.versionCode < update.versionCode }
            .forEach {
                Log.i(TAG, "Update ${it.versionCode} of ${it.packageName} is overtaken")
                clearDownload(it.packageName, it.versionCode)
            }
        enqueue(Download.fromUpdate(update).copy(isAutomatic = automatic))
    }

    /**
     * Enqueues an update using a chosen account. Binding to the default clears any existing
     * binding; a non-default account is persisted so this and future updates use it.
     */
    suspend fun enqueueUpdate(update: Update, accountId: String) {
        accountRepository.bindApp(update.packageName, accountId)
        enqueueUpdate(update)
    }

    /**
     * Enqueues ExternalApk for download & install
     * @param externalApk [ExternalApk] to download
     */
    suspend fun enqueueStandalone(externalApk: ExternalApk) {
        enqueue(Download.fromExternalApk(externalApk))
    }

    /**
     * Inserts a new download row, but only when a (re)download is actually needed. For an
     * existing record of the same version this:
     * - **installs without re-downloading** if the files are already downloaded & verified
     *   (e.g. the user missed the system install prompt, or the periodic update check runs
     *   again before a pending install completed); or
     * - **skips** entirely if the download is still active (queued/purchasing/downloading/
     *   verifying), so the periodic [UpdateWorker] and repeated user taps can't reset it back
     *   to [DownloadStatus.QUEUED] and re-download it.
     *
     * A version not downloaded yet, or a previously failed/cancelled download whose files are
     * gone, falls through and is (re)enqueued. Other versions of the app are left as they are:
     * each version is a download of its own.
     */
    private suspend fun enqueue(download: Download) {
        val found = getDownload(download.packageName, download.versionCode)
        val existing = found?.withApprovalOf(download)
        if (existing != null && existing != found) {
            downloadDao.approveOlderVersion(
                download.packageName,
                download.versionCode,
                existing.olderVersionApproval
            )
        }
        if (existing != null && download.isSameBuild(existing)) {
            if (existing.canInstall(context)) {
                Log.i(TAG, "${download.packageName} already downloaded, installing directly")
                // Same status on purpose: this clears the last attempt's failure reason
                downloadDao.updateStatus(
                    existing.packageName,
                    existing.versionCode,
                    existing.status
                )
                // Staging copies every APK and the root probe blocks: keep it off the caller's
                // thread, which is the main one when this comes from a view model.
                withContext(Dispatchers.IO) {
                    runCatching {
                        appInstaller.install(existing)
                    }.onFailure { Log.e(TAG, "Failed to install ${download.packageName}", it) }
                }
                return
            }
            if (existing.isActive) {
                if (existing.isAutomatic &&
                    !download.isAutomatic &&
                    existing.status == DownloadStatus.QUEUED
                ) {
                    Log.i(TAG, "Taking over the automatic update of ${download.packageName}")
                    WorkManager.getInstance(context)
                        .cancelUniqueWork(workName(download.packageName, download.versionCode))
                    downloadDao.insert(download)
                    return
                }

                Log.i(
                    TAG,
                    "Skipping enqueue for ${download.packageName}; already ${existing.status}"
                )
                return
            }
        }
        if (existing != null && !download.isSameBuild(existing)) {
            // The worker of the older build would go on writing into the folder emptied below
            WorkManager.getInstance(context)
                .cancelUniqueWork(workName(download.packageName, download.versionCode))
            // Another build under the same version code (a nightly self-update) downloads into
            // the same folder: drop the old build's APKs and partials, or they would be
            // installed or resumed as the new one.
            Log.i(TAG, "Dropping the files of an older ${download.packageName} build")
            withContext(Dispatchers.IO) {
                PathUtil.getAppDownloadDir(context, download.packageName, download.versionCode)
                    .deleteRecursively()
            }
        }
        downloadDao.insert(download)
    }

    suspend fun installPending(packageName: String, versionCode: Long): Boolean {
        val existing = getDownload(packageName, versionCode) ?: return false
        if (!existing.canInstall(context)) {
            // Auto-delete may have removed the APKs after an earlier install attempt. Nothing
            // is installable, so re-download rather than leaving the action doing nothing.
            Log.i(TAG, "Files for $packageName are gone, re-queueing download")
            retryDownload(packageName, versionCode)
            return false
        }
        Log.i(TAG, "Re-triggering install for $packageName")
        downloadDao.updateStatus(packageName, versionCode, existing.status)
        NotificationUtil.clearAppNotification(context, packageName)
        return withContext(Dispatchers.IO) {
            runCatching {
                appInstaller.install(existing)
                true
            }.getOrElse {
                Log.e(TAG, "Failed to install $packageName", it)
                false
            }
        }
    }

    suspend fun dismissPendingInstall(packageName: String, versionCode: Long) {
        Log.i(TAG, "Dismissing pending install for $packageName")
        runCatching { appInstaller.getPreferredInstaller().cancelInstall(packageName) }
        NotificationUtil.clearAppNotification(context, packageName)
        clearDownload(packageName, versionCode)
    }

    /**
     * Re-queues a previously failed (or otherwise inactive) download so it runs again. The
     * worker resumes from any verified files on disk, so a retry after an install failure
     * re-installs without re-downloading. No-op if the download is already active.
     */
    suspend fun retryDownload(packageName: String, versionCode: Long) {
        val existing = getDownload(packageName, versionCode) ?: return
        if (existing.isActive) {
            Log.i(TAG, "Skipping retry for $packageName; already ${existing.status}")
            return
        }
        Log.i(TAG, "Retrying download for $packageName")
        downloadDao.updateStatus(packageName, versionCode, DownloadStatus.QUEUED)
    }

    suspend fun retryDownload(packageName: String) {
        val rows = getDownloads(packageName)
        if (rows.any { it.isActive }) {
            Log.i(TAG, "Skipping retry for $packageName; a download is under way")
            return
        }
        val stopped = setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED)
        val target = rows.filter { it.status in stopped }.maxByOrNull { it.downloadedAt }
            ?: rows.maxByOrNull { it.downloadedAt }
            ?: return
        retryDownload(packageName, target.versionCode)
    }

    suspend fun cancelDownload(packageName: String, versionCode: Long) {
        Log.i(TAG, "Cancelling download for $packageName ($versionCode)")
        WorkManager.getInstance(context).cancelUniqueWork(workName(packageName, versionCode))
        val existing = getDownload(packageName, versionCode)
        // A session staged for install is this version's only once its files are downloaded
        if (existing == null || !existing.isActive) {
            runCatching { appInstaller.getPreferredInstaller().cancelInstall(packageName) }
        }
        downloadDao.updateStatus(packageName, versionCode, DownloadStatus.CANCELLED)
    }

    suspend fun cancelDownload(packageName: String) {
        Log.i(TAG, "Cancelling downloads for $packageName")
        val workManager = WorkManager.getInstance(context)
        // Abandon any session already staged for install so we don't leak it.
        runCatching { appInstaller.getPreferredInstaller().cancelInstall(packageName) }
        getDownloads(packageName).filter { it.status in inFlight }.forEach {
            workManager.cancelUniqueWork(workName(packageName, it.versionCode))
            downloadDao.updateStatus(packageName, it.versionCode, DownloadStatus.CANCELLED)
        }
    }

    /** Removes the download record from the database without deleting downloaded files. */
    suspend fun removeDownload(packageName: String, versionCode: Long) {
        downloadDao.delete(packageName, versionCode)
    }

    /**
     * Clears the entry & downloaded files for the given package
     * @param packageName Name of the package of the app
     * @param versionCode Version of the package
     */
    suspend fun clearDownload(packageName: String, versionCode: Long) {
        Log.i(TAG, "Clearing downloads for $packageName ($versionCode)")
        // Stop its worker first: it would otherwise go on writing into, verifying or installing
        // files deleted under it, and report on a row that no longer exists
        WorkManager.getInstance(context).cancelUniqueWork(workName(packageName, versionCode))
        downloadDao.delete(packageName, versionCode)
        // Partial OBBs aren't kept per version: they go once no version is downloading
        val othersUnderWay = getDownloads(packageName).any { it.isActive }
        withContext(Dispatchers.IO) {
            PathUtil.getAppDownloadDir(context, packageName, versionCode)
                .deleteRecursively()
            if (!othersUnderWay) deleteObbPartials(packageName)
        }
    }

    private fun deleteObbPartials(packageName: String) {
        PathUtil.getObbPartials(packageName).forEach { file ->
            if (file.delete()) Log.i(TAG, "Deleted partial OBB $file")
        }
    }

    /**
     * Clears all the downloads and their downloaded files
     */
    suspend fun clearAllDownloads() {
        Log.i(TAG, "Clearing all downloads!")
        WorkManager.getInstance(context).cancelAllWorkByTag(DOWNLOAD_WORKER)
        val packageNames = downloadDao.downloads().firstOrNull().orEmpty()
            .map { it.packageName }
            .distinct()
        downloadDao.deleteAll()
        withContext(Dispatchers.IO) {
            PathUtil.getDownloadDirectory(context).deleteRecursively()
            PathUtil.getOldDownloadDirectories(context).forEach { it.deleteRecursively() }
            packageNames.forEach { deleteObbPartials(it) }
        }
    }

    /**
     * Clears finished downloads and their downloaded files
     */
    suspend fun clearFinishedDownloads() {
        downloadDao.downloads().firstOrNull()?.filter { it.isFinished }?.forEach {
            clearDownload(it.packageName, it.versionCode)
        }
    }

    suspend fun cancelDownloads(packageNames: Collection<String>) {
        val cancellableStatuses = setOf(DownloadStatus.QUEUED, DownloadStatus.COMPLETED)
        downloadDao.downloads().firstOrNull()
            ?.filter { it.packageName in packageNames && it.status in cancellableStatuses }
            ?.forEach {
                downloadDao.updateStatus(it.packageName, it.versionCode, DownloadStatus.CANCELLED)
            }

        val workManager = WorkManager.getInstance(context)
        packageNames.forEach { workManager.cancelAllWorkByTag("$PACKAGE_NAME:$it") }
    }

    /**
     * Cancels all the ongoing and queued downloads
     * @param updatesOnly Whether to cancel only updates, defaults to false
     */
    suspend fun cancelAll(updatesOnly: Boolean = false) {
        // Cancel queued/completed downloads first to avoid triggering re-download and to give
        // the user immediate feedback for items that already finished downloading. The actual
        // OS-level install for COMPLETED entries is wrapped in NonCancellable inside the
        // worker and cannot be aborted — if it succeeds, the update row is removed via
        // InstallerEvent.Installed; if it fails, the user can re-trigger an update.
        val cancellableStatuses = setOf(DownloadStatus.QUEUED, DownloadStatus.COMPLETED)
        downloadDao.downloads().firstOrNull()
            ?.filter { it.status in cancellableStatuses }
            ?.filter { if (updatesOnly) it.isInstalled else true }
            ?.forEach {
                downloadDao.updateStatus(it.packageName, it.versionCode, DownloadStatus.CANCELLED)
            }

        val workManager = WorkManager.getInstance(context)
        tagsToCancel(updatesOnly).forEach { workManager.cancelAllWorkByTag(it) }
    }

    private suspend fun cancelFailedDownloads(downloadList: List<Download>) {
        val workManager = WorkManager.getInstance(context)

        // Not QUEUED: a queued row has no work until its turn comes, and observeDownloads
        // starts it from there
        downloadList.filter { it.status in DownloadStatus.processing }.forEach {
            val workInfos = workManager
                .getWorkInfosForUniqueWorkFlow(workName(it.packageName, it.versionCode))
                .firstOrNull()
                .orEmpty()
            if (workInfos.all { workInfo -> workInfo.state.isFinished }) {
                downloadDao.updateStatus(it.packageName, it.versionCode, DownloadStatus.FAILED)
            }
        }
    }

    private fun trigger(download: Download) {
        val inputData = Data.Builder()
            .putString(PACKAGE_NAME, download.packageName)
            .putLong(VERSION_CODE, download.versionCode)
            .build()

        // Require connectivity so the worker doesn't spin up (or keep running) without a
        // network, and back off exponentially so transient failures resume cleanly once the
        // connection returns instead of hammering the server.
        val unmeteredOnly =
            Preferences.getBoolean(context, PREFERENCES_UPDATES_RESTRICTIONS_METERED, true)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(downloadNetworkType(download.isAutomatic, unmeteredOnly))
            .build()

        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .addTag(DOWNLOAD_WORKER)
            .addTag("$PACKAGE_NAME:${download.packageName}")
            .addTag("$VERSION_CODE:${download.versionCode}")
            .addTag(if (download.isInstalled) DOWNLOAD_UPDATE else DOWNLOAD_APP)
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            // Out of expedited quota (background auto-updates) it runs as regular work: dropped,
            // the row would sit QUEUED with no work behind it
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(inputData)
            .build()

        // Ensure all app downloads are unique to preserve individual records
        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                workName(download.packageName, download.versionCode),
                ExistingWorkPolicy.KEEP,
                work
            )
    }
}
