/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Confirmation dialog for bulk-installing all favourite apps.
 * @param count Number of favourites that will be processed
 * @param onConfirm Callback on confirmation
 * @param onDismiss Callback on dismissal
 */
@Composable
fun InstallFavouritesDialog(
    count: Int = 0,
    favourites: Int = count,
    downloadBytes: Long = 0,
    onConfirm: () -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    AuroraAlertDialog(
        title = {
            Text(text = pluralStringResource(R.plurals.install_favourites_title, count, count))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_small)
                )
            ) {
                val needed = pluralStringResource(
                    R.plurals.install_favourites_needed,
                    count,
                    count,
                    favourites
                )
                val size = if (downloadBytes > 0) {
                    stringResource(
                        R.string.install_favourites_size,
                        Formatter.formatShortFileSize(LocalContext.current, downloadBytes)
                    )
                } else {
                    null
                }
                Text(text = listOfNotNull(needed, size).joinToString(" "))
                Text(text = stringResource(R.string.install_favourites_warning))
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            AuroraTextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.action_install))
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
private fun InstallFavouritesDialogPreview() {
    InstallFavouritesDialog(count = 3, favourites = 30, downloadBytes = 120_000_000)
}
