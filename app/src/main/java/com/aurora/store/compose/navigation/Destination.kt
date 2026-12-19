/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.room.update.Update

/**
 * All navigation actions available to composable screens.
 * Screens emit one of these via a single `onNavigateTo: (Destination) -> Unit` callback.
 */
sealed class Destination {
    data class Splash(val packageName: String? = null) : Destination()
    data class Main(val initialTab: Int) : Destination()

    data class AppDetails(val packageName: String) : Destination()
    data class DevProfile(val devId: String) : Destination()
    data class AppUpdate(val update: Update) : Destination()

    data object Search : Destination()
    data object Downloads : Destination()
    data object Notifications : Destination()

    data class StreamBrowse(val cluster: StreamCluster) : Destination()
    data class ExpandedStreamBrowse(val title: String, val browseUrl: String) : Destination()
    data class CategoryBrowse(val category: Category) : Destination()
    data class PermissionRationale(val permissions: Set<PermissionType>) : Destination()

    data object Accounts : Destination()
    data class GoogleLogin(val addAccount: Boolean = false) : Destination()
    data object About : Destination()
    data object Favourite : Destination()
    data object Spoof : Destination()
    data object Installed : Destination()
    data object Blacklist : Destination()

    data object Settings : Destination()
    data object InstallationPreference : Destination()
    data object LanguagePreference : Destination()
    data object AccountsPreference : Destination()
    data object CompatibilityPreference : Destination()
    data object Dispenser : Destination()
    data object UIPreference : Destination()
    data object NotificationPreference : Destination()
    data object UpdatesPreference : Destination()
    data object SourceFilters : Destination()
    data object SecurityPreference : Destination()
}
