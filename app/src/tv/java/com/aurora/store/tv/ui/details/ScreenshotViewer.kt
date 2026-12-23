/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.aurora.gplayapi.model.Artwork
import com.aurora.store.R
import kotlinx.coroutines.android.awaitFrame

/** Full-screen screenshots, stepped through with left and right. */
@Composable
fun ScreenshotViewer(screenshots: List<Artwork>, initialIndex: Int) {
    val shots = remember(screenshots) { screenshots.distinctBy { it.url } }
    if (shots.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(initialIndex.coerceIn(0, shots.lastIndex)) }
    val width = LocalWindowInfo.current.containerSize.width
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        index = (index - 1).coerceAtLeast(0)
                        true
                    }
                    Key.DirectionRight -> {
                        index = (index + 1).coerceAtMost(shots.lastIndex)
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = "${shots[index].url}=rw-w$width-v1-e15",
            contentDescription = stringResource(
                R.string.details_screenshot_of,
                index + 1,
                shots.size
            ),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = stringResource(R.string.details_screenshot_position, index + 1, shots.size),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(dimensionResource(R.dimen.spacing_large))
                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                .padding(
                    horizontal = dimensionResource(R.dimen.spacing_medium),
                    vertical = dimensionResource(R.dimen.spacing_xsmall)
                )
        )
    }
}
