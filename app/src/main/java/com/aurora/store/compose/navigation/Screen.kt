/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import android.os.Parcelable
import androidx.navigation3.runtime.NavKey
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.PermissionType
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler
import kotlinx.serialization.Serializable

/**
 * Destinations for navigation in compose.
 *
 * [StreamCluster] is a gplayapi-v4 model, and `core` deliberately has no `Parcelable` (no
 * Android dependency at all), so [StreamBrowse] round-trips it through [StreamClusterParceler]
 * rather than through generated `@Parcelize` field-by-field code.
 */
@Parcelize
@Serializable
sealed class Screen : NavKey, Parcelable {

    companion object {
        const val PARCEL_KEY = "SCREEN"
    }

    @Serializable
    data object Blacklist : Screen()

    @Serializable
    data class DevProfile(val developerId: String) : Screen()

    @Serializable
    data class PublisherProfile(val publisherId: String) : Screen()

    @Serializable
    data class AppDetails(val packageName: String) : Screen()

    @Serializable
    data class Search(val query: String = "") : Screen()

    @Serializable
    data class PermissionRationale(val requiredPermissions: Set<PermissionType>) : Screen()

    @Serializable
    data object Downloads : Screen()

    @Serializable
    data object Notifications : Screen()

    @Serializable
    data object Accounts : Screen()

    @Serializable
    data class GoogleLogin(val addAccount: Boolean = false) : Screen()

    @Serializable
    data object About : Screen()

    @Serializable
    data object Favourite : Screen()

    @Serializable
    data object Onboarding : Screen()

    @Serializable
    data object Spoof : Screen()

    @Serializable
    data object Dispenser : Screen()

    @Serializable
    data object Installed : Screen()

    @Serializable
    @TypeParceler<StreamCluster, StreamClusterParceler>
    data class StreamBrowse(val streamCluster: StreamCluster) : Screen()

    @Serializable
    data class ExpandedStreamBrowse(val title: String, val browseUrl: String) : Screen()

    @Serializable
    data class CategoryBrowse(val title: String, val browseUrl: String) : Screen()

    @Serializable
    data object Settings : Screen()

    @Serializable
    data object InstallationPreference : Screen()

    @Serializable
    data object LanguagePreference : Screen()

    @Serializable
    data object AccountsPreference : Screen()

    @Serializable
    data object CompatibilityPreference : Screen()

    @Serializable
    data object UIPreference : Screen()

    @Serializable
    data object NotificationPreference : Screen()

    @Serializable
    data object UpdatesPreference : Screen()

    @Serializable
    data object SourceFilters : Screen()

    @Serializable
    data object SecurityPreference : Screen()

    @Serializable
    data class Splash(
        val packageName: String? = null,
        val resume: List<Screen> = emptyList()
    ) : Screen()

    @Serializable
    data class Main(val initialTab: Int = 0) : Screen()
}
