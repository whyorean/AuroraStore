/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import com.aurora.store.AuroraApp
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.data.model.AppMarkers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

@Singleton
class AppMarkersProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val updateHelper: UpdateHelper
) {

    private val installedPackages: Flow<Set<String>> = AuroraApp.events.installerEvent
        .filter { it is InstallerEvent.Installed || it is InstallerEvent.Uninstalled }
        .map { }
        .onStart { emit(Unit) }
        // A batch of updates sends one event per app: one query covers all that are waiting
        .conflate()
        .map {
            context.packageManager.getInstalledPackages(0).mapTo(HashSet()) { it.packageName }
        }
        .flowOn(Dispatchers.IO)

    val markers: Flow<AppMarkers> = combine(
        installedPackages,
        updateHelper.updates
    ) { installed, updates ->
        AppMarkers(
            installed = installed,
            updatable = updates.orEmpty().mapTo(HashSet()) { it.packageName }
        )
    }
}
