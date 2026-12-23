/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.R
import com.aurora.store.tv.ui.browse.gridApps
import com.aurora.store.tv.ui.commons.AppCard
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.remembersFocus
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LOAD_MORE_THRESHOLD = 2

@Composable
fun StreamRows(
    streamBundle: StreamBundle?,
    onAppClick: (App) -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: ((StreamCluster) -> Unit)? = null,
    focusFirstCard: Boolean = false,
    onScrolledToEnd: () -> Unit = {}
) {
    val clusters = tvClusters(streamBundle)
    val focus = rememberFocusMemory()
    val listState = rememberLazyListState()
    val askForMore by rememberUpdatedState(onScrolledToEnd)
    val hasMore = streamBundle?.hasNext() == true
    // Keyed on the cursor too: a page that adds no rows here leaves "near the end" unchanged
    LaunchedEffect(listState, streamBundle?.next) {
        if (!hasMore) return@LaunchedEffect
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            last != null && last >= listState.layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }.distinctUntilChanged().collect { nearEnd -> if (nearEnd) askForMore() }
    }
    // Use contentPadding (not Modifier.padding) so a focused card's scaled-up edges grow into the
    // padding — which is inside the list's clip bounds — instead of being clipped at the edge or
    // drawn under the navigation drawer.
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = dimensionResource(R.dimen.spacing_xlarge)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.tv_row_spacing))
    ) {
        itemsIndexed(items = clusters, key = { _, cluster -> cluster.id }) { row, cluster ->
            Text(
                text = cluster.title,
                modifier = Modifier.padding(
                    start = dimensionResource(R.dimen.spacing_xlarge),
                    bottom = dimensionResource(R.dimen.spacing_small)
                )
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                ),
                contentPadding = PaddingValues(
                    horizontal = dimensionResource(R.dimen.spacing_xlarge)
                )
            ) {
                itemsIndexed(items = cluster.apps, key = { _, app ->
                    app.packageName
                }) { column, app ->
                    AppCard(
                        app = app,
                        onClick = { onAppClick(app) },
                        modifier = Modifier.remembersFocus(
                            memory = focus,
                            key = "${cluster.id}/${app.packageName}",
                            first = focusFirstCard && row == 0 && column == 0
                        )
                    )
                }
                if (onSeeAll != null && cluster.browseUrl.isNotBlank()) {
                    item(key = "see_all") {
                        SeeAllCard(
                            onClick = { onSeeAll(cluster) },
                            modifier = Modifier.remembersFocus(focus, "${cluster.id}/see_all")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeeAllCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.width(dimensionResource(R.dimen.tv_app_card_width))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.action_see_all),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

/** The rows to show for [bundle]: titled ones once each, with each app once, as on the phone. */
internal fun tvClusters(bundle: StreamBundle?): List<StreamCluster> = bundle?.clusters
    ?.filter { it.title.isNotBlank() }
    ?.distinctBy { it.id }
    ?.map { it.copy(apps = gridApps(it.apps)) }
    .orEmpty()
