/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.navigation3.runtime.NavKey
import com.aurora.gplayapi.model.Artwork
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.navigation.slim
import com.aurora.store.compose.ui.main.MainTab

/** Where a phone destination opens on TV: a TV page, or the phone page itself. Null for none. */
fun Destination.toTvKey(): NavKey? = when (this) {
    is Destination.Splash -> Screen.Splash(packageName).toTvKey()
    is Destination.Main -> Screen.Main(initialTab).toTvKey()
    is Destination.AppDetails -> TvScreen.AppDetails(packageName)
    is Destination.DevProfile -> TvScreen.DevProfile(devId)
    is Destination.AppUpdate -> null
    Destination.Search -> TvScreen.Home(HomeSection.SEARCH)
    Destination.Downloads -> Screen.Downloads.toTvKey()
    Destination.Notifications -> Screen.Notifications
    is Destination.StreamBrowse -> TvScreen.StreamBrowse(cluster.slimWithBanners())
    is Destination.ExpandedStreamBrowse -> TvScreen.Browse(title, browseUrl)
    is Destination.CategoryBrowse -> TvScreen.CategoryBrowse(category.title, category.browseUrl)
    is Destination.PermissionRationale -> Screen.PermissionRationale(permissions)
    Destination.Accounts -> Screen.Accounts
    is Destination.GoogleLogin -> Screen.GoogleLogin(addAccount)
    Destination.About -> Screen.About
    Destination.Favourite -> Screen.Favourite.toTvKey()
    Destination.Spoof -> Screen.Spoof
    Destination.Installed -> Screen.Installed.toTvKey()
    Destination.Blacklist -> Screen.Blacklist
    Destination.Settings -> Screen.Settings
    Destination.InstallationPreference -> Screen.InstallationPreference
    Destination.LanguagePreference -> Screen.LanguagePreference
    Destination.AccountsPreference -> Screen.AccountsPreference
    Destination.CompatibilityPreference -> Screen.CompatibilityPreference
    Destination.Dispenser -> Screen.Dispenser
    Destination.UIPreference -> Screen.UIPreference
    Destination.NotificationPreference -> Screen.NotificationPreference
    Destination.UpdatesPreference -> Screen.UpdatesPreference
    Destination.SourceFilters -> Screen.SourceFilters
    Destination.SecurityPreference -> Screen.SecurityPreference
}

/** Where a phone page, as links and notifications name it, opens on TV. */
fun Screen.toTvKey(): NavKey = when (this) {
    is Screen.Splash -> TvScreen.Login(packageName)
    is Screen.Main -> TvScreen.Home(homeSection(initialTab))
    Screen.Onboarding -> TvScreen.Onboarding
    is Screen.AppDetails -> TvScreen.AppDetails(packageName)
    is Screen.DevProfile -> TvScreen.DevProfile(developerId)
    is Screen.PublisherProfile -> TvScreen.PublisherProfile(publisherId)
    is Screen.Search -> TvScreen.Home(HomeSection.SEARCH)
    Screen.Installed -> TvScreen.Home(HomeSection.LIBRARY, LibraryTab.INSTALLED)
    Screen.Downloads -> TvScreen.Home(HomeSection.LIBRARY, LibraryTab.DOWNLOADS)
    Screen.Favourite -> TvScreen.Home(HomeSection.LIBRARY, LibraryTab.FAVOURITES)
    is Screen.StreamBrowse -> TvScreen.StreamBrowse(streamCluster)
    is Screen.ExpandedStreamBrowse -> TvScreen.Browse(title, browseUrl)
    is Screen.CategoryBrowse -> TvScreen.CategoryBrowse(title, browseUrl)
    else -> this
}

private fun homeSection(tab: Int): HomeSection = when (MainTab.entries.getOrNull(tab)) {
    MainTab.GAMES -> HomeSection.GAMES
    MainTab.UPDATES -> HomeSection.UPDATES
    else -> HomeSection.APPS
}

private fun StreamCluster.slimWithBanners(): StreamCluster = slim().let { slim ->
    slim.copy(
        apps = slim.apps.zip(apps) { small, full ->
            small.copy(coverArtwork = Artwork(url = full.coverArtwork.url))
        }
    )
}
