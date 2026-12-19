/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.extensions.browse
import com.aurora.store.R
import com.aurora.store.compose.composable.ExternalLinkIcon
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.ExodusTracker

/**
 * Composable to display details about a tracker reported by Exodus Privacy
 * @param modifier The modifier to be applied to the composable
 * @param tracker Tracker to display details about
 * @param showSignature Whether to show the code signatures the tracker is detected by
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExodusListItem(
    modifier: Modifier = Modifier,
    tracker: ExodusTracker,
    showSignature: Boolean = false
) {
    val context = LocalContext.current
    val hasLink = tracker.url.isNotBlank()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hasLink) {
                    Modifier.clickable(
                        onClickLabel = stringResource(R.string.action_open_in_browser),
                        role = Role.Button,
                        onClick = { context.browse(tracker.url) }
                    )
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            )
            .padding(dimensionResource(R.dimen.spacing_small)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackerDetails(
            modifier = Modifier.weight(1F),
            tracker = tracker,
            showSignature = showSignature
        )
        if (hasLink) ExternalLinkIcon()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackerDetails(modifier: Modifier, tracker: ExodusTracker, showSignature: Boolean) {
    Column(modifier = modifier) {
        Text(
            text = tracker.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.W400,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (tracker.categories.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                tracker.categories.forEach { category -> CategoryChip(category) }
            }
        }
        if (showSignature && tracker.signature.isNotBlank()) {
            Text(
                text = tracker.signature,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryChip(category: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.spacing_small),
                vertical = 2.dp
            )
        )
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ExodusListItemPreview() {
    ExodusListItem(
        tracker = ExodusTracker(
            name = "Google Analytics",
            signature = "com.google.android.apps.analytics.|com.google.analytics.",
            url = "http://www.google.com/analytics/",
            categories = listOf("Analytics", "Advertisement")
        )
    )
}
