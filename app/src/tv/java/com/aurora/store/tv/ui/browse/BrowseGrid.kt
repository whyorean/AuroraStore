/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.appKey
import com.aurora.store.compose.composable.firstFocusOnTv
import com.aurora.store.tv.ui.commons.AppCard
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.remembersFocus

/** A titled page of app cards, loading more as the remote reaches the end. */
@Composable
fun BrowseGrid(title: String, apps: LazyPagingItems<App>, onAppClick: (String) -> Unit) {
    val focus = rememberFocusMemory()
    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(title)
        when {
            apps.itemCount > 0 -> CardGrid(dimensionResource(R.dimen.tv_app_card_width)) {
                items(count = apps.itemCount, key = { index -> apps.appKey(index) }) { index ->
                    val app = apps[index] ?: return@items
                    AppCard(
                        app = app,
                        onClick = { onAppClick(app.packageName) },
                        modifier = Modifier.remembersFocus(
                            memory = focus,
                            key = apps.appKey(index).toString(),
                            first = index == 0
                        )
                    )
                }
            }

            apps.loadState.refresh is LoadState.NotLoading -> CenteredText(
                stringResource(R.string.no_apps_available)
            )

            apps.loadState.refresh is LoadState.Error -> ErrorPlaceholder(
                modifier = Modifier.firstFocusOnTv(),
                error = (apps.loadState.refresh as LoadState.Error).error,
                onRetry = apps::retry
            )

            else -> CenteredProgress()
        }
    }
}

/** Cards at least [minWidth] wide, with room around them for a focused card to scale up. */
@Composable
fun CardGrid(minWidth: Dp, content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minWidth),
        contentPadding = PaddingValues(dimensionResource(R.dimen.spacing_xlarge)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.tv_row_spacing)),
        content = content
    )
}

@Composable
fun AppGrid(apps: List<App>, onAppClick: (String) -> Unit) {
    val focus = rememberFocusMemory()
    CardGrid(dimensionResource(R.dimen.tv_app_card_width)) {
        items(items = gridApps(apps), key = { it.packageName }) { app ->
            AppCard(
                app = app,
                onClick = { onAppClick(app.packageName) },
                modifier = Modifier.remembersFocus(focus, app.packageName)
            )
        }
    }
}

@Composable
fun PageTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(
            start = dimensionResource(R.dimen.spacing_xlarge),
            top = dimensionResource(R.dimen.spacing_xlarge),
            end = dimensionResource(R.dimen.spacing_xlarge)
        )
    )
}

@Composable
fun CenteredText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text)
    }
}

@Composable
fun CenteredProgress(modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.loading)
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.semantics { stateDescription = loading })
    }
}

/** Play can repeat an app in one list, and a repeated key crashes a lazy list. */
internal fun gridApps(apps: List<App>): List<App> = apps.distinctBy { it.packageName }

/** A page's list, whose rows scroll out of sight short of the title above it. */
@Composable
fun PageList(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    val edge = dimensionResource(R.dimen.spacing_xlarge)
    val gap = dimensionResource(R.dimen.spacing_large)
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(top = gap),
        contentPadding = PaddingValues(start = edge, top = edge - gap, end = edge, bottom = edge),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small)),
        content = content
    )
}
