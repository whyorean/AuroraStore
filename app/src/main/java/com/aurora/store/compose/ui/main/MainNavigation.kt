/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.main

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingActionButtonElevation
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.aurora.extensions.isWindowCompact
import com.aurora.store.R
import com.aurora.store.compose.composable.badgeText

@Composable
internal fun MainScaffold(
    selectedTab: Int,
    updateCount: Int,
    onTabClick: (Int) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val useRail = !currentWindowAdaptiveInfoV2().isWindowCompact
    // On its side a phone's camera cutout and navigation buttons can be on the rail's edge
    val railInsets = NavigationRailDefaults.windowInsets.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Start)
    )

    Row(modifier = Modifier.fillMaxSize()) {
        if (useRail) {
            NavigationRail(
                windowInsets = railInsets,
                header = {
                    SearchButton(
                        onClick = onSearchClick,
                        elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation()
                    )
                }
            ) {
                MainTab.entries.forEachIndexed { index, tab ->
                    NavigationRailItem(
                        selected = selectedTab == index,
                        onClick = { onTabClick(index) },
                        icon = { MainTabIcon(tab = tab, updateCount = updateCount) },
                        label = { Text(stringResource(tab.labelRes)) }
                    )
                }
            }
        }

        Scaffold(
            modifier = modifier
                .weight(1f)
                .then(
                    if (useRail) {
                        Modifier.consumeWindowInsets(
                            WindowInsets.systemBars.union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Start)
                        )
                    } else {
                        Modifier
                    }
                ),
            topBar = topBar,
            snackbarHost = snackbarHost,
            floatingActionButton = {
                if (!useRail) SearchButton(onClick = onSearchClick)
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { onTabClick(index) },
                                icon = { MainTabIcon(tab = tab, updateCount = updateCount) },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }
            },
            content = content
        )
    }
}

@Composable
private fun SearchButton(
    onClick: () -> Unit,
    elevation: FloatingActionButtonElevation =
        FloatingActionButtonDefaults.elevation()
) {
    FloatingActionButton(onClick = onClick, elevation = elevation) {
        Icon(
            painter = painterResource(R.drawable.ic_round_search),
            contentDescription = stringResource(R.string.action_search)
        )
    }
}

@Composable
private fun MainTabIcon(tab: MainTab, updateCount: Int) {
    if (tab == MainTab.UPDATES && updateCount > 0) {
        val badgeLabel = pluralStringResource(
            R.plurals.notification_updates_available,
            updateCount,
            updateCount
        )
        BadgedBox(
            badge = {
                Badge(
                    modifier = Modifier.clearAndSetSemantics { contentDescription = badgeLabel }
                ) {
                    Text(badgeText(updateCount))
                }
            }
        ) {
            Icon(painter = painterResource(tab.iconRes), contentDescription = null)
        }
    } else {
        Icon(painter = painterResource(tab.iconRes), contentDescription = null)
    }
}
