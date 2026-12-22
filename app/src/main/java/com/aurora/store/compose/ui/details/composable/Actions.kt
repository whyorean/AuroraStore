/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.extensions.isWindowCompact
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.composable.AuroraOutlinedButton
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.AppState

/** The two actions the details page offers: what they say, whether they work, what they do. */
data class ActionsSpec(
    val primary: String,
    val secondary: String,
    val isPrimaryEnabled: Boolean = true,
    val isSecondaryEnabled: Boolean = true,
    val onPrimary: () -> Unit = {},
    val onSecondary: () -> Unit = {}
)

/**
 * Composable to display primary and secondary actions available for the app, supposed to be used
 * as a part of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param spec The actions to show
 * @param windowAdaptiveInfo Adaptive window information
 */
@Composable
fun Actions(
    spec: ActionsSpec,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(PaddingValues(horizontal = dimensionResource(R.dimen.margin_page))),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val buttonWidth = when {
            windowAdaptiveInfo.isWindowCompact -> Modifier.weight(1F)
            else -> Modifier.widthIn(min = dimensionResource(R.dimen.width_button))
        }

        AuroraOutlinedButton(
            modifier = buttonWidth.fillMaxHeight(),
            onClick = spec.onSecondary,
            enabled = spec.isSecondaryEnabled
        ) {
            Text(
                text = spec.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        AuroraButton(
            modifier = buttonWidth.fillMaxHeight(),
            onClick = spec.onPrimary,
            enabled = spec.isPrimaryEnabled
        ) {
            Text(
                text = spec.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CompactPrimaryAction(spec: ActionsSpec) {
    AuroraButton(
        onClick = spec.onPrimary,
        enabled = spec.isPrimaryEnabled,
        contentPadding = ButtonDefaults.SmallContentPadding,
        modifier = Modifier
            .heightIn(min = ButtonDefaults.MinHeight)
            .widthIn(max = 160.dp)
    ) {
        Text(text = spec.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@StringRes
internal fun progressActionLabel(state: AppState): Int? = when (state) {
    AppState.Queued -> R.string.status_queued
    AppState.Purchasing -> R.string.status_downloading
    is AppState.Downloading -> R.string.status_downloading
    AppState.Verifying -> R.string.status_verifying
    is AppState.Installing -> R.string.status_installing
    else -> null
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ActionsPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Actions(
            ActionsSpec(
                primary = stringResource(R.string.action_install),
                secondary = stringResource(R.string.title_manual_download)
            )
        )
    }
}
