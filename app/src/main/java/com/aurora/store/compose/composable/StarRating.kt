/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

private const val MAX_STARS = 5

@Composable
fun StarRating(
    rating: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 16.dp,
    onRatingChange: ((Int) -> Unit)? = null
) {
    if (onRatingChange == null) {
        val description = stringResource(R.string.details_rating_out_of_5, rating.toString())
        Row(
            modifier = modifier.clearAndSetSemantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            repeat(MAX_STARS) { index -> Star(filled = index < rating, size = starSize) }
        }
    } else {
        val haptics = LocalHapticFeedback.current
        Row(modifier = modifier.selectableGroup()) {
            for (stars in 1..MAX_STARS) {
                val label = pluralStringResource(R.plurals.details_stars, stars, stars)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .selectable(
                            selected = rating == stars,
                            role = Role.RadioButton,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onRatingChange(stars)
                            }
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    Star(filled = stars <= rating, size = starSize)
                }
            }
        }
    }
}

@Composable
private fun Star(filled: Boolean, size: Dp) {
    Icon(
        modifier = Modifier.size(size),
        painter = painterResource(if (filled) R.drawable.ic_star_filled else R.drawable.ic_star),
        contentDescription = null,
        tint = if (filled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun StarRatingPreview() {
    Column {
        StarRating(rating = 4)
        StarRating(rating = 3, starSize = 32.dp, onRatingChange = {})
    }
}
