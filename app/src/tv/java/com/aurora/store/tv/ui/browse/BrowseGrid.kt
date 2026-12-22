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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.tv.ui.commons.AppCard

/** A titled page of app cards, loading more as the remote reaches the end. */
@Composable
fun BrowseGrid(title: String, apps: LazyPagingItems<App>, onAppClick: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(title)
        when {
            apps.itemCount > 0 -> LazyVerticalGrid(
                columns = GridCells.Adaptive(dimensionResource(R.dimen.tv_app_card_width)),
                // contentPadding (not Modifier.padding) gives focused cards room to scale up.
                contentPadding = PaddingValues(dimensionResource(R.dimen.spacing_xlarge)),
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                ),
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.tv_row_spacing)
                )
            ) {
                items(count = apps.itemCount, key = apps.itemKey { it.packageName }) { index ->
                    val app = apps[index] ?: return@items
                    AppCard(app = app, onClick = { onAppClick(app.packageName) })
                }
            }

            apps.loadState.refresh is LoadState.NotLoading -> CenteredText(
                stringResource(R.string.no_apps_available)
            )

            apps.loadState.refresh is LoadState.Error -> CenteredText(
                stringResource(R.string.paging_load_more_failed)
            )

            else -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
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
