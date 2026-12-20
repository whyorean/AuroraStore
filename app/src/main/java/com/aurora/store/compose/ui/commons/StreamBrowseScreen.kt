/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.extensions.emptyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ShimmerAppList
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.app.LargeAppListItem
import com.aurora.store.compose.composable.appKey
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.viewmodel.browse.ExpandedStreamBrowseViewModel
import com.aurora.store.viewmodel.browse.StreamBrowseViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun StreamBrowseScreen(
    streamCluster: StreamCluster,
    onNavigateTo: (Destination) -> Unit,
    viewModel: StreamBrowseViewModel = hiltViewModel(
        creationCallback = { factory: StreamBrowseViewModel.Factory ->
            factory.create(streamCluster)
        }
    )
) {
    val apps = viewModel.apps.collectAsLazyPagingItems()

    ScreenContent(
        title = streamCluster.title,
        apps = apps,
        onNavigateTo = onNavigateTo
    )
}

@Composable
fun ExpandedStreamBrowseScreen(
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
    val apps = viewModel.apps.collectAsLazyPagingItems()

    ScreenContent(
        title = title.ifBlank { defaultTitle },
        apps = apps,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    title: String = String(),
    apps: LazyPagingItems<App> = emptyPagingItems(),
    onNavigateTo: (Destination) -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(title = title)
        }
    ) { paddingValues ->
        when (apps.loadState.refresh) {
            is LoadState.Loading -> ShimmerAppList(modifier = Modifier.padding(paddingValues))

            is LoadState.Error -> {
                ErrorPlaceholder(
                    modifier = Modifier.padding(paddingValues),
                    error = (apps.loadState.refresh as? LoadState.Error)?.error,
                    onRetry = { apps.retry() }
                )
            }

            else -> {
                if (apps.itemCount == 0) {
                    Placeholder(
                        modifier = Modifier.padding(paddingValues),
                        painter = painterResource(R.drawable.ic_apps),
                        message = stringResource(R.string.no_apps_available)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize(),
                        contentPadding = paddingValues
                    ) {
                        items(
                            count = apps.itemCount,
                            key = { index -> apps.appKey(index) }
                        ) { index ->
                            apps[index]?.let { app ->
                                LargeAppListItem(
                                    app = app,
                                    onClick = {
                                        onNavigateTo(Destination.AppDetails(app.packageName))
                                    }
                                )
                            }
                        }
                        pagingFooter(apps)
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun StreamBrowseScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(10) { app.copy(id = Random.nextInt()) }
    val pagedApps = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(
        apps = pagedApps
    )
}
