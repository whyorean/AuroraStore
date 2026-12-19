/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.aurora.extensions.isValidApp
import com.aurora.extensions.runCatchingCancellable
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.compose.ui.commons.InstalledAppMeta
import com.aurora.store.compose.ui.commons.SortFilterPrefKeys
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.compose.ui.commons.applyFilter
import com.aurora.store.compose.ui.commons.applySearch
import com.aurora.store.compose.ui.commons.applySort
import com.aurora.store.compose.ui.commons.loadSortFilterState
import com.aurora.store.compose.ui.commons.save
import com.aurora.store.data.PageResult
import com.aurora.store.data.paging.GenericPagingSource
import com.aurora.store.data.paging.GenericPagingSource.Companion.manualPager
import com.aurora.store.data.providers.BlacklistProvider
import com.aurora.store.data.room.favourite.Favourite
import com.aurora.store.data.room.favourite.FavouriteDao
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

private const val TAG = "InstalledViewModel"

@HiltViewModel
class InstalledViewModel @Inject constructor(
    blacklistProvider: BlacklistProvider,
    @ApplicationContext private val context: Context,
    private val webPlayClient: WebPlayClient,
    private val favouriteDao: FavouriteDao
) : ViewModel() {

    private val blacklist = blacklistProvider.blacklist

    private val _state = MutableStateFlow(loadSortFilterState(context, PREF_KEYS))
    val state = _state.asStateFlow()

    private val _installers = MutableStateFlow<Map<String, String>>(emptyMap())
    val installers = _installers.asStateFlow()

    private val _metadata = MutableStateFlow<Map<String, InstalledAppMeta>>(emptyMap())
    val metadata = _metadata.asStateFlow()

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _listed = MutableStateFlow<List<String>>(emptyList())
    val listed = _listed.asStateFlow()

    /**
     * Enumerates installed packages and resolves per-package metadata used for sorting
     * and filtering. Done lazily on [Dispatchers.IO] so the VM constructor stays cheap;
     * subsequent state changes reuse this cached list.
     */
    private val enrichedPackages = viewModelScope.async(
        context = Dispatchers.IO,
        start = CoroutineStart.LAZY
    ) {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(PackageManager.GET_META_DATA)
            .filter { it.isValidApp(pm) }
            .filterNot { it.packageName in blacklist }
            .map { info ->
                val appInfo = info.applicationInfo!!
                EnrichedPackage(
                    info = info,
                    label = appInfo.loadLabel(pm).toString(),
                    installer = PackageUtil.getInstallerPackageName(context, info.packageName),
                    sizeBytes = (listOf(appInfo.sourceDir) + appInfo.splitSourceDirs.orEmpty())
                        .sumOf { runCatching { File(it).length() }.getOrDefault(0L) },
                    isSystem = appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
                )
            }

        // Build installer label map for the filter UI (packageName -> human label).
        _installers.value = packages.mapNotNull { it.installer }
            .toSet()
            .associateWith { resolveInstallerLabel(it) }

        // Per-app metadata lookup for the list item tertiary line.
        _metadata.value = packages.associateBy { it.packageName }

        packages
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val apps: Flow<PagingData<App>> = combine(
        _state,
        _query.debounce(SEARCH_DEBOUNCE_MS)
    ) { state, query -> state to query }
        .flatMapLatest { (state, query) ->
            val filteredSorted = enrichedPackages.await()
                .applyFilter(state)
                .applySearch(query)
                .applySort(state)
            _listed.value = filteredSorted.map { it.packageName }
            pagerFor(filteredSorted.chunked(GenericPagingSource.DEFAULT_PAGE_SIZE))
        }
        .cachedIn(viewModelScope)

    fun search(query: String) {
        _query.value = query
    }

    private fun pagerFor(chunks: List<List<InstalledAppMeta>>): Flow<PagingData<App>> =
        manualPager(pageSize = GenericPagingSource.DEFAULT_PAGE_SIZE) { page ->
            val chunk = chunks.getOrNull(page - 1)
                ?: return@manualPager PageResult(emptyList<App>(), hasMore = false)
            // Play only enriches the rows: the list is the device's. Apps Play does not
            // know (sideloaded, F-Droid, removed) must still show, and so must everything
            // when the request fails, instead of an empty "no apps" page.
            val fromPlay = runCatchingCancellable {
                webPlayClient.apps.details(chunk.map { it.packageName })
            }.onFailure { Log.w(TAG, "Couldn't enrich installed apps from Play", it) }
                .getOrDefault(emptyList())
            PageResult(mergeWithLocal(chunk, fromPlay), hasMore = page < chunks.size)
        }.flow

    fun favourite(packageNames: Collection<String>, loaded: List<App>) {
        val byName = loaded.associateBy { it.packageName }
        viewModelScope.launch(Dispatchers.IO) {
            val local = enrichedPackages.await().associateBy { it.packageName }
            favouriteDao.insertAll(
                packageNames.mapNotNull { name ->
                    byName[name]?.let { Favourite.fromApp(it, Favourite.Mode.MANUAL) }
                        ?: local[name]?.let {
                            Favourite(
                                packageName = name,
                                displayName = it.label,
                                iconURL = String(),
                                added = System.currentTimeMillis(),
                                mode = Favourite.Mode.MANUAL
                            )
                        }
                }
            )
        }
    }

    fun unfavourite(packageNames: Collection<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            favouriteDao.deleteAll(packageNames)
        }
    }

    fun updateState(newState: SortFilterState) {
        if (newState == _state.value) return
        _state.value = newState
        newState.save(context, PREF_KEYS)
    }

    private fun resolveInstallerLabel(packageName: String): String = try {
        val info = PackageUtil.getPackageInfo(context, packageName)
        info.applicationInfo?.loadLabel(context.packageManager)?.toString() ?: packageName
    } catch (_: Exception) {
        packageName
    }

    private data class EnrichedPackage(
        val info: PackageInfo,
        override val label: String,
        override val installer: String?,
        override val sizeBytes: Long,
        override val isSystem: Boolean
    ) : InstalledAppMeta {
        override val packageName: String get() = info.packageName
        override val firstInstallTime: Long get() = info.firstInstallTime
        override val lastUpdateTime: Long get() = info.lastUpdateTime
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 300L

        private val PREF_KEYS = SortFilterPrefKeys(
            sortBy = Preferences.PREFERENCE_INSTALLED_SORT_BY,
            sortOrder = Preferences.PREFERENCE_INSTALLED_SORT_ORDER,
            appTypes = Preferences.PREFERENCE_INSTALLED_APP_TYPES,
            installer = Preferences.PREFERENCE_INSTALLED_INSTALLER
        )
    }
}

internal fun mergeWithLocal(local: List<InstalledAppMeta>, remote: List<App>): List<App> {
    val fromPlay = remote.associateBy { it.packageName }
    return local.map {
        fromPlay[it.packageName]
            ?: App(packageName = it.packageName, displayName = it.label)
    }
}
