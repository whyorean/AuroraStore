/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.LinkListItem
import com.aurora.store.compose.composable.pinnableHeader
import com.aurora.store.compose.composable.roomForPinnedHeaders
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.about.AboutDialog
import com.aurora.store.data.model.Link

@Composable
fun WelcomePage() {
    var shouldShowAboutDialog by rememberSaveable { mutableStateOf(false) }

    if (shouldShowAboutDialog) {
        AboutDialog(onDismiss = { shouldShowAboutDialog = false })
    }

    PageContent(onAboutAurora = { shouldShowAboutDialog = true })
}

private data class Fact(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val text: Int
)

private val facts = listOf(
    Fact(
        R.drawable.ic_download_manager,
        R.string.onboarding_fact_play,
        R.string.onboarding_fact_play_desc
    ),
    Fact(
        R.drawable.ic_anonymous,
        R.string.onboarding_fact_account,
        R.string.onboarding_fact_account_desc
    ),
    Fact(R.drawable.ic_code, R.string.onboarding_fact_open, R.string.onboarding_fact_open_desc)
)

@Composable
private fun PageContent(onAboutAurora: () -> Unit = {}) {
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

        items(items = facts, key = { fact -> fact.title }) { fact -> FactItem(fact) }

        item(key = "learn_more") {
            LinkListItem(
                link = Link(
                    id = 0,
                    title = stringResource(R.string.onboarding_learn_more),
                    subtitle = stringResource(R.string.onboarding_learn_more_desc),
                    url = "",
                    icon = R.drawable.ic_menu_about
                ),
                onClick = onAboutAurora,
                iconTint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun FactItem(fact: Fact) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            )
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        Icon(
            painter = painterResource(fact.icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
        ) {
            Text(text = stringResource(fact.title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(fact.text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
