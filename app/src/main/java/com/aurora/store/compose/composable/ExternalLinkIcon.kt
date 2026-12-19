/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import com.aurora.store.R

@Composable
fun ExternalLinkIcon(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_open_in_new),
        contentDescription = null,
        modifier = modifier.size(dimensionResource(R.dimen.icon_size_default)),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
