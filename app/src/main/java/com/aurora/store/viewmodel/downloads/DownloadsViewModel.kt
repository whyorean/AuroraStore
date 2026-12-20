/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.downloads

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.insertSeparators
import androidx.paging.map
import com.aurora.store.AuroraApp
import com.aurora.store.compose.ui.commons.SortOrder
import com.aurora.store.compose.ui.downloads.DownloadSort
import com.aurora.store.compose.ui.downloads.loadDownloadSort
import com.aurora.store.compose.ui.downloads.save
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.DownloadGroup
import com.aurora.store.data.paging.GenericPagingSource.Companion.pager
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.work.ExportWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DownloadsViewModel"

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadHelper: DownloadHelper,
    private val appInstaller: AppInstaller,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val pagedDownloads = MutableStateFlow<PagingData<Download>>(PagingData.empty())

    private val pendingClears = MutableStateFlow<Map<String, Download>>(emptyMap())

    val downloads = combine(pagedDownloads, pendingClears) { data, pending ->
        data.filter { it.key !in pending }
            .map<Download, DownloadRow> { DownloadRow.Item(it) }
            .insertSeparators { before, after ->
                DownloadGroup.headerBetween(
                    (before as? DownloadRow.Item)?.download?.status,
                    (after as? DownloadRow.Item)?.download?.status
                )?.let { DownloadRow.Header(it) }
            }
    }

    val counts = combine(downloadHelper.downloadsList, pendingClears) { downloads, pending ->
        DownloadCounts.of(downloads.filter { it.key !in pending })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadCounts())

    private val _sort = MutableStateFlow(loadDownloadSort(context))
    val sort = _sort.asStateFlow()

    init {
        getPagedDownloads()
    }

    fun updateSort(sort: DownloadSort) {
        if (sort == _sort.value) return
        _sort.value = sort
        sort.save(context)
    }

    fun cancel(download: Download) {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.cancelDownload(download.packageName, download.versionCode)
        }
    }

    fun cancelAll() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.cancelAll()
        }
    }

    /**
     * Its files go once [commitClear] runs, unless undone. The Undo message decides, even
     * after this screen is left, so nothing is committed when this view model goes.
     */
    fun clear(download: Download) {
        pendingClears.update { it + (download.key to download) }
    }

    fun undoClear(key: String) {
        pendingClears.update { it - key }
    }

    /** Deletes unless it changed since: a download restarted meanwhile keeps its files. */
    fun commitClear(key: String) {
        val staged = pendingClears.value[key] ?: return
        // The message can outlive this screen, so the delete can't run in its scope
        AuroraApp.scope.launch {
            val current = downloadHelper.getDownload(staged.packageName, staged.versionCode)
            if (current?.status == staged.status) {
                downloadHelper.clearDownload(staged.packageName, staged.versionCode)
            }
            pendingClears.update { it - key }
        }
    }

    fun retry(download: Download) {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.retryDownload(download.packageName, download.versionCode)
        }
    }

    fun clearFinished() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.clearFinishedDownloads()
        }
    }

    fun clearAll() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.clearAllDownloads()
        }
    }

    fun install(download: Download) {
        // Staging copies every APK and the root probe blocks, neither belongs on the main thread
        viewModelScope.launch(Dispatchers.IO) {
            try {
                appInstaller.getPreferredInstaller(notifyOnFallback = true).install(download)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to install ${download.packageName}", exception)
            }
        }
    }

    fun export(key: String, uri: Uri) {
        val packageName = key.substringBeforeLast('/')
        val versionCode = key.substringAfterLast('/').toLongOrNull() ?: return
        viewModelScope.launch {
            val download = downloadHelper.getDownload(packageName, versionCode)
            if (download != null) {
                ExportWorker.exportDownloadedApp(context, download, uri)
            } else {
                Log.w(TAG, "$packageName was removed from downloads before it could be exported")
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getPagedDownloads() {
        _sort
            .flatMapLatest { sort ->
                pager {
                    downloadHelper.pagedDownloads(sort.sortBy, sort.sortOrder == SortOrder.ASC)
                }.flow
            }
            .cachedIn(viewModelScope)
            .onEach { pagedDownloads.value = it }
            .launchIn(viewModelScope)
    }
}
