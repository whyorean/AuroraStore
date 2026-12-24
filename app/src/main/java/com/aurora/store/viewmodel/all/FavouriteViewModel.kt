/*
 * SPDX-FileCopyrightText: 2024-2025 Rahul Kumar Patel <whyorean@gmail.com>
 * SPDX-FileCopyrightText: 2024-2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.aurora.extensions.readTextCapped
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.session.Capability
import com.aurora.store.AuroraApp
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.paging.GenericPagingSource.Companion.pager
import com.aurora.store.data.room.favourite.Favourite
import com.aurora.store.data.room.favourite.FavouriteDao
import com.aurora.store.data.room.favourite.ImportExport
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.StorageUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private const val TAG = "FavouriteViewModel"

@HiltViewModel
class FavouriteViewModel @Inject constructor(
    private val favouriteDao: FavouriteDao,
    private val json: Json,
    private val playClient: PlayClient,
    private val downloadHelper: DownloadHelper,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val exportJson = Json(json) { prettyPrint = true }

    private val _favourites = MutableStateFlow<PagingData<Favourite>>(PagingData.empty())
    val favourites = _favourites.asStateFlow()

    val downloadsList get() = downloadHelper.downloadsList

    private val _isEnqueuing = MutableStateFlow(false)
    val isEnqueuing = _isEnqueuing.asStateFlow()

    // Emits the number of favourites actually enqueued for install (0 when nothing was
    // applicable, -1 when fetching details failed) so the screen can show accurate feedback.
    private val _enqueueResult = MutableSharedFlow<Int>()
    val enqueueResult = _enqueueResult.asSharedFlow()

    private val _installPlan = MutableStateFlow<InstallPlan?>(null)
    val installPlan = _installPlan.asStateFlow()

    // Favourites added by an import or written by an export, -1 when the file failed
    private val _importResult = MutableSharedFlow<Int>()
    val importResult = _importResult.asSharedFlow()
    private val _exportResult = MutableSharedFlow<Int>()
    val exportResult = _exportResult.asSharedFlow()

    private val _storageWarning = MutableSharedFlow<StorageRequirement>()
    val storageWarning = _storageWarning.asSharedFlow()

    // Whether at least one favourite is still not installed, recomputed whenever the favourites
    // list changes or any app is installed/removed. Drives visibility of the "Install all"
    // action so it hides once every favourite is already installed. Defaults to true to avoid
    // briefly hiding the action before the first check completes.
    val hasInstallableFavourites = combine(
        favouriteDao.favourites(),
        AuroraApp.events.installerEvent
            .filter { it is InstallerEvent.Installed || it is InstallerEvent.Uninstalled }
            .map { }
            .onStart { emit(Unit) }
    ) { favourites, _ ->
        favourites.any { !PackageUtil.isInstalled(context, it.packageName) }
    }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    init {
        getPagedFavourites()
    }

    fun importFavourites(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val imported = requireNotNull(context.contentResolver.openInputStream(uri)).use {
                    json.decodeFromString<ImportExport>(it.readTextCapped()).favourites
                }
                val existing = favouriteDao.favourites().first().map { it.packageName }.toSet()
                favouriteDao.insertAll(imported.map { it.copy(mode = Favourite.Mode.IMPORT) })
                val added = imported.map { it.packageName }.distinct().count { it !in existing }
                _importResult.emit(added)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to import favourites", exception)
                _importResult.emit(-1)
            }
        }
    }

    fun exportFavourites(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val favourites = favouriteDao.favourites().first()
                requireNotNull(context.contentResolver.openOutputStream(uri)).use {
                    val text = exportJson.encodeToString(ImportExport(favourites))
                    it.write(text.encodeToByteArray())
                }
                _exportResult.emit(favourites.size)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to export favourites", exception)
                _exportResult.emit(-1)
            }
        }
    }

    fun removeFavourite(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            favouriteDao.delete(packageName)
        }
    }

    fun restoreFavourite(favourite: Favourite) {
        viewModelScope.launch(Dispatchers.IO) {
            favouriteDao.insert(favourite)
        }
    }

    /**
     * Works out what Install all would do: fetches details for all favourites and keeps the
     * installable ones. Already installed (and up-to-date) apps are skipped, as are paid apps
     * the current session can't acquire. The result is [installPlan], for the user to confirm
     * with its real count and size; [enqueueResult] says 0 when nothing needs installing and
     * -1 when the details couldn't be fetched, and [storageWarning] when it wouldn't fit.
     *
     * Gated decision 1 (phase-6 migration plan): acquirability is gated on
     * [Capability.DOWNLOAD], not on Aurora's own `AuthProvider.isAnonymous` - a different,
     * account-presence concept - so an anonymous session (whose apps' `isFree` is always
     * `false`, the V2 proto's `Price` being unfilled) doesn't lose "Install all" outright.
     */
    fun planInstallAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _isEnqueuing.value = true
            try {
                val packageNames = favouriteDao.favourites().first().map { it.packageName }
                val canDownload = playClient.supports(Capability.DOWNLOAD)
                val installable = playClient.apps.details(packageNames).filter { app ->
                    val needsInstall = !PackageUtil.isInstalled(context, app.packageName) ||
                        PackageUtil.isUpdatable(context, app.packageName, app.versionCode)
                    val acquirable = app.isFree || canDownload
                    needsInstall && acquirable
                }
                if (installable.isEmpty()) {
                    _enqueueResult.emit(0)
                    return@launch
                }

                val pendingSizes = installable
                    .filter { downloadHelper.needsDownload(it.packageName, it.versionCode) }
                    .map { it.size }

                val requirement = StorageUtil.check(context, pendingSizes)
                if (!requirement.isSufficient) {
                    _storageWarning.emit(requirement)
                    return@launch
                }

                _installPlan.value = InstallPlan(
                    apps = installable,
                    favourites = packageNames.size,
                    downloadBytes = pendingSizes.sum()
                )
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch favourites for install", exception)
                _enqueueResult.emit(-1)
            } finally {
                _isEnqueuing.value = false
            }
        }
    }

    fun confirmInstallAll() {
        val plan = _installPlan.value ?: return
        _installPlan.value = null
        viewModelScope.launch(Dispatchers.IO) {
            _isEnqueuing.value = true
            try {
                plan.apps.forEach { downloadHelper.enqueueApp(it) }
                _enqueueResult.emit(plan.apps.size)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to enqueue favourites for install", exception)
                _enqueueResult.emit(-1)
            } finally {
                _isEnqueuing.value = false
            }
        }
    }

    fun dismissInstallPlan() {
        _installPlan.value = null
    }

    private fun getPagedFavourites() {
        pager { favouriteDao.pagedFavourites() }.flow
            .distinctUntilChanged()
            .cachedIn(viewModelScope)
            .onEach { _favourites.value = it }
            .launchIn(viewModelScope)
    }
}

data class InstallPlan(val apps: List<App>, val favourites: Int, val downloadBytes: Long)
