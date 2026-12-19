/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.store.R

/**
 * Play can list an app twice across pages, so the package name alone isn't unique;
 * a random key would rebuild every visible row on each recomposition.
 */
fun LazyPagingItems<App>.appKey(index: Int): Any = "$index:${peek(index)?.packageName}"

internal enum class PagingFooterState { LOADING, ERROR }

internal fun pagingFooterState(append: LoadState): PagingFooterState? = when (append) {
    is LoadState.Loading -> PagingFooterState.LOADING
    is LoadState.Error -> PagingFooterState.ERROR
    is LoadState.NotLoading -> null
}

fun LazyListScope.pagingFooter(items: LazyPagingItems<*>) {
    val state = pagingFooterState(items.loadState.append) ?: return
    item(key = "paging_footer", contentType = "paging_footer") {
        when (state) {
            PagingFooterState.LOADING -> ContainedLoadingIndicator(
                modifier = Modifier.height(dimensionResource(R.dimen.icon_size_small) * 2)
            )

            PagingFooterState.ERROR -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(dimensionResource(R.dimen.spacing_medium)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.paging_load_more_failed),
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = { items.retry() }) {
                    Text(text = stringResource(R.string.action_retry))
                }
            }
        }
    }
}
