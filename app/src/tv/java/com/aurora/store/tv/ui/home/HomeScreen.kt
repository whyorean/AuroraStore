/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.Icon
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.NavigationDrawerScope
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.ContentType
import com.aurora.store.R
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.commons.AccountAvatar
import com.aurora.store.compose.ui.commons.AccountIdentity
import com.aurora.store.tv.navigation.HomeSection
import com.aurora.store.tv.navigation.LibraryTab
import com.aurora.store.tv.ui.library.LibrarySection
import com.aurora.store.viewmodel.commons.MoreViewModel
import com.aurora.store.viewmodel.homestream.StreamViewModel
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    initialSection: HomeSection,
    initialLibraryTab: LibraryTab,
    onNavigateTo: (Destination) -> Unit
) {
    val onAppClick: (String) -> Unit = { onNavigateTo(Destination.AppDetails(it)) }

    // Saved: opening an app's details tears Home down
    var section by rememberSaveable { mutableStateOf(initialSection) }

    val contentFocusRequester = remember { FocusRequester() }
    val accountViewModel: MoreViewModel = hiltViewModel()

    // Coming back from details, focus would otherwise land in the sidebar and open it
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { contentFocusRequester.requestFocus() }
    }

    // One each: a shared one would blank one section while the other loads
    val appsViewModel: StreamViewModel = hiltViewModel(key = "tv_stream_apps")
    val gamesViewModel: StreamViewModel = hiltViewModel(key = "tv_stream_games")

    LoadOnFirstVisit(section) { visited ->
        when (visited) {
            HomeSection.APPS -> appsViewModel.getStreamBundle(ContentType.APPLICATION)
            HomeSection.GAMES -> gamesViewModel.getStreamBundle(ContentType.GAME)
            else -> Unit
        }
    }

    var checkUpdates by remember { mutableStateOf(false) }
    CheckUpdatesOnFirstVisit(section) { checkUpdates = true }

    val appsState by appsViewModel.liveData.observeAsState()
    val gamesState by gamesViewModel.liveData.observeAsState()

    HomeDrawer(
        modifier = Modifier.fillMaxSize(),
        contentFocusRequester = contentFocusRequester,
        drawerContent = { drawerValue ->
            Column {
                DrawerHeader(open = drawerValue == DrawerValue.Open)
                HomeDrawerItems(
                    section = section,
                    account = AccountIdentity.of(accountViewModel.authProvider),
                    onSection = { section = it },
                    onNavigateTo = onNavigateTo
                )
            }
        }
    ) {
        when (section) {
            HomeSection.APPS -> StoreTabs(
                type = ContentType.APPLICATION,
                forYou = appsState,
                onRetryForYou = { appsViewModel.getStreamBundle(ContentType.APPLICATION) },
                onLoadMoreForYou = { appsViewModel.observe(ContentType.APPLICATION) },
                onNavigateTo = onNavigateTo
            )
            HomeSection.GAMES -> StoreTabs(
                type = ContentType.GAME,
                forYou = gamesState,
                onRetryForYou = { gamesViewModel.getStreamBundle(ContentType.GAME) },
                onLoadMoreForYou = { gamesViewModel.observe(ContentType.GAME) },
                onNavigateTo = onNavigateTo
            )
            HomeSection.SEARCH -> SearchSection(onAppClick = onAppClick)
            HomeSection.UPDATES -> UpdatesSection(
                onAppClick = onAppClick,
                checkNow = checkUpdates,
                onChecked = { checkUpdates = false },
                onNavigateTo = onNavigateTo
            )
            HomeSection.LIBRARY -> LibrarySection(
                initialTab = initialLibraryTab,
                onNavigateTo = onNavigateTo
            )
        }
    }
}

private class DrawerEntry(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val section: HomeSection? = null,
    val destination: Destination? = null
)

private val DRAWER = listOf(
    DrawerEntry(R.string.title_apps, R.drawable.ic_apps, section = HomeSection.APPS),
    DrawerEntry(R.string.title_games, R.drawable.ic_games, section = HomeSection.GAMES),
    DrawerEntry(
        R.string.action_search,
        R.drawable.ic_search_suggestion,
        section = HomeSection.SEARCH
    ),
    DrawerEntry(R.string.title_updates, R.drawable.ic_updates, section = HomeSection.UPDATES),
    DrawerEntry(
        R.string.title_apps_games,
        R.drawable.ic_installed_apps,
        section = HomeSection.LIBRARY
    ),
    DrawerEntry(
        R.string.title_account_manager,
        R.drawable.ic_account,
        destination = Destination.Accounts
    ),
    DrawerEntry(
        R.string.title_settings,
        R.drawable.ic_menu_settings,
        destination = Destination.Settings
    )
)

/**
 * The sidebar and the area beside it. Focus that lands in the sidebar without the remote moving
 * it there, such as when the focused item beside it goes away, goes back beside it instead of
 * opening the sidebar.
 */
@Composable
internal fun HomeDrawer(
    drawerContent: @Composable NavigationDrawerScope.(DrawerValue) -> Unit,
    modifier: Modifier = Modifier,
    contentFocusRequester: FocusRequester = remember { FocusRequester() },
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val navigating = remember { BooleanArray(1) }
    val drawerHadFocus = remember { BooleanArray(1) }
    NavigationDrawer(
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key in MoveKeys) {
                // Focus moves after the key event is dispatched, so the flag outlives it
                navigating[0] = true
                scope.launch {
                    awaitFrame()
                    navigating[0] = false
                }
            }
            false
        },
        drawerContent = { drawerValue ->
            Box(
                modifier = Modifier.onFocusChanged { state ->
                    if (state.hasFocus && !drawerHadFocus[0] && !navigating[0]) {
                        scope.launch { runCatching { contentFocusRequester.requestFocus() } }
                    }
                    drawerHadFocus[0] = state.hasFocus
                }
            ) {
                drawerContent(drawerValue)
            }
        }
    ) {
        Box(modifier = Modifier.focusGroup().focusRequester(contentFocusRequester)) {
            content()
        }
    }
}

private val MoveKeys = setOf(
    Key.DirectionUp,
    Key.DirectionDown,
    Key.DirectionLeft,
    Key.DirectionRight,
    Key.Back
)

@Composable
internal fun NavigationDrawerScope.HomeDrawerItems(
    section: HomeSection,
    account: AccountIdentity,
    onSection: (HomeSection) -> Unit,
    onNavigateTo: (Destination) -> Unit
) {
    Column(modifier = Modifier.selectableGroup()) {
        DRAWER.forEach { item ->
            NavigationDrawerItem(
                selected = item.section != null && item.section == section,
                onClick = {
                    item.section?.let(onSection)
                    item.destination?.let(onNavigateTo)
                },
                leadingContent = {
                    if (item.destination == Destination.Accounts) {
                        AccountAvatar(identity = account)
                    } else {
                        Icon(painter = painterResource(item.icon), contentDescription = null)
                    }
                }
            ) {
                Text(stringResource(item.label))
            }
        }
    }
}

/** Calls [load] the first time each section is shown while Home is on screen. */
@Composable
internal fun LoadOnFirstVisit(section: HomeSection, load: (HomeSection) -> Unit) {
    // Not saveable: the view models it loads into don't survive the process being killed
    val visited = remember { mutableStateListOf<HomeSection>() }
    LaunchedEffect(section) {
        if (section !in visited) {
            visited.add(section)
            load(section)
        }
    }
}

/** Calls [check] the first time Updates opens, and not again on coming back to it. */
@Composable
internal fun CheckUpdatesOnFirstVisit(section: HomeSection, check: () -> Unit) {
    var checked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(section) {
        if (section == HomeSection.UPDATES && !checked) {
            checked = true
            check()
        }
    }
}
