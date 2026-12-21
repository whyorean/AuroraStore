/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.data.room.update.Update
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RoutesTest {

    @Test
    fun mainTabsOpenTheirHomeSections() {
        assertThat(Destination.Main(0).toTvKey()).isEqualTo(TvScreen.Home(HomeSection.APPS))
        assertThat(Destination.Main(1).toTvKey()).isEqualTo(TvScreen.Home(HomeSection.GAMES))
        assertThat(Destination.Main(2).toTvKey()).isEqualTo(TvScreen.Home(HomeSection.UPDATES))
    }

    @Test
    fun splashOpensLogin() {
        assertThat(Destination.Splash().toTvKey()).isEqualTo(TvScreen.Login())
        assertThat(Destination.Splash("a").toTvKey())
            .isEqualTo(TvScreen.Login(TvScreen.AppDetails("a")))
    }

    @Test
    fun browsingOpensTvPages() {
        assertThat(Destination.AppDetails("a").toTvKey()).isEqualTo(TvScreen.AppDetails("a"))
        assertThat(Destination.DevProfile("d").toTvKey()).isEqualTo(TvScreen.DevProfile("d"))
        assertThat(Destination.Search.toTvKey()).isEqualTo(TvScreen.Home(HomeSection.SEARCH))
        assertThat(Destination.ExpandedStreamBrowse("t", "u").toTvKey())
            .isEqualTo(TvScreen.Browse("t", "u"))
    }

    @Test
    fun yourAppsOpenThePhoneScreens() {
        assertThat(Destination.Downloads.toTvKey()).isEqualTo(Screen.Downloads)
        assertThat(Destination.Installed.toTvKey()).isEqualTo(Screen.Installed)
        assertThat(Destination.Favourite.toTvKey()).isEqualTo(Screen.Favourite)
    }

    @Test
    fun settingsPagesReuseThePhoneScreens() {
        assertThat(Destination.Settings.toTvKey()).isEqualTo(Screen.Settings)
        assertThat(Destination.Accounts.toTvKey()).isEqualTo(Screen.Accounts)
        assertThat(Destination.GoogleLogin(true).toTvKey()).isEqualTo(Screen.GoogleLogin(true))
        assertThat(Destination.InstallationPreference.toTvKey())
            .isEqualTo(Screen.InstallationPreference)
        assertThat(Destination.Blacklist.toTvKey()).isEqualTo(Screen.Blacklist)
    }

    @Test
    fun updateSheetHasNoPage() {
        assertThat(Destination.AppUpdate(UPDATE).toTvKey()).isNull()
    }

    @Test
    fun trustedScreensMapLikeDestinations() {
        assertThat(Screen.AppDetails("a").toTvKey()).isEqualTo(TvScreen.AppDetails("a"))
        assertThat(Screen.Main(2).toTvKey()).isEqualTo(TvScreen.Home(HomeSection.UPDATES))
        assertThat(Screen.Splash("a").toTvKey()).isEqualTo(TvScreen.Login(TvScreen.AppDetails("a")))
        assertThat(Screen.InstallationPreference.toTvKey())
            .isEqualTo(Screen.InstallationPreference)
        assertThat(Screen.Onboarding.toTvKey()).isEqualTo(TvScreen.Onboarding)
    }

    @Test
    fun afterLoginOpensHomeThenTheTarget() {
        assertThat(TvScreen.Login().afterLogin()).containsExactly(TvScreen.Home())
        assertThat(TvScreen.Login(TvScreen.AppDetails("a")).afterLogin())
            .containsExactly(TvScreen.Home(), TvScreen.AppDetails("a")).inOrder()
        assertThat(TvScreen.Login(TvScreen.Home(HomeSection.UPDATES)).afterLogin())
            .containsExactly(TvScreen.Home(HomeSection.UPDATES))
    }

    private companion object {
        val UPDATE = Update(
            packageName = "a",
            versionCode = 1,
            versionName = "1",
            displayName = "A",
            iconURL = "",
            changelog = "",
            id = 1,
            developerName = "",
            size = 0,
            updatedOn = "",
            hasValidCert = true,
            offerType = 0,
            fileList = emptyList(),
            sharedLibs = emptyList()
        )
    }
}
