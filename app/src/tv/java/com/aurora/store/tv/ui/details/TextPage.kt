/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.ui.details.AppDependencies
import com.aurora.store.compose.ui.details.AppFiles
import com.aurora.store.compose.ui.details.AppInfoMore
import com.aurora.store.tv.ui.browse.PageTitle
import com.aurora.store.viewmodel.details.MoreViewModel
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/**
 * A full-screen page that the remote's Up and Down scroll, for content made of plain text and
 * the phone's detail sections, which have nothing to focus.
 */
@Composable
fun PageFrame(title: String, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focus.requestFocus() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(title)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRequester(focus)
                .onKeyEvent { event ->
                    val step = scroll.viewportSize * 0.6f
                    val distance = when (event.key) {
                        Key.DirectionDown -> step
                        Key.DirectionUp -> -step
                        else -> return@onKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) {
                        scope.launch { scroll.animateScrollBy(distance) }
                    }
                    true
                }
                .focusable()
                .verticalScroll(scroll)
                .padding(bottom = dimensionResource(R.dimen.tv_content_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
            content = content
        )
    }
}

@Composable
fun TextPage(title: String, heading: String, text: String, html: Boolean = false) {
    PageFrame(title = title) {
        SectionHeader(title = heading)
        Text(
            text = if (html) AnnotatedString.fromHtml(text) else AnnotatedString(text.trim()),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.tv_screen_padding))
        )
    }
}

@Composable
fun MoreInfoPage(
    app: App,
    viewModel: MoreViewModel = hiltViewModel(
        key = "${app.packageName}/more",
        creationCallback = { factory: MoreViewModel.Factory ->
            factory.create(app.packageName, app.dependencies.dependentPackages)
        }
    )
) {
    val dependencies by viewModel.dependentApps.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.fetchDependencies() }

    PageFrame(title = app.displayName) {
        AppInfoMore(app = app)
        if (app.fileList.isNotEmpty()) AppFiles(files = app.fileList)
        dependencies?.let { AppDependencies(dependencies = it, onNavigateTo = {}) }
    }
}
