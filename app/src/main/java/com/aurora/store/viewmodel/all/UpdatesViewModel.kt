/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.extensions.observeAsStateFlow
import com.aurora.store.AuroraApp
import com.aurora.store.data.ExodusRepository
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.model.UpdateCheckResult
import com.aurora.store.data.model.UpdateCheckStatus
import com.aurora.store.data.model.UpdateMode
import com.aurora.store.data.providers.SpoofProvider
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_AUTO
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_LAST_CHECKED
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_LAST_RESULT
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED
import com.aurora.store.util.StorageUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@HiltViewModel
class UpdatesViewModel @Inject constructor(
    val updateHelper: UpdateHelper,
    private val downloadHelper: DownloadHelper,
    private val exodusRepository: ExodusRepository,
    private val spoofProvider: SpoofProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    var updateAllEnqueued: Boolean = false

    private val _storageWarning = MutableSharedFlow<StorageRequirement>()
    val storageWarning = _storageWarning.asSharedFlow()

    val downloadsList get() = downloadHelper.downloadsList
    val ignoredUpdates get() = updateHelper.ignoredUpdates

    private val _sort = MutableStateFlow(UpdateSort.load(context))
    val sort = _sort.asStateFlow()

    // New trackers per update key, looked up only for the Relevance sort; null if it failed
    private val newTrackers = MutableStateFlow<Map<String, Int?>>(emptyMap())
    private var trackerLookup: Job? = null

    val trackerLookupFailed: StateFlow<Boolean> = combine(_sort, newTrackers) { sort, found ->
        sort.sortBy == UpdateSortBy.RELEVANCE && found.containsValue(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val groups: StateFlow<UpdateGroups?> =
        combine(updateHelper.updates, _sort, newTrackers) { updates, sort, trackers ->
            updates?.let {
                val known = trackers.takeIf { found -> it.all { update -> update.key in found } }
                UpdateGroups.of(
                    it.sortedFor(sort, known, spoofProvider.locale),
                    isSelf = { update -> update.isSelfUpdate(context) },
                    needsApproval = { update -> update.requiresOwnershipTransfer(context) }
                )
            }
        }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Versions Play refused, by package; see [UpdateRefusal]. Read again whenever a download
     * changes, which is when one is recorded or dropped.
     */
    val refusals: StateFlow<Map<String, UpdateRefusal>> = downloadHelper.downloadsList
        .map { UpdateRefusal.all(context) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val fetchingUpdates = updateHelper.isCheckingUpdates

    val checkStatus: StateFlow<UpdateCheckStatus> = Preferences.getPrefs(context)
        .observeAsStateFlow(
            keys = setOf(
                PREFERENCE_UPDATES_LAST_CHECKED,
                PREFERENCE_UPDATES_LAST_RESULT,
                PREFERENCE_UPDATES_AUTO,
                PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED
            ),
            scope = viewModelScope,
            initial = readCheckStatus()
        ) { readCheckStatus() }

    private fun readCheckStatus() = UpdateCheckStatus(
        lastChecked = Preferences.getLong(context, PREFERENCE_UPDATES_LAST_CHECKED),
        lastResult = UpdateCheckResult.fromName(
            Preferences.getString(context, PREFERENCE_UPDATES_LAST_RESULT)
        ),
        // Unset means onboarding never scheduled a check
        autoMode = UpdateMode.fromOrdinal(
            Preferences.getInteger(context, PREFERENCE_UPDATES_AUTO, UpdateMode.DISABLED.ordinal)
        ),
        offNoticeDismissed = Preferences.getBoolean(
            context,
            PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED
        )
    )

    private val _installing = MutableStateFlow<Set<String>>(emptySet())
    val installing = _installing.asStateFlow()

    init {
        AuroraApp.events.installerEvent.onEach { event ->
            _installing.update {
                when (event) {
                    is InstallerEvent.Installing -> it + event.packageName
                    is InstallerEvent.PendingUserAction,
                    is InstallerEvent.Installed,
                    is InstallerEvent.Failed -> it - event.packageName

                    else -> it
                }
            }
        }.launchIn(viewModelScope)

        // An empty list only means "no updates" once a check has actually run
        if (Preferences.getLong(context, PREFERENCE_UPDATES_LAST_CHECKED) == 0L) fetchUpdates()

        combine(updateHelper.updates, _sort) { updates, sort ->
            if (sort.sortBy == UpdateSortBy.RELEVANCE) updates.orEmpty() else emptyList()
        }.onEach(::lookUpTrackers).launchIn(viewModelScope)
    }

    fun dismissAutoChecksOffNotice() =
        Preferences.putBoolean(context, PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED, true)

    fun setSort(sort: UpdateSort) {
        _sort.value = sort
        sort.save(context)
    }

    fun retryTrackerLookups() {
        if (_sort.value.sortBy == UpdateSortBy.RELEVANCE) {
            lookUpTrackers(updateHelper.updates.value.orEmpty())
        }
    }

    private fun lookUpTrackers(updates: List<Update>) {
        val missing = updates.trackerLookupsDue(newTrackers.value)
        if (missing.isEmpty()) return
        trackerLookup?.cancel()
        trackerLookup = viewModelScope.launch {
            val limit = Semaphore(TRACKER_LOOKUPS_AT_ONCE)
            val found = missing.map { update ->
                async {
                    limit.withPermit {
                        val installed =
                            PackageUtil.getInstalledVersionCode(context, update.packageName)
                        update.key to exodusRepository
                            .newTrackersOrNull(update.packageName, installed)?.size
                    }
                }
            }.awaitAll()
            newTrackers.update { it + found }
        }
    }

    fun fetchUpdates() {
        updateHelper.checkUpdatesNow()
    }

    fun unignore(packageName: String) {
        viewModelScope.launch { updateHelper.unignore(packageName) }
    }

    fun download(update: Update, accountId: String? = null) {
        viewModelScope.launch {
            if (!hasSpaceFor(listOf(update), update.displayName)) return@launch
            if (accountId != null) {
                downloadHelper.enqueueUpdate(update, accountId)
            } else {
                downloadHelper.enqueueUpdate(update)
            }
        }
    }

    suspend fun getNewTrackers(
        packageName: String,
        installedVersionCode: Long
    ): List<ExodusTracker> = exodusRepository.newTrackers(packageName, installedVersionCode)

    fun downloadAll(updates: List<Update>) {
        viewModelScope.launch {
            if (hasSpaceFor(updates)) updates.forEach { downloadHelper.enqueueUpdate(it) }
        }
    }

    private suspend fun hasSpaceFor(updates: List<Update>, appName: String? = null): Boolean {
        val sizes = updates
            .filter { downloadHelper.needsDownload(it.packageName, it.versionCode) }
            .map { it.size }

        val requirement = StorageUtil.check(context, sizes, appName)
        if (!requirement.isSufficient) _storageWarning.emit(requirement)
        return requirement.isSufficient
    }

    fun cancelDownload(packageName: String) {
        viewModelScope.launch { downloadHelper.cancelDownload(packageName) }
    }

    fun cancelDownloads(packageNames: List<String>) {
        viewModelScope.launch { downloadHelper.cancelDownloads(packageNames) }
    }

    private companion object {
        const val TRACKER_LOOKUPS_AT_ONCE = 4
    }
}
