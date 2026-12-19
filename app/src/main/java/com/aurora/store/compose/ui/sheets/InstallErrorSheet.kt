/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.extensions.copyToClipBoard
import com.aurora.gplayapi.model.App
import com.aurora.store.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InstallErrorSheet(
    app: App,
    error: String?,
    extra: String?,
    isAnonymous: Boolean = true,
    onBuy: () -> Unit = {},
    onRetry: (() -> Unit)? = null,
    onChangeInstaller: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    // A paid app that failed to install for a signed-in (non-anonymous) account is almost
    // always one that hasn't been purchased yet; offer a shortcut to buy it on the Play Store.
    val canBuy = !app.isFree && !isAnonymous

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Header(app = app, showBuy = canBuy, onBuy = onBuy)

            HorizontalDivider(
                modifier = Modifier.padding(
                    vertical = dimensionResource(R.dimen.spacing_xsmall)
                )
            )

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.spacing_medium),
                        vertical = dimensionResource(R.dimen.spacing_xsmall)
                    )
                )
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = dimensionResource(R.dimen.spacing_xsmall),
                        vertical = dimensionResource(R.dimen.spacing_xsmall)
                    ),
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_xsmall),
                    Alignment.End
                ),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        // Error text can hold a signed download URL; the copy gives its own feedback
                        context.copyToClipBoard(
                            listOfNotNull(error, extra).joinToString("\n\n"),
                            sensitive = true
                        )
                    }
                ) {
                    Text(text = stringResource(R.string.action_copy_details))
                }
                if (onChangeInstaller != null) {
                    TextButton(onClick = onChangeInstaller) {
                        Text(text = stringResource(R.string.installer_change))
                    }
                }
                if (onRetry != null) {
                    Button(onClick = onRetry) {
                        Text(text = stringResource(R.string.action_try_again))
                    }
                } else {
                    Button(onClick = onDismiss) {
                        Text(text = stringResource(R.string.action_close))
                    }
                }
            }

            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun Header(app: App, showBuy: Boolean = false, onBuy: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(app.iconArtwork.url)
                .crossfade(true)
                .build(),
            contentDescription = null,
            modifier = Modifier
                .requiredSize(dimensionResource(R.dimen.icon_size_medium))
                .clip(RoundedCornerShape(dimensionResource(R.dimen.radius_medium)))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.install_error_title),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showBuy) {
            Button(onClick = onBuy) {
                Text(
                    text = stringResource(R.string.action_buy, app.price),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
