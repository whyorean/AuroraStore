/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.aurora.store.R
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Composable
fun DispenserListItem(
    modifier: Modifier = Modifier,
    url: String,
    isBuiltIn: Boolean = false,
    onCopy: () -> Unit = {},
    onClear: () -> Unit = {}
) {
    AuroraListItem(
        modifier = modifier,
        headline = url,
        supporting = if (isBuiltIn) stringResource(R.string.dispenser_built_in) else null,
        leading = {
            Icon(painter = painterResource(R.drawable.ic_server), contentDescription = null)
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WithTooltip(label = stringResource(R.string.dispenser_copy_address)) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            painter = painterResource(R.drawable.ic_file_copy),
                            contentDescription = stringResource(R.string.dispenser_copy_address)
                        )
                    }
                }
                val host = remember(url) { url.toHttpUrlOrNull()?.host ?: url }
                val label = stringResource(R.string.remove_named, host)
                TextButton(
                    modifier = Modifier.semantics { contentDescription = label },
                    onClick = onClear
                ) {
                    Text(
                        text = stringResource(R.string.remove),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun DispenserListItemPreview() {
    DispenserListItem(url = "https://auroraoss.com/api/auth", isBuiltIn = true)
}
