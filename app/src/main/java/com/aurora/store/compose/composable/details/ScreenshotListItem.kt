/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.details

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.gplayapi.model.App
import com.aurora.store.compose.composable.rememberShimmerProgress
import com.aurora.store.compose.composable.shimmer
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable to display a screenshot of an app
 * @param modifier The modifier to be applied to the composable
 * @param url URL of the screenshot
 * @param contentDescription what TalkBack reads for it
 */
@Composable
fun ScreenshotListItem(
    modifier: Modifier = Modifier,
    url: String,
    contentDescription: String? = null
) {
    // See https://coil-kt.github.io/coil/compose/#rememberasyncimagepainter
    val sizeResolver = rememberConstraintsSizeResolver()
    val painter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(LocalContext.current)
            .data(url)
            .size(sizeResolver)
            .crossfade(true)
            .build()
    )
    val state by painter.state.collectAsStateWithLifecycle()
    val aspectRatioModifier = state.painter?.intrinsicSize?.let { intrinsicSize ->
        val ratio = intrinsicSize.width / intrinsicSize.height
        if (ratio.isNaN()) null else Modifier.aspectRatio(ratio = ratio)
    }

    val shimmerProgress = if (state is AsyncImagePainter.State.Loading) {
        rememberShimmerProgress()
    } else {
        null
    }
    val shimmerBase = MaterialTheme.colorScheme.onSurface

    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .then(shimmerProgress?.let { Modifier.shimmer(it, shimmerBase) } ?: Modifier)
            .then(sizeResolver)
            .then(aspectRatioModifier ?: Modifier)
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun ScreenshotListItemPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    ScreenshotListItem(url = app.screenshots.firstOrNull()?.url ?: "")
}
