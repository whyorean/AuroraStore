/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.R
import com.aurora.store.compose.composable.app.AppListItem
import com.aurora.store.compose.composable.app.LargeAppListItem
import com.aurora.store.compose.preview.ThemePreviewProvider
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val LOAD_MORE_THRESHOLD = 2
private const val ROW_PAGE_FRACTION = 0.8f

@Composable
fun StreamCarousel(
    modifier: Modifier = Modifier,
    streamBundle: StreamBundle?,
    filterSingleAppClusters: Boolean = true,
    showDeveloper: Boolean = true,
    lazyListState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(),
    onHeaderClick: (StreamCluster) -> Unit = {},
    onAppClick: (App) -> Unit = {},
    onClusterScrolled: (StreamCluster) -> Unit = {},
    onScrolledToEnd: () -> Unit = {}
) {
    val bundleLoaded = streamBundle != null
    // Restarted by each page's cursor too: a page that leaves the list at its end (few
    // clusters, or all filtered out) never changes "reached the end", so without it the
    // next page would never be asked for
    LaunchedEffect(lazyListState, bundleLoaded, streamBundle?.next) {
        snapshotFlow {
            val last = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = lazyListState.layoutInfo.totalItemsCount
            last >= total - LOAD_MORE_THRESHOLD
        }.distinctUntilChanged().collect { reachedEnd ->
            if (reachedEnd && bundleLoaded) onScrolledToEnd()
        }
    }

    ScrollToTopEffect(lazyListState)

    if (streamBundle == null) {
        ShimmerGroup(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = lazyListState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                items(5) { ShimmerCarouselSection() }
            }
        }
        return
    }

    val clusters = streamBundle.clusters
        .distinctBy { it.id }
        .map { cluster -> cluster.copy(apps = cluster.apps.distinctBy { it.packageName }) }
        .filter { cluster ->
            cluster.apps.isNotEmpty() &&
                cluster.title.isNotBlank() &&
                (!filterSingleAppClusters || cluster.apps.size > 1)
        }

    if (clusters.isEmpty()) {
        Placeholder(
            modifier = modifier.padding(contentPadding),
            painter = painterResource(R.drawable.ic_apps),
            message = stringResource(R.string.no_apps_available)
        )
        return
    }

    // Play titles some clusters alike ("Top charts" three times on Games) and puts what tells
    // them apart ("Top free") in the subtitle: then the subtitle is the heading
    val repeatedTitles = clusters.groupingBy { it.title }.eachCount().filterValues { it > 1 }.keys

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = lazyListState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(
            if (clusters.size == 1) 0.dp else dimensionResource(R.dimen.spacing_xsmall)
        )
    ) {
        if (clusters.size == 1) {
            val apps = clusters.first().apps
            items(count = apps.size, key = { apps[it].id }) { index ->
                LargeAppListItem(
                    app = apps[index],
                    showDeveloper = showDeveloper,
                    onClick = { onAppClick(apps[index]) }
                )
            }
        } else {
            clusters.forEach { cluster ->
                item(key = "header_${cluster.id}") {
                    val subtitleNamesIt =
                        cluster.title in repeatedTitles && cluster.subtitle.isNotBlank()
                    SectionHeader(
                        title = if (subtitleNamesIt) cluster.subtitle else cluster.title,
                        subtitle = if (subtitleNamesIt) null else cluster.subtitle,
                        onClick = if (cluster.browseUrl.isNotBlank()) {
                            { onHeaderClick(cluster) }
                        } else {
                            null
                        }
                    )
                }
                item(key = "row_${cluster.id}") {
                    ClusterRow(
                        cluster = cluster,
                        onAppClick = onAppClick,
                        onClusterScrolled = onClusterScrolled
                    )
                }
            }
        }

        if (streamBundle.hasNext()) {
            item(key = "shimmer_footer") { ShimmerCarouselSection() }
        }
    }
}

@Composable
internal fun ClusterRow(
    cluster: StreamCluster,
    onAppClick: (App) -> Unit = {},
    onClusterScrolled: (StreamCluster) -> Unit = {}
) {
    val rowState = rememberLazyListState()
    val reachedEnd by remember {
        derivedStateOf {
            val last = rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = rowState.layoutInfo.totalItemsCount
            last >= total - LOAD_MORE_THRESHOLD
        }
    }

    // Keyed on the cursor too, for the same reason as the list's own paging
    LaunchedEffect(reachedEnd, cluster.next) {
        if (reachedEnd && cluster.hasNext()) onClusterScrolled(cluster)
    }

    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()

    Box(modifier = Modifier.hoverable(hoverSource)) {
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.spacing_medium)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            itemsIndexed(
                items = cluster.apps.distinctBy { it.packageName },
                key = { _, app -> app.packageName }
            ) { _, app ->
                AppListItem(
                    app = app,
                    onClick = { onAppClick(app) }
                )
            }
            if (cluster.hasNext()) {
                item(key = "shimmer_${cluster.id}") { ShimmerAppListItem() }
            }
        }

        if (hovered) {
            RowPageButton(
                modifier = Modifier.align(Alignment.CenterStart),
                state = rowState,
                forward = false
            )
            RowPageButton(
                modifier = Modifier.align(Alignment.CenterEnd),
                state = rowState,
                forward = true
            )
        }
    }
}

@Composable
private fun RowPageButton(state: LazyListState, forward: Boolean, modifier: Modifier = Modifier) {
    val canScroll = if (forward) state.canScrollForward else state.canScrollBackward
    if (!canScroll) return

    val coroutineScope = rememberCoroutineScope()
    val label = stringResource(
        if (forward) R.string.carousel_scroll_forward else R.string.carousel_scroll_back
    )
    Box(modifier = modifier.padding(horizontal = dimensionResource(R.dimen.spacing_xsmall))) {
        WithTooltip(label = label) {
            FilledTonalIconButton(
                onClick = {
                    val step = state.layoutInfo.viewportSize.width * ROW_PAGE_FRACTION
                    coroutineScope.launch { state.animateScrollBy(if (forward) step else -step) }
                }
            ) {
                Icon(
                    painter = painterResource(
                        if (forward) R.drawable.ic_arrow_right else R.drawable.ic_arrow_left
                    ),
                    contentDescription = label
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun StreamCarouselLoadingPreview() {
    StreamCarousel(streamBundle = null)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun StreamCarouselEmptyPreview() {
    StreamCarousel(streamBundle = StreamBundle.EMPTY)
}
