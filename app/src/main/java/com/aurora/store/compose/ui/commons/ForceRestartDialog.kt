/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2026 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Dialog for prompting users to restart Aurora Store
 * @param onConfirm Callback on confirmation
 * @param onDismiss Callback on dismissal
 */
@Composable
fun ForceRestartDialog(onConfirm: () -> Unit = {}, onDismiss: () -> Unit = {}) {
    AuroraAlertDialog(
        title = { Text(text = stringResource(R.string.force_restart_title)) },
        text = { Text(text = stringResource(R.string.force_restart_summary)) },
        onDismissRequest = onDismiss,
        confirmButton = {
            AuroraTextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.action_restart))
            }
        },
        dismissButton = {
            AuroraTextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_later))
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun ForceRestartDialogPreview() {
    ForceRestartDialog()
}
