/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.blacklist

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.extensions.readTextCapped
import com.aurora.extensions.toast
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.compose.ui.commons.SortFilterPrefKeys
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.compose.ui.commons.applyFilter
import com.aurora.store.compose.ui.commons.applySort
import com.aurora.store.compose.ui.commons.loadSortFilterState
import com.aurora.store.compose.ui.commons.save
import com.aurora.store.data.event.BusEvent
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.data.model.BlacklistAppItem
import com.aurora.store.data.model.UpdateSkipReason
import com.aurora.store.data.providers.BlacklistProvider
import com.aurora.store.util.CertUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private const val TAG = "BlacklistViewModel"

@HiltViewModel
class BlacklistViewModel @Inject constructor(
    private val json: Json,
    private val updateHelper: UpdateHelper,
    private val blacklistProvider: BlacklistProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val exportJson = Json(json) { prettyPrint = true }

    private val isAuroraOnlyFilterEnabled =
        Preferences.getBoolean(context, Preferences.PREFERENCE_FILTER_AURORA_ONLY, false)
    private val isFDroidFilterEnabled =
        Preferences.getBoolean(
            context,
            Preferences.PREFERENCE_FILTER_FDROID,
            Preferences.DEFAULT_FILTER_FDROID
        )
    private val isExtendedUpdateEnabled =
        Preferences.getBoolean(context, Preferences.PREFERENCE_UPDATES_EXTENDED)
    private val installerFilters =
        Preferences.getStringSet(context, Preferences.PREFERENCE_FILTER_INSTALLERS)

    private val packages = MutableStateFlow<List<BlacklistAppItem>?>(null)

    val allPackages = packages.asStateFlow()
    private val searchQuery = MutableStateFlow("")

    private val _state = MutableStateFlow(loadSortFilterState(context, PREF_KEYS))
    val state = _state.asStateFlow()

    private val _installers = MutableStateFlow<Map<String, String>>(emptyMap())
    val installers = _installers.asStateFlow()

    val filteredPackages = combine(packages, _state, searchQuery) { all, state, query ->
        all?.applyFilter(state)?.applySort(state)?.let { filtered ->
            if (query.isBlank()) {
                filtered
            } else {
                filtered.filter {
                    it.displayName.contains(query, true) ||
                        it.packageName.contains(query, true)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val blacklist = mutableStateListOf<String>()

    init {
        blacklist.addAll(blacklistProvider.blacklist)
        fetchApps()
    }

    private fun fetchApps() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val isAuroraStoreApp = if (isAuroraOnlyFilterEnabled) {
                    CertUtil.auroraStoreAppFilter(context)
                } else {
                    null
                }
                val items = PackageUtil.getAllValidPackages(context)
                    .mapNotNull { it.toBlacklistAppItem(isAuroraStoreApp) }
                packages.value = items
                _installers.value = items.mapNotNull { it.installer }
                    .toSet()
                    .associateWith { resolveInstallerLabel(it) }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch apps", exception)
                // An empty list, not null, so the screen stops showing its loading indicator
                packages.value = emptyList()
            }
        }
    }

    private fun PackageInfo.toBlacklistAppItem(
        isAuroraStoreApp: ((String) -> Boolean)?
    ): BlacklistAppItem? {
        val icon = PackageUtil.getIconForPackage(context, packageName) ?: return null
        val appInfo = applicationInfo!!
        val installer = PackageUtil.getInstallerPackageName(context, packageName)
        return BlacklistAppItem(
            packageName = packageName,
            displayName = appInfo.loadLabel(context.packageManager).toString(),
            versionName = versionName ?: "",
            versionCode = PackageInfoCompat.getLongVersionCode(this),
            icon = icon,
            skipReason = skipReason(this, isAuroraStoreApp, installer),
            firstInstallTime = firstInstallTime,
            lastUpdateTime = lastUpdateTime,
            sizeBytes = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L),
            isSystem = appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            installer = installer
        )
    }

    fun search(query: String) {
        searchQuery.value = query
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

    /** Why update checks skip the app, in the order UpdateWorker applies its filters. */
    private fun skipReason(
        packageInfo: PackageInfo,
        isAuroraStoreApp: ((String) -> Boolean)?,
        installer: String?
    ): UpdateSkipReason? = when {
        !isExtendedUpdateEnabled && !packageInfo.applicationInfo!!.enabled -> {
            UpdateSkipReason.DISABLED
        }

        isAuroraStoreApp != null -> {
            UpdateSkipReason.NOT_FROM_AURORA.takeUnless {
                isAuroraStoreApp(packageInfo.packageName)
            }
        }

        isFDroidFilterEnabled && CertUtil.isFDroidApp(context, packageInfo.packageName) -> {
            UpdateSkipReason.FDROID
        }

        installer != null && installer in installerFilters -> UpdateSkipReason.INSTALLER

        else -> null
    }

    private fun show(stored: Set<String>?): Boolean {
        if (stored == null) {
            context.toast(R.string.toast_blacklist_unreadable)
            return false
        }
        blacklist.apply {
            clear()
            addAll(stored)
        }
        return true
    }

    private fun visiblePackages(): List<String> =
        filteredPackages.value.orEmpty().map { it.packageName }

    fun blacklist(packageName: String): Boolean {
        if (!show(blacklistProvider.blacklist(packageName))) return false
        AuroraApp.events.send(BusEvent.Blacklisted(packageName))
        return true
    }

    fun blacklistAll() {
        val visible = visiblePackages()
        if (visible.isEmpty()) return
        if (show(blacklistProvider.blacklistAll(visible))) {
            viewModelScope.launch { updateHelper.deleteUpdates(visible) }
        }
    }

    fun whitelist(packageName: String): Boolean = show(blacklistProvider.whitelist(packageName))

    fun whitelistAll() {
        val visible = visiblePackages()
        if (visible.isEmpty()) return
        show(blacklistProvider.whitelistAll(visible))
    }

    fun importBlacklist(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                requireNotNull(context.contentResolver.openInputStream(uri)).use {
                    val importedSet = json.decodeFromString<Set<String>>(it.readTextCapped())
                    val before = requireNotNull(blacklistProvider.readBlacklist()) {
                        "The stored blacklist cannot be read"
                    }.size

                    val stored = requireNotNull(blacklistProvider.blacklistAll(importedSet)) {
                        "The stored blacklist cannot be read"
                    }
                    withContext(Dispatchers.Main) {
                        blacklist.apply {
                            clear()
                            addAll(stored)
                        }
                    }
                    updateHelper.deleteUpdates(importedSet)
                    val added = stored.size - before
                    context.toast(
                        if (added > 0) {
                            context.resources.getQuantityString(
                                R.plurals.hidden_import_added,
                                added,
                                added
                            )
                        } else {
                            context.getString(R.string.hidden_import_none)
                        }
                    )
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to import blacklist", exception)
                context.toast(R.string.toast_black_import_failed)
            }
        }
    }

    fun exportBlacklist(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                requireNotNull(context.contentResolver.openOutputStream(uri)).use {
                    val stored = requireNotNull(blacklistProvider.readBlacklist()) {
                        "The stored blacklist cannot be read"
                    }
                    it.write(exportJson.encodeToString(stored).encodeToByteArray())
                }
                context.toast(R.string.toast_black_export_success)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to export blacklist", exception)
                context.toast(R.string.toast_black_export_failed)
            }
        }
    }

    companion object {
        private val PREF_KEYS = SortFilterPrefKeys(
            sortBy = Preferences.PREFERENCE_BLACKLIST_SORT_BY,
            sortOrder = Preferences.PREFERENCE_BLACKLIST_SORT_ORDER,
            appTypes = Preferences.PREFERENCE_BLACKLIST_APP_TYPES,
            installer = Preferences.PREFERENCE_BLACKLIST_INSTALLER
        )
    }
}
