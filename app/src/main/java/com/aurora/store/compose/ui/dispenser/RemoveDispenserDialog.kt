/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.dispenser

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.aurora.store.R
import com.aurora.store.compose.composable.ConfirmDialog

/**
 * Dialog for removing a token dispenser
 * @param isLast Whether it is the only one, after which anonymous sign-in stops working
 * @param onRemove Callback on removing a dispenser
 * @param onDismiss Callback on dismiss
 */
@Composable
fun RemoveDispenserDialog(
    url: String,
    isLast: Boolean = false,
    onRemove: () -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    ConfirmDialog(
        title = stringResource(R.string.remove_dispenser_title),
        text = stringResource(
            if (isLast) R.string.remove_dispenser_last else R.string.remove_dispenser_summary,
            url
        ),
        confirmLabel = stringResource(R.string.remove),
        onConfirm = onRemove,
        onDismiss = onDismiss,
        destructive = true
    )
}

@Preview
@Composable
private fun RemoveDispenserDialogPreview() {
    RemoveDispenserDialog(url = "https://auroraoss.com/api/auth/", isLast = true)
}
