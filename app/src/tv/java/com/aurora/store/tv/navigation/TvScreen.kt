/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.navigation3.runtime.NavKey
import com.aurora.gplayapi.model.StreamCluster
import kotlinx.serialization.Serializable

/** Pages with a TV layout. The phone's `Screen` keys share the back stack for reused pages. */
@Serializable
sealed class TvScreen : NavKey {

    @Serializable
    data object Onboarding : TvScreen()

    /** The phone's sign-in page: checks the saved session, then opens Home or [packageName]. */
    @Serializable
    data class Login(val packageName: String? = null) : TvScreen()

    @Serializable
    data class Home(
        val section: HomeSection = HomeSection.APPS,
        val libraryTab: LibraryTab = LibraryTab.INSTALLED
    ) : TvScreen()

    @Serializable
    data class AppDetails(val packageName: String) : TvScreen()

    @Serializable
    data class DevProfile(val developerId: String) : TvScreen()

    @Serializable
    data class PublisherProfile(val publisherId: String) : TvScreen()

    @Serializable
    data class StreamBrowse(val streamCluster: StreamCluster) : TvScreen()

    @Serializable
    data class Browse(val title: String, val browseUrl: String) : TvScreen()

    @Serializable
    data class CategoryBrowse(val title: String, val browseUrl: String) : TvScreen()
}

enum class HomeSection { APPS, GAMES, SEARCH, UPDATES, LIBRARY }

enum class LibraryTab { INSTALLED, DOWNLOADS, FAVOURITES }
