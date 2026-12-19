/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * A dialog showing a spinner alongside a short status message, for operations the user must wait
 * on (e.g. switching account, adding account).
 * @param message Status message to display next to the spinner
 * @param onCancel Stops the operation; when set, the dialog has a Cancel button and Back cancels
 * too. Leave it null for work that must not be interrupted halfway, such as switching account.
 */
@Composable
fun LoadingDialog(message: String, onCancel: (() -> Unit)? = null) {
    Dialog(
        onDismissRequest = { onCancel?.invoke() },
        properties = DialogProperties(
            dismissOnBackPress = onCancel != null,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(dimensionResource(R.dimen.radius_large)),
            tonalElevation = dimensionResource(R.dimen.spacing_xsmall)
        ) {
            Column(
                modifier = Modifier.padding(dimensionResource(R.dimen.spacing_large)),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    },
                    horizontalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_large)
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                if (onCancel != null) {
                    TextButton(
                        modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_small)),
                        onClick = onCancel
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun LoadingDialogPreview() {
    LoadingDialog(message = stringResource(R.string.account_adding), onCancel = {})
}
