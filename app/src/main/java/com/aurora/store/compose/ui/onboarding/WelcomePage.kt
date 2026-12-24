/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.extensions.browse
import com.aurora.store.R
import com.aurora.store.compose.composable.LinkListItem
import com.aurora.store.compose.composable.pinnableHeader
import com.aurora.store.compose.composable.roomForPinnedHeaders
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.about.AboutDialog

@Composable
fun WelcomePage() {
    var shouldShowAboutDialog by rememberSaveable { mutableStateOf(false) }

    if (shouldShowAboutDialog) {
        AboutDialog(onDismiss = { shouldShowAboutDialog = false })
    }

    PageContent(onAboutAurora = { shouldShowAboutDialog = true })
}

@Composable
private fun PageContent(onAboutAurora: () -> Unit = {}) {
    val context = LocalContext.current

    val links = welcomeLinks()

    val pinned = roomForPinnedHeaders()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        pinnableHeader(pinned) {
            Column(
                modifier = Modifier.padding(
                    horizontal = dimensionResource(R.dimen.margin_page),
                    vertical = dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = stringResource(R.string.onboarding_title_welcome),
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.onboarding_welcome_select),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(items = links, key = { item -> item.id }) { link ->
            LinkListItem(
                link = link,
                onClick = {
                    when (link.id) {
                        0 -> onAboutAurora()
                        else -> context.browse(link.url)
                    }
                },
                iconTint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun WelcomePagePreview() {
    PageContent()
}
