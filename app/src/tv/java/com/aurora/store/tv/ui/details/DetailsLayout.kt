/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.dimensionResource
import com.aurora.store.R
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/**
 * The banner over rows of cards. Moving into the rows shrinks [hero] to a slim header; Back from
 * there brings the banner back with focus on [mainActionFocus] before it leaves the page.
 */
@Composable
fun DetailsLayout(
    hero: @Composable (collapsed: Boolean) -> Unit,
    mainActionFocus: FocusRequester,
    modifier: Modifier = Modifier,
    rows: LazyListScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var collapsed by rememberSaveable { mutableStateOf(false) }

    fun expand() {
        collapsed = false
        scope.launch {
            listState.scrollToItem(0)
            // The expanded banner draws its own main action; focus it once that exists
            awaitFrame()
            runCatching { mainActionFocus.requestFocus() }
        }
    }

    BackHandler(enabled = collapsed) { expand() }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .onFocusChanged { if (it.hasFocus && collapsed) expand() }
                .then(
                    if (collapsed) {
                        Modifier.fillMaxWidth()
                    } else {
                        // The top of the first row peeks in below, so it's clear there's more
                        Modifier.fillMaxWidth().weight(0.86f)
                    }
                )
        ) {
            hero(collapsed)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (collapsed) 1f else 0.14f)
                .onFocusChanged { if (it.hasFocus) collapsed = true },
            contentPadding = PaddingValues(
                top = dimensionResource(R.dimen.spacing_small),
                bottom = dimensionResource(R.dimen.tv_content_padding)
            ),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.tv_row_spacing)),
            content = rows
        )
    }
}
