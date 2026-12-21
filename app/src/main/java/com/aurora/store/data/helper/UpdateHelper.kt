/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.helper

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.aurora.store.AuroraApp
import com.aurora.store.BuildConfig
import com.aurora.store.data.event.BusEvent
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.model.BuildType
import com.aurora.store.data.model.UpdateMode
import com.aurora.store.data.room.update.IgnoredUpdate
import com.aurora.store.data.room.update.IgnoredUpdateDao
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateDao
import com.aurora.store.data.room.update.isIgnoredBy
import com.aurora.store.data.work.UpdateWorker
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_BATTERY
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_IDLE
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_METERED
import com.aurora.store.util.Preferences.PREFERENCE_INTRO
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_AUTO
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_CHECK_INTERVAL
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import java.util.concurrent.TimeUnit.HOURS
import java.util.concurrent.TimeUnit.MINUTES
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "UpdateHelper"

internal fun keepsAutomatedCheck(introDone: Boolean, mode: UpdateMode?): Boolean =
    introDone && mode != null && mode != UpdateMode.DISABLED

/**
 * Helper class to work with the [UpdateWorker].
 */
class UpdateHelper @Inject constructor(
    private val updateDao: UpdateDao,
    private val ignoredUpdateDao: IgnoredUpdateDao,
    @ApplicationContext private val context: Context
) {

    companion object {
        const val UPDATE_MODE = "UPDATE_MODE"

        private const val UPDATE_WORKER = "UPDATE_WORKER"
        private const val EXPEDITED_UPDATE_WORKER = "EXPEDITED_UPDATE_WORKER"

        fun getAutoUpdateWork(context: Context): PeriodicWorkRequest {
            val updateCheckInterval = Preferences.getInteger(
                context,
                PREFERENCE_UPDATES_CHECK_INTERVAL,
                3
            ).toLong()

            val constraints = Constraints.Builder()

            if (Preferences.getBoolean(context, PREFERENCES_UPDATES_RESTRICTIONS_METERED, true)) {
                constraints.setRequiredNetworkType(NetworkType.UNMETERED)
            }

            if (Preferences.getBoolean(context, PREFERENCES_UPDATES_RESTRICTIONS_BATTERY, true)) {
                constraints.setRequiresBatteryNotLow(true)
            }

            if (Preferences.getBoolean(context, PREFERENCES_UPDATES_RESTRICTIONS_IDLE, true)) {
                constraints.setRequiresDeviceIdle(true)
            }

            return PeriodicWorkRequestBuilder<UpdateWorker>(
                repeatInterval = updateCheckInterval,
                repeatIntervalTimeUnit = HOURS,
                flexTimeInterval = 30,
                flexTimeIntervalUnit = MINUTES
            ).setConstraints(constraints.build())
                .setId(UUID.nameUUIDFromBytes(UPDATE_WORKER.toByteArray()))
                .build()
        }
    }

    private val isExtendedUpdateEnabled
        get() = Preferences.getBoolean(context, Preferences.PREFERENCE_UPDATES_EXTENDED)

    private val filteredUpdates = updateDao.updates()
        .map { list -> if (!isExtendedUpdateEnabled) list.filter { it.hasValidCert } else list }

    /**
     * Updates surfaced to the UI / notifications. Updates muted by the user via
     * [ignoreAll] or [ignoreVersion] are filtered out — see [ignoredUpdates] for the
     * complementary list.
     */
    val updates = combine(filteredUpdates, ignoredUpdateDao.ignoredUpdates()) { list, ignored ->
        val byPkg = ignored.associateBy { it.packageName }
        list.filterNot { it.isIgnoredBy(byPkg) }
    }.stateIn(AuroraApp.scope, SharingStarted.WhileSubscribed(), null)

    /**
     * Updates that the user has chosen to ignore (all-future or version-specific) and
     * which currently have a row in the `update` table. Used to render the "Ignored"
     * footer section on the Updates screen.
     */
    val ignoredUpdates = combine(
        filteredUpdates,
        ignoredUpdateDao.ignoredUpdates()
    ) { list, ignored ->
        val byPkg = ignored.associateBy { it.packageName }
        list.filter { it.isIgnoredBy(byPkg) }
    }.stateIn(AuroraApp.scope, SharingStarted.WhileSubscribed(), emptyList())

    val isCheckingUpdates = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow(EXPEDITED_UPDATE_WORKER)
        .map { list -> list.any { it.state == WorkInfo.State.RUNNING } }
        .stateIn(AuroraApp.scope, SharingStarted.WhileSubscribed(), false)

    // SharedPreferences holds its listeners weakly: this field keeps the one registered in init()
    private val autoModeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PREFERENCE_UPDATES_AUTO && currentMode() != UpdateMode.DISABLED) {
            Preferences.remove(context, PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED)
        }
    }

    private fun currentMode(): UpdateMode? = UpdateMode.entries.getOrNull(
        Preferences.getInteger(context, PREFERENCE_UPDATES_AUTO, UpdateMode.DISABLED.ordinal)
    )

    /**
     * Deletes invalid updates from database and starts observing events
     */
    fun init() {
        AuroraApp.scope.launch {
            deleteInvalidUpdates()
        }.invokeOnCompletion {
            observeUpdates()
        }
        ensureAutomatedCheck()
        Preferences.getPrefs(context).registerOnSharedPreferenceChangeListener(autoModeListener)
    }

    /**
     * A backup restore brings back the preferences but not WorkManager's database.
     * KEEP leaves an existing schedule, and its timing, as it is.
     */
    private fun ensureAutomatedCheck() {
        val introDone = Preferences.getBoolean(context, PREFERENCE_INTRO)
        if (keepsAutomatedCheck(introDone, currentMode())) scheduleAutomatedCheck()
    }

    private fun observeUpdates() {
        AuroraApp.events.installerEvent.onEach {
            when (it) {
                is InstallerEvent.Installed -> deleteUpdate(it.packageName)
                is InstallerEvent.Uninstalled -> deleteUpdate(it.packageName)
                else -> {}
            }
        }.launchIn(AuroraApp.scope)

        AuroraApp.events.busEvent.onEach {
            if (it is BusEvent.Blacklisted) deleteUpdate(it.packageName)
        }.launchIn(AuroraApp.scope)
    }

    /**
     * Checks for updates using an expedited worker
     */
    fun checkUpdatesNow() {
        val inputData = Data.Builder()
            .putInt(UPDATE_MODE, UpdateMode.CHECK_ONLY.ordinal)
            .build()

        val work = OneTimeWorkRequestBuilder<UpdateWorker>()
            .addTag(EXPEDITED_UPDATE_WORKER)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(inputData)
            .build()

        // REPLACE (not KEEP) so a manual check cancels any worker parked in a retry
        // backoff and starts fresh; otherwise the stuck worker would linger for hours and
        // the tap would be a no-op.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(EXPEDITED_UPDATE_WORKER, ExistingWorkPolicy.REPLACE, work)
    }

    /**
     * Delete update for a package from the database
     * @param packageName Name of the package
     */
    private suspend fun deleteUpdate(packageName: String) {
        updateDao.delete(packageName)
    }

    suspend fun restoreUpdate(update: Update) {
        updateDao.insertAll(listOf(update))
    }

    /**
     * Deletes the updates of the given apps, e.g. after blacklisting many at once: one bus
     * event per app could overflow the event buffer and leave some updates listed.
     */
    suspend fun deleteUpdates(packageNames: Collection<String>) {
        packageNames.forEach { deleteUpdate(it) }
    }

    /**
     * Delete all updates from the database
     */
    suspend fun deleteAllUpdates() {
        updateDao.deleteAll()
    }

    /**
     * Immediately drops Aurora Store's own update row, e.g. when the user turns the
     * self-update preference off. The periodic check won't re-add it while disabled.
     */
    fun deleteSelfUpdate() {
        AuroraApp.scope.launch { deleteUpdate(BuildConfig.APPLICATION_ID) }
    }

    /**
     * Hide all future updates for [packageName] until [unignore] is called.
     */
    suspend fun ignoreAll(packageName: String) {
        ignoredUpdateDao.upsert(IgnoredUpdate(packageName = packageName))
    }

    /**
     * Hide only [versionCode] for [packageName]; newer versions show up again.
     */
    suspend fun ignoreVersion(packageName: String, versionCode: Long) {
        ignoredUpdateDao.upsert(
            IgnoredUpdate(packageName = packageName, ignoredVersionCode = versionCode)
        )
    }

    /**
     * Drop the ignore rule for [packageName], regardless of which kind it was.
     */
    suspend fun unignore(packageName: String) {
        ignoredUpdateDao.delete(packageName)
    }

    /**
     * Cancels the automated updates check
     * @see [UpdateWorker]
     */
    fun cancelAutomatedCheck() {
        Log.i(TAG, "Cancelling periodic app updates!")
        WorkManager.getInstance(context).cancelUniqueWork(UPDATE_WORKER)
    }

    /**
     * Schedules the automated updates check
     * @see [UpdateWorker]
     */
    fun scheduleAutomatedCheck() {
        Log.i(TAG, "Scheduling periodic app updates!")
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                UPDATE_WORKER,
                ExistingPeriodicWorkPolicy.KEEP,
                getAutoUpdateWork(context)
            )
    }

    /**
     * Rebuilds the periodic check from the current settings, or removes it when [enabled] is
     * false, and waits until WorkManager has stored that: for a caller that restarts the app next.
     */
    suspend fun resetAutomatedCheck(enabled: Boolean) = withContext(Dispatchers.IO) {
        val workManager = WorkManager.getInstance(context)
        val operation = if (enabled) {
            workManager.enqueueUniquePeriodicWork(
                UPDATE_WORKER,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                getAutoUpdateWork(context)
            )
        } else {
            workManager.cancelUniqueWork(UPDATE_WORKER)
        }
        operation.result.get()
    }

    /**
     * Updates the automated updates check to reconsider the new user preferences
     * @see [UpdateWorker]
     */
    fun updateAutomatedCheck() {
        Log.i(TAG, "Updating periodic app updates!")
        runCatching { WorkManager.getInstance(context).updateWork(getAutoUpdateWork(context)) }
            .onFailure { Log.e(TAG, "Failed to update periodic app updates!", it) }
    }

    private suspend fun deleteInvalidUpdates() {
        updateDao.updates().firstOrNull()?.forEach { update ->
            if (update.isSelfUpdate(context)) {
                // Self-updates need a flavor-aware staleness check. Release/preload bump the
                // version code, so the normal up-to-date check works. Nightly reuses a static
                // version code (isUpToDate is always true there), so fall back to the
                // commit-tagged version name. Without this the row lingers until the next
                // update check, since the install event isn't delivered when the app replaces
                // itself.
                val alreadyInstalled = if (BuildType.CURRENT == BuildType.NIGHTLY) {
                    PackageUtil.getInstalledVersionName(context, update.packageName) ==
                        update.versionName
                } else {
                    update.isUpToDate(context)
                }
                if (alreadyInstalled) deleteUpdate(update.packageName)
                return@forEach
            }

            if (!update.isInstalled(context) || update.isUpToDate(context)) {
                deleteUpdate(update.packageName)
            }
        }
    }
}
