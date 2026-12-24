/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.Country
import com.aurora.store.R
import com.aurora.store.compose.composable.AppIcon
import com.aurora.store.compose.composable.CountryChips
import com.aurora.store.compose.composable.NoticeCard
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.viewmodel.details.NotOnPlay

@Composable
fun NotOnPlayContent(notOnPlay: NotOnPlay, onRetry: () -> Unit) {
    val availability = notOnPlay.availability
    Scaffold(topBar = { TopAppBar() }) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            NotOnPlayHeader(
                packageName = notOnPlay.packageName,
                availability = availability
            )
            when (availability) {
                is CountryAvailability.Found -> {
                    NoticeCard(
                        icon = R.drawable.ic_public_off,
                        title = stringResource(R.string.details_not_in_country)
                    )
                    if (availability.countries.isNotEmpty()) {
                        CountryChips(countries = availability.countries)
                    }
                }

                CountryAvailability.NotListed -> NoticeCard(
                    icon = R.drawable.ic_disclaimer,
                    title = stringResource(R.string.details_not_on_play),
                    description = stringResource(R.string.details_not_on_play_desc)
                )

                CountryAvailability.Failed -> NoticeCard(
                    icon = R.drawable.ic_disclaimer,
                    title = stringResource(R.string.details_not_on_play),
                    description = stringResource(R.string.details_not_on_play_desc),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                    actionBelow = true
                )
            }
        }
    }
}

internal data class PagelessApp(val name: String?, val icon: Any?)

/** Names an app with no Play page from another region's page, else from its installed copy. */
@Composable
internal fun rememberPagelessApp(
    packageName: String,
    availability: CountryAvailability
): PagelessApp {
    val context = LocalContext.current
    val webApp = (availability as? CountryAvailability.Found)?.app
    val installed = remember(packageName) {
        val packageManager = context.packageManager
        runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            info.loadLabel(packageManager).toString() to packageManager.getApplicationIcon(info)
        }.getOrNull()
    }
    return PagelessApp(
        name = webApp?.displayName?.takeIf { it.isNotBlank() } ?: installed?.first,
        icon = webApp?.iconArtwork?.url?.takeIf { it.isNotBlank() } ?: installed?.second
    )
}

@Composable
private fun NotOnPlayHeader(packageName: String, availability: CountryAvailability) {
    val (name, icon) = rememberPagelessApp(packageName, availability)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            model = icon,
            modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_large)),
            shape = MaterialTheme.shapes.large
        )
        Column(modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.spacing_small))) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = name ?: packageName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (name != null) {
                Text(
                    text = packageName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun NotOnPlayFoundPreview() {
    NotOnPlayContent(
        notOnPlay = NotOnPlay(
            packageName = "com.example.app",
            availability = CountryAvailability.Found(
                countries = listOf(Country("JP", "Japan"), Country("KR", "South Korea")),
                app = null
            )
        ),
        onRetry = {}
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun NotOnPlayFailedPreview() {
    NotOnPlayContent(
        notOnPlay = NotOnPlay("com.example.app", CountryAvailability.Failed),
        onRetry = {}
    )
}
