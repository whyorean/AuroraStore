/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.apps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.store.CategoryStash
import com.aurora.store.R
import com.aurora.store.compose.composable.CategoryItem
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.ScrollToTopEffect
import com.aurora.store.compose.composable.ShimmerCategoryRow
import com.aurora.store.compose.composable.ShimmerGroup
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.ViewState
import com.aurora.store.viewmodel.category.CategoryViewModel

@Composable
internal fun CategoriesContent(
    pageType: Int,
    viewModel: CategoryViewModel,
    onCategoryClick: (Category) -> Unit
) {
    val categoryType = if (pageType == 1) ContentType.GAME else ContentType.APPLICATION
    val state by viewModel.liveData.observeAsState()

    LaunchedEffect(categoryType) {
        viewModel.getCategoryList(categoryType)
    }

    if (state is ViewState.Error) {
        ErrorPlaceholder(
            modifier = Modifier.fillMaxSize(),
            onRetry = { viewModel.getCategoryList(categoryType) }
        )
        return
    }

    @Suppress("UNCHECKED_CAST")
    val categories = (state as? ViewState.Success<*>)?.data as? CategoryStash
    val list = categories?.get(categoryType)

    CategoriesBody(list = list, onCategoryClick = onCategoryClick)
}

@Composable
private fun CategoriesBody(list: List<Category>?, onCategoryClick: (Category) -> Unit = {}) {
    if (list.isNullOrEmpty()) {
        ShimmerGroup(modifier = Modifier.fillMaxSize()) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(10) { ShimmerCategoryRow() }
            }
        }
    } else {
        val listState = rememberLazyListState()
        ScrollToTopEffect(listState)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = dimensionResource(R.dimen.fab_clearance))
        ) {
            items(count = list.size, key = { list[it].title }) { index ->
                CategoryItem(
                    category = list[index],
                    onClick = { onCategoryClick(list[index]) }
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun CategoriesBodyLoadingPreview() {
    CategoriesBody(list = null)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun CategoriesBodyLoadedPreview() {
    val categories = listOf(
        "Art & Design",
        "Auto & Vehicles",
        "Beauty",
        "Books & Reference",
        "Business",
        "Comics",
        "Communication",
        "Dating",
        "Education",
        "Entertainment"
    ).map { Category(title = it, imageUrl = "") }
    CategoriesBody(list = categories)
}
