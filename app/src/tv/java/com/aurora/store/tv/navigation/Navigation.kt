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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.aurora.store.AuroraApp
import com.aurora.store.compose.composable.LocalLinkOpener
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.navigation.isShowing
import com.aurora.store.compose.navigation.popIfShowing
import com.aurora.store.compose.navigation.pushIfNew
import com.aurora.store.compose.ui.about.AboutScreen
import com.aurora.store.compose.ui.accounts.AccountsScreen
import com.aurora.store.compose.ui.accounts.GoogleLoginScreen
import com.aurora.store.compose.ui.blacklist.BlacklistScreen
import com.aurora.store.compose.ui.commons.PermissionRationaleRoute
import com.aurora.store.compose.ui.dispenser.DispenserScreen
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
import com.aurora.store.tv.ui.browse.CategoryBrowsePage
import com.aurora.store.tv.ui.browse.DevProfilePage
import com.aurora.store.tv.ui.browse.ExpandedBrowsePage
import com.aurora.store.tv.ui.browse.PublisherPage
import com.aurora.store.tv.ui.browse.StreamBrowsePage
import com.aurora.store.tv.ui.details.AppDetailsScreen
import com.aurora.store.tv.ui.home.HomeScreen
import com.aurora.store.tv.ui.link.LinkQrDialog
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

    val panel = SidePanelSceneStrategy.panel()
    var qrLink by remember { mutableStateOf<Pair<String, String>?>(null) }
    val openLink = remember { { url: String, title: String -> qrLink = title to url } }

    CompositionLocalProvider(LocalLinkOpener provides openLink) {
        NavDisplay(
            onBack = { backStack.removeLastOrNull() },
            backStack = backStack,
            sceneStrategies = listOf(SidePanelSceneStrategy(), SinglePaneSceneStrategy()),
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
                    HomeScreen(
                        initialSection = key.section,
                        initialLibraryTab = key.libraryTab,
                        onNavigateTo = navigateFrom(key)
                    )
                }
                entry<TvScreen.AppDetails> { key ->
                    AppDetailsScreen(
                        packageName = key.packageName,
                        onNavigateTo = navigateFrom(key)
                    )
                }
                entry<TvScreen.DevProfile> { key ->
                    DevProfilePage(developerId = key.developerId, onNavigateTo = navigateFrom(key))
                }
                entry<TvScreen.PublisherProfile> { key ->
                    PublisherPage(publisherId = key.publisherId, onNavigateTo = navigateFrom(key))
                }
                entry<TvScreen.StreamBrowse>(
                    clazzContentKey = { "StreamBrowse/${it.streamCluster.id}" }
                ) { key ->
                    StreamBrowsePage(
                        streamCluster = key.streamCluster,
                        onNavigateTo = navigateFrom(key)
                    )
                }
                entry<TvScreen.Browse> { key ->
                    ExpandedBrowsePage(
                        browseUrl = key.browseUrl,
                        defaultTitle = key.title,
                        onNavigateTo = navigateFrom(key)
                    )
                }
                entry<TvScreen.CategoryBrowse> { key ->
                    CategoryBrowsePage(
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
                entry<Screen.Accounts>(metadata = panel) {
                    AccountsScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.Blacklist>(metadata = panel) {
                    BlacklistScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.Notifications> { NotificationsScreen(onNavigateTo = navigateFrom(it)) }
                entry<Screen.Spoof>(metadata = panel) {
                    SpoofScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.Dispenser>(metadata = panel) { DispenserScreen() }
                entry<Screen.About>(metadata = panel) { AboutScreen() }
                entry<Screen.PermissionRationale>(metadata = panel) { key ->
                    PermissionRationaleRoute(requiredPermissions = key.requiredPermissions)
                }
                entry<Screen.Settings>(metadata = panel) {
                    SettingsScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.InstallationPreference>(metadata = panel) {
                    InstallationPreferenceScreen()
                }
                entry<Screen.LanguagePreference>(metadata = panel) {
                    LanguagePreferenceScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.AccountsPreference>(metadata = panel) {
                    AccountsPreferenceScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.CompatibilityPreference>(metadata = panel) {
                    CompatibilityPreferenceScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.UIPreference>(metadata = panel) { UIPreferenceScreen() }
                entry<Screen.NotificationPreference>(metadata = panel) {
                    NotificationPreferenceScreen()
                }
                entry<Screen.UpdatesPreference>(metadata = panel) {
                    UpdatesPreferenceScreen(onNavigateTo = navigateFrom(it))
                }
                entry<Screen.SourceFilters>(metadata = panel) { SourceFiltersScreen() }
                entry<Screen.SecurityPreference>(metadata = panel) { SecurityPreferenceScreen() }
            }
        )
        qrLink?.let { (title, url) ->
            LinkQrDialog(title = title, url = url, onDismiss = { qrLink = null })
        }
    }
}
