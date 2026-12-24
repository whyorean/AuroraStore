/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.updates

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.BulletList
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.preview.ThemePreviewProvider

@Composable
fun MeteredUpdateDialog(count: Int, bytes: Long, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.updates_metered_title),
        text = pluralStringResource(
            R.plurals.updates_metered_message,
            count,
            count,
            Formatter.formatShortFileSize(LocalContext.current, bytes)
        ),
        confirmLabel = stringResource(R.string.action_update),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun BulkTrackerDialog(
    found: List<Pair<String, Int>>,
    onUpdateAll: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit
) {
    AuroraAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(pluralStringResource(R.plurals.updates_trackers_title, found.size, found.size))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                Text(stringResource(R.string.updates_trackers_desc))
                BulletList(
                    items = found.map { (name, count) ->
                        pluralStringResource(R.plurals.updates_trackers_row, count, name, count)
                    }
                )
            }
        },
        confirmButton = {
            AuroraTextButton(onClick = onUpdateAll) {
                Text(stringResource(R.string.action_update_all))
            }
        },
        dismissButton = {
            Row {
                AuroraTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                AuroraTextButton(onClick = onSkip) {
                    Text(stringResource(R.string.action_skip_these))
                }
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BulkTrackerDialogPreview() {
    BulkTrackerDialog(
        found = listOf("Example" to 2, "Another app" to 1),
        onUpdateAll = {},
        onSkip = {},
        onDismiss = {}
    )
}
