/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.aurora.store.AuroraApp
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.navigation.isShowing
import com.aurora.store.compose.navigation.popIfShowing
import com.aurora.store.compose.navigation.pushIfNew
import com.aurora.store.compose.ui.about.AboutScreen
import com.aurora.store.compose.ui.accounts.AccountsScreen
import com.aurora.store.compose.ui.accounts.GoogleLoginScreen
import com.aurora.store.compose.ui.blacklist.BlacklistScreen
import com.aurora.store.compose.ui.commons.CategoryBrowseScreen
import com.aurora.store.compose.ui.commons.ExpandedStreamBrowseScreen
import com.aurora.store.compose.ui.commons.PermissionRationaleRoute
import com.aurora.store.compose.ui.commons.StreamBrowseScreen
import com.aurora.store.compose.ui.dev.DevProfileScreen
import com.aurora.store.compose.ui.dispenser.DispenserScreen
import com.aurora.store.compose.ui.downloads.DownloadsScreen
import com.aurora.store.compose.ui.favourite.FavouriteScreen
import com.aurora.store.compose.ui.installed.InstalledScreen
import com.aurora.store.compose.ui.notifications.NotificationsScreen
import com.aurora.store.compose.ui.preferences.NotificationPreferenceScreen
import com.aurora.store.compose.ui.preferences.SettingsScreen
import com.aurora.store.compose.ui.preferences.UIPreferenceScreen
import com.aurora.store.compose.ui.preferences.accounts.AccountsPreferenceScreen
import com.aurora.store.compose.ui.preferences.compatibility.CompatibilityPreferenceScreen
import com.aurora.store.compose.ui.preferences.installation.InstallationPreferenceScreen
import com.aurora.store.compose.ui.preferences.language.LanguagePreferenceScreen
import com.aurora.store.compose.ui.preferences.security.SecurityPreferenceScreen
import com.aurora.store.compose.ui.preferences.updates.SourceFiltersScreen
import com.aurora.store.compose.ui.preferences.updates.UpdatesPreferenceScreen
import com.aurora.store.compose.ui.splash.SplashScreen
import com.aurora.store.compose.ui.spoof.SpoofScreen
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.tv.ui.details.AppDetailsScreen
import com.aurora.store.tv.ui.home.HomeScreen
import com.aurora.store.tv.ui.onboarding.OnboardingScreen

@Composable
fun Navigation(startDestination: NavKey) {
    val backStack = rememberNavBackStack(startDestination)

    LaunchedEffect(Unit) {
        AuroraApp.events.authEvent.collect { event ->
            if (event is AuthEvent.SessionExpired && backStack.lastOrNull() !is TvScreen.Login) {
                backStack.clear()
                backStack.add(TvScreen.Login(event.packageName))
            }
        }
    }

    fun open(key: NavKey) {
        when (key) {
            TvScreen.Onboarding, is TvScreen.Login, is TvScreen.Home -> {
                backStack.clear()
                backStack.add(key)
            }
            else -> backStack.pushIfNew(key)
        }
    }

    /** Taps on two items at once both arrive; only the page still on top may open another. */
    fun navigateFrom(source: NavKey): (Destination) -> Unit = { destination ->
        if (backStack.isShowing(source)) destination.toTvKey()?.let(::open)
    }

    NavDisplay(
        onBack = { backStack.removeLastOrNull() },
        backStack = backStack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        transitionSpec = {
            slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                initialOffsetX = { it }
            ) togetherWith slideOutHorizontally(targetOffsetX = { -it })
        },
        popTransitionSpec = {
            slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                initialOffsetX = { -it }
            ) togetherWith slideOutHorizontally(targetOffsetX = { it })
        },
        predictivePopTransitionSpec = {
            slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                initialOffsetX = { -it }
            ) togetherWith slideOutHorizontally(targetOffsetX = { it })
        },
        entryProvider = entryProvider {
            entry<TvScreen.Onboarding> {
                OnboardingScreen(onFinished = { open(TvScreen.Login()) })
            }
            entry<TvScreen.Login> { key ->
                SplashScreen(
                    deepLinkPackageName = key.packageName,
                    onNavigateTo = { destination ->
                        val target = destination.toTvKey()
                        when {
                            !backStack.isShowing(key) || target == null -> Unit
                            target is TvScreen.AppDetails || target is TvScreen.DevProfile -> {
                                backStack.clear()
                                backStack.addAll(listOf(TvScreen.Home(), target))
                            }
                            else -> open(target)
                        }
                    }
                )
            }
            entry<TvScreen.Home> { key ->
                HomeScreen(initialSection = key.section, onNavigateTo = navigateFrom(key))
            }
            entry<TvScreen.AppDetails> { key ->
                AppDetailsScreen(packageName = key.packageName)
            }
            entry<TvScreen.DevProfile> { key ->
                DevProfileScreen(developerId = key.developerId, onNavigateTo = navigateFrom(key))
            }
            entry<TvScreen.PublisherProfile> { key ->
                DevProfileScreen(publisherId = key.publisherId, onNavigateTo = navigateFrom(key))
            }
            entry<TvScreen.StreamBrowse>(
                clazzContentKey = { "StreamBrowse/${it.streamCluster.id}" }
            ) { key ->
                StreamBrowseScreen(
                    streamCluster = key.streamCluster,
                    onNavigateTo = navigateFrom(key)
                )
            }
            entry<TvScreen.Browse> { key ->
                ExpandedStreamBrowseScreen(
                    browseUrl = key.browseUrl,
                    defaultTitle = key.title,
                    onNavigateTo = navigateFrom(key)
                )
            }
            entry<TvScreen.CategoryBrowse> { key ->
                CategoryBrowseScreen(
                    title = key.title,
                    browseUrl = key.browseUrl,
                    onNavigateTo = navigateFrom(key)
                )
            }

            entry<Screen.GoogleLogin> { key ->
                GoogleLoginScreen(
                    addAccount = key.addAccount,
                    onNavigateTo = navigateFrom(key),
                    onClose = { backStack.popIfShowing(key) }
                )
            }
            entry<Screen.Accounts> { AccountsScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Downloads> { DownloadsScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Installed> { InstalledScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Favourite> { FavouriteScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Blacklist> { BlacklistScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Notifications> { NotificationsScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Spoof> { SpoofScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.Dispenser> { DispenserScreen() }
            entry<Screen.About> { AboutScreen() }
            entry<Screen.PermissionRationale> { key ->
                PermissionRationaleRoute(requiredPermissions = key.requiredPermissions)
            }
            entry<Screen.Settings> { SettingsScreen(onNavigateTo = navigateFrom(it)) }
            entry<Screen.InstallationPreference> { InstallationPreferenceScreen() }
            entry<Screen.LanguagePreference> {
                LanguagePreferenceScreen(onNavigateTo = navigateFrom(it))
            }
            entry<Screen.AccountsPreference> {
                AccountsPreferenceScreen(onNavigateTo = navigateFrom(it))
            }
            entry<Screen.CompatibilityPreference> {
                CompatibilityPreferenceScreen(onNavigateTo = navigateFrom(it))
            }
            entry<Screen.UIPreference> { UIPreferenceScreen() }
            entry<Screen.NotificationPreference> { NotificationPreferenceScreen() }
            entry<Screen.UpdatesPreference> {
                UpdatesPreferenceScreen(onNavigateTo = navigateFrom(it))
            }
            entry<Screen.SourceFilters> { SourceFiltersScreen() }
            entry<Screen.SecurityPreference> { SecurityPreferenceScreen() }
        }
    )
}
