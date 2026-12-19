/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.app

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.StaticChip
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable to show a tag related to an app
 * @param modifier The modifier to be applied to the composable
 * @param label Label of the tag
 * @param painter Painter to draw the icon
 */
@Composable
fun TagListItem(modifier: Modifier = Modifier, label: String, painter: Painter) {
    StaticChip(
        modifier = modifier,
        label = label,
        filled = true,
        leadingIcon = {
            Icon(
                modifier = Modifier.size(FilterChipDefaults.IconSize),
                painter = painter,
                contentDescription = null
            )
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun TagListItemPreview() {
    TagListItem(
        label = stringResource(R.string.details_free),
        painter = painterResource(R.drawable.ic_paid)
    )
}
