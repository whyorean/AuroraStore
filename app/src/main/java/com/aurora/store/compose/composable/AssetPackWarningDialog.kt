/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.AppAssetPack
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Play lists only the packs it delivers after install (install-time packs arrive as splits),
 * and only the Play Store can fetch those; an installed app already has its packs.
 */
internal fun shouldWarnAboutAssetPacks(packs: List<AppAssetPack>, isInstalled: Boolean): Boolean =
    !isInstalled && packs.isNotEmpty()

@Composable
fun AssetPackWarningDialog(
    displayName: String,
    onConfirm: () -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    AuroraAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.asset_pack_warning_title)) },
        text = {
            Text(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                text = stringResource(R.string.asset_pack_warning_desc, displayName)
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_install_anyway))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AssetPackWarningDialogPreview() {
    AssetPackWarningDialog(displayName = "Game")
}
