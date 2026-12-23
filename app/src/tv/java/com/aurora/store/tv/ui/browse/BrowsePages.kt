/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.gplayapi.model.DeveloperStream
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.firstFocusOnTv
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.ui.home.StreamRows
import com.aurora.store.viewmodel.browse.ExpandedStreamBrowseViewModel
import com.aurora.store.viewmodel.browse.StreamBrowseViewModel
import com.aurora.store.viewmodel.details.DevProfileViewModel
import com.aurora.store.viewmodel.search.SearchViewModel
import com.aurora.store.viewmodel.subcategory.CategoryStreamViewModel

@Composable
fun StreamBrowsePage(
    streamCluster: StreamCluster,
    onNavigateTo: (Destination) -> Unit,
    viewModel: StreamBrowseViewModel = hiltViewModel(
        creationCallback = { factory: StreamBrowseViewModel.Factory ->
            factory.create(streamCluster)
        }
    )
) {
    BrowseGrid(
        title = streamCluster.title,
        apps = viewModel.apps.collectAsLazyPagingItems(),
        onAppClick = { onNavigateTo(Destination.AppDetails(it)) }
    )
}

@Composable
fun ExpandedBrowsePage(
    browseUrl: String,
    defaultTitle: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: ExpandedStreamBrowseViewModel = hiltViewModel(
        creationCallback = { factory: ExpandedStreamBrowseViewModel.Factory ->
            factory.create(browseUrl)
        }
    )
) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    BrowseGrid(
        title = title.ifBlank { defaultTitle },
        apps = viewModel.apps.collectAsLazyPagingItems(),
        onAppClick = { onNavigateTo(Destination.AppDetails(it)) }
    )
}

@Composable
fun PublisherPage(
    publisherId: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    LaunchedEffect(publisherId) { viewModel.search("pub:$publisherId", isUserSearch = false) }
    BrowseGrid(
        title = publisherId,
        apps = viewModel.apps.collectAsLazyPagingItems(),
        onAppClick = { onNavigateTo(Destination.AppDetails(it)) }
    )
}

@Composable
fun CategoryBrowsePage(
    title: String,
    browseUrl: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: CategoryStreamViewModel = hiltViewModel(
        creationCallback = { factory: CategoryStreamViewModel.Factory ->
            factory.create(browseUrl)
        }
    )
) {
    val state by viewModel.viewState.collectAsStateWithLifecycle()
    RowsPage(
        title = title,
        state = state,
        bundle = (state as? ViewState.Success<*>)?.data as? StreamBundle,
        onRetry = viewModel::fetch,
        onLoadMore = viewModel::fetch,
        onNavigateTo = onNavigateTo
    )
}

@Composable
fun DevProfilePage(
    developerId: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: DevProfileViewModel = hiltViewModel()
) {
    val state by viewModel.liveData.observeAsState()
    LaunchedEffect(developerId) { viewModel.getStreamBundle(developerId) }
    val devStream = (state as? ViewState.Success<*>)?.data as? DeveloperStream
    // Play's TV store has no developer pages; list the developer's apps by searching instead
    if (devStream != null && devStream.streamBundle.clusters.all { it.apps.isEmpty() }) {
        PublisherPage(publisherId = developerId, onNavigateTo = onNavigateTo)
        return
    }
    RowsPage(
        // Play sends some device profiles the page's apps without its header
        title = devStream?.title?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.details_dev_profile),
        state = state,
        bundle = devStream?.streamBundle,
        onRetry = { viewModel.getStreamBundle(developerId) },
        onLoadMore = viewModel::loadMore,
        onNavigateTo = onNavigateTo
    )
}

@Composable
internal fun RowsPage(
    title: String,
    state: ViewState?,
    bundle: StreamBundle?,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onNavigateTo: (Destination) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(title)
        when {
            state is ViewState.Error -> ErrorPlaceholder(
                modifier = Modifier.firstFocusOnTv(),
                onRetry = onRetry
            )
            bundle == null -> CenteredProgress()
            bundle.clusters.none { it.apps.isNotEmpty() } -> CenteredText(
                stringResource(R.string.no_apps_available)
            )
            else -> StreamRows(
                streamBundle = bundle,
                onAppClick = { onNavigateTo(Destination.AppDetails(it.packageName)) },
                onSeeAll = { onNavigateTo(Destination.StreamBrowse(it)) },
                focusFirstCard = true,
                onScrolledToEnd = onLoadMore
            )
        }
    }
}
