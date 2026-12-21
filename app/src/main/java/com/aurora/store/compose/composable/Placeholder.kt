/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalNetworkStatus
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.NetworkStatus
import java.io.IOException

/**
 * Full-screen empty/error placeholder: centered icon + message and an optional action button.
 * Replaces the previous EmptyState and Error composables.
 * @param description A line under [message]: what goes here, or what to do next
 */
@Composable
fun Placeholder(
    modifier: Modifier = Modifier,
    painter: Painter,
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    // Scrolls when it doesn't fit (landscape, a large font), still centred when it does. Inside
    // a scrolling parent the height is unbounded and the parent scrolls instead.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val scrolling = if (constraints.hasBoundedHeight) {
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
        } else {
            Modifier
        }
        Column(
            modifier = scrolling
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.spacing_medium)),
            verticalArrangement = Arrangement.spacedBy(
                dimensionResource(R.dimen.spacing_small),
                Alignment.CenterVertically
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(dimensionResource(R.dimen.icon_size_medium)),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            description?.let {
                Text(
                    modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorPlaceholder(modifier: Modifier = Modifier, error: Throwable? = null, onRetry: () -> Unit) {
    val offline = LocalNetworkStatus.current == NetworkStatus.UNAVAILABLE
    var sawOffline by remember { mutableStateOf(offline) }
    LaunchedEffect(offline) { if (offline) sawOffline = true }
    RetryWhenBackOnline(failed = true, retry = onRetry)

    val networkError = offline || sawOffline || error.isNetworkError()
    Placeholder(
        modifier = modifier,
        painter = painterResource(
            if (networkError) R.drawable.ic_cloud_off else R.drawable.ic_refresh
        ),
        message = stringResource(
            when {
                offline -> R.string.offline_banner_title
                networkError -> R.string.error_connection
                else -> R.string.error
            }
        ),
        description = if (networkError) stringResource(R.string.error_connection_desc) else null,
        actionLabel = stringResource(R.string.action_retry),
        onAction = onRetry
    )
}

internal fun Throwable?.isNetworkError(): Boolean =
    generateSequence(this) { it.cause }.take(MAX_CAUSES).any { it is IOException }

/** Enough to see through the wrapping of a paging or API error, and stop on a cycle */
private const val MAX_CAUSES = 8

private val MAX_TEXT_WIDTH = 480.dp

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun PlaceholderPreview() {
    Placeholder(
        painter = painterResource(R.drawable.ic_updates),
        message = stringResource(R.string.details_no_updates),
        actionLabel = stringResource(R.string.check_updates),
        onAction = {}
    )
}
