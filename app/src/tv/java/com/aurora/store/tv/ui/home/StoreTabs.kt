/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.CategoryStash
import com.aurora.store.HomeStash
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.ui.browse.AppGrid
import com.aurora.store.tv.ui.browse.CardGrid
import com.aurora.store.tv.ui.browse.CenteredProgress
import com.aurora.store.tv.ui.browse.CenteredText
import com.aurora.store.tv.ui.commons.SectionTabs
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.remembersFocus
import com.aurora.store.viewmodel.category.CategoryViewModel
import com.aurora.store.viewmodel.topchart.ChartKey
import com.aurora.store.viewmodel.topchart.TopChartViewModel

private val CHARTS = listOf(
    TopChartType.TOP_SELLING_FREE to R.string.tab_top_free,
    TopChartType.TOP_GROSSING to R.string.tab_top_grossing,
    TopChartType.MOVERS_SHAKERS to R.string.tab_trending,
    TopChartType.TOP_SELLING_PAID to R.string.tab_top_paid
)

/** Apps or Games: Play's rows for this TV, its top charts and its categories. */
@Composable
fun StoreTabs(
    type: ContentType,
    forYou: ViewState?,
    onRetryForYou: () -> Unit,
    onLoadMoreForYou: () -> Unit,
    onNavigateTo: (Destination) -> Unit
) {
    var tab by rememberSaveable(type) { mutableIntStateOf(0) }
    val onAppClick: (String) -> Unit = { onNavigateTo(Destination.AppDetails(it)) }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTabs(
            labels = listOf(
                stringResource(R.string.tab_for_you),
                stringResource(R.string.tab_top_charts),
                stringResource(R.string.tab_categories)
            ),
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.spacing_xlarge),
                vertical = dimensionResource(R.dimen.spacing_medium)
            )
        )
        when (tab) {
            0 -> ForYou(
                type = type,
                state = forYou,
                onRetry = onRetryForYou,
                onLoadMore = onLoadMoreForYou,
                onAppClick = onAppClick,
                onSeeAll = { onNavigateTo(Destination.StreamBrowse(it)) }
            )
            1 -> TopCharts(type = type, onAppClick = onAppClick)
            else -> Categories(
                type = type,
                onCategoryClick = { onNavigateTo(Destination.CategoryBrowse(it)) }
            )
        }
    }
}

@Composable
internal fun ForYou(
    type: ContentType,
    state: ViewState?,
    onRetry: () -> Unit,
    onAppClick: (String) -> Unit,
    onSeeAll: (StreamCluster) -> Unit,
    onLoadMore: () -> Unit = {}
) {
    @Suppress("UNCHECKED_CAST")
    val bundle = ((state as? ViewState.Success<*>)?.data as? HomeStash)?.get(type)
    when {
        bundle?.hasClusters() == true -> StreamRows(
            streamBundle = bundle,
            onAppClick = { onAppClick(it.packageName) },
            onSeeAll = onSeeAll,
            onScrolledToEnd = onLoadMore
        )
        state is ViewState.Error -> ErrorPlaceholder(onRetry = onRetry)
        state is ViewState.Success<*> -> CenteredText(stringResource(R.string.no_apps_available))
        else -> CenteredProgress()
    }
}

@Composable
private fun TopCharts(
    type: ContentType,
    onAppClick: (String) -> Unit,
    viewModel: TopChartViewModel = hiltViewModel(key = "tv_charts_$type")
) {
    var chart by rememberSaveable(type) { mutableIntStateOf(0) }
    val chartType = CHARTS[chart].first
    LaunchedEffect(type, chartType) { viewModel.getStreamCluster(type, chartType) }
    val states by viewModel.states.collectAsStateWithLifecycle()
    val state = states[ChartKey(type, chartType)]

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTabs(
            labels = CHARTS.map { stringResource(it.second) },
            selected = chart,
            onSelect = { chart = it },
            modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.spacing_xlarge))
        )
        val apps = ((state as? ViewState.Success<*>)?.data as? StreamCluster)?.apps
        when {
            state is ViewState.Error -> ErrorPlaceholder(
                onRetry = { viewModel.getStreamCluster(type, chartType) }
            )
            apps == null -> CenteredProgress()
            apps.isEmpty() -> CenteredText(stringResource(R.string.no_apps_available))
            else -> AppGrid(apps = apps, onAppClick = onAppClick)
        }
    }
}

@Composable
private fun Categories(
    type: ContentType,
    onCategoryClick: (Category) -> Unit,
    viewModel: CategoryViewModel = hiltViewModel(key = "tv_categories_$type")
) {
    LaunchedEffect(type) { viewModel.getCategoryList(type) }
    val state by viewModel.liveData.observeAsState()
    if (state is ViewState.Error) {
        ErrorPlaceholder(onRetry = { viewModel.getCategoryList(type) })
        return
    }
    CategoryGrid(
        categories = tvCategories(
            ((state as? ViewState.Success<*>)?.data as? CategoryStash)?.get(type)
        ),
        onCategoryClick = onCategoryClick
    )
}

private val OTHER_DEVICE_CATEGORIES = setOf("ANDROID_AUTO_PROJECTED", "AI_GLASSES")

/** The categories a TV can open, or null while they load. */
internal fun tvCategories(categories: List<Category>?): List<Category>? = categories?.filter {
    it.browseUrl.isNotBlank() && playCategory(it.browseUrl) !in OTHER_DEVICE_CATEGORIES
}

private fun playCategory(browseUrl: String): String? {
    val query = browseUrl.substringAfter('?', "").split('&')
        .associate { it.substringBefore('=') to it.substringAfter('=', "") }
    return query["scat"] ?: query["cat"]
}

@Composable
internal fun CategoryGrid(categories: List<Category>?, onCategoryClick: (Category) -> Unit) {
    if (categories == null) {
        CenteredProgress()
        return
    }
    if (categories.isEmpty()) {
        CenteredText(stringResource(R.string.no_categories_available))
        return
    }
    val focus = rememberFocusMemory()
    CardGrid(minWidth = 280.dp) {
        items(items = categories, key = { it.title }) { category ->
            CategoryTile(
                category = category,
                onClick = { onCategoryClick(category) },
                modifier = Modifier.remembersFocus(focus, category.title)
            )
        }
    }
}

@Composable
private fun CategoryTile(category: Category, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = dimensionResource(R.dimen.spacing_medium)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            AsyncImage(
                model = category.imageUrl,
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2
            )
        }
    }
}
