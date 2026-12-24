/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.preview.ThemePreviewProvider

data class DeepLinkTarget(val title: String, val id: String? = null, val icon: ImageBitmap? = null)

/**
 * Asked before an external link opens a listing or a search, so nothing can launch
 * Aurora Store into one without an explicit tap.
 */
@Composable
fun DeepLinkConfirmDialog(
    target: DeepLinkTarget,
    sourceLabel: String?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    openEnabled: Boolean = true
) {
    AuroraAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            val size = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium))
            if (target.icon != null) {
                Image(
                    modifier = size.clip(MaterialTheme.shapes.medium),
                    bitmap = target.icon,
                    contentDescription = null
                )
            } else {
                Image(
                    modifier = size,
                    painter = painterResource(R.drawable.ic_logo_alt),
                    contentDescription = null
                )
            }
        },
        title = { Text(text = stringResource(R.string.confirm_deeplink_sheet_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                Text(text = stringResource(R.string.confirm_deeplink_sheet_message))
                // In full: an ellipsis could hide the part of a look-alike id that differs
                Column {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (target.id != null) {
                        Text(
                            text = target.id,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (!sourceLabel.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.confirm_deeplink_sheet_source, sourceLabel),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            AuroraButton(onClick = onOpen, enabled = openEnabled) {
                Text(text = stringResource(R.string.action_open))
            }
        },
        dismissButton = {
            AuroraTextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun DeepLinkConfirmDialogPreview() {
    DeepLinkConfirmDialog(
        target = DeepLinkTarget(title = "com.example.app"),
        sourceLabel = "Browser",
        onOpen = {},
        onDismiss = {}
    )
}
