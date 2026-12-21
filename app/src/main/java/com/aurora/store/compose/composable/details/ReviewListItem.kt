/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.details

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.Review
import com.aurora.store.R
import com.aurora.store.compose.composable.StarRating
import com.aurora.store.compose.composable.UserAvatar
import com.aurora.store.compose.preview.ReviewPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable for viewing a review about an app
 * @param modifier The modifier to be applied to the composable
 * @param review [Review] about an app
 * @param fitToHeight Fill the height the caller fixes, the comment ending in an ellipsis where
 * the space runs out (a card of fixed height); otherwise as tall as the review
 */
@Composable
fun ReviewListItem(
    modifier: Modifier = Modifier,
    review: Review,
    showReply: Boolean = false,
    fitToHeight: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fitToHeight) Modifier.fillMaxHeight() else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_small)
            )
    ) {
        UserAvatar(
            model = review.userPhotoUrl.takeIf { it.isNotBlank() },
            modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_small))
        )
        Column(
            modifier = Modifier
                .padding(start = dimensionResource(R.dimen.spacing_large))
                .then(if (fitToHeight) Modifier.fillMaxHeight() else Modifier)
        ) {
            Text(
                text = review.userName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_small)
                )
            ) {
                StarRating(rating = review.rating)
                Text(
                    text = DateUtils.formatDateTime(
                        LocalContext.current,
                        review.timeStamp,
                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                modifier = if (fitToHeight) Modifier.weight(1F, fill = false) else Modifier,
                text = review.comment,
                style = MaterialTheme.typography.bodySmall,
                overflow = TextOverflow.Ellipsis
            )
            if (showReply && review.replyText.isNotBlank()) {
                DeveloperReply(
                    modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_small)),
                    text = review.replyText,
                    timeStamp = review.replyTimeStamp
                )
            }
        }
    }
}

@Composable
private fun DeveloperReply(modifier: Modifier = Modifier, text: String, timeStamp: Long) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(dimensionResource(R.dimen.spacing_small))
    ) {
        Text(
            text = stringResource(R.string.review_developer_reply),
            style = MaterialTheme.typography.labelMedium
        )
        if (timeStamp > 0) {
            Text(
                text = DateUtils.formatDateTime(
                    LocalContext.current,
                    timeStamp,
                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ReviewListItemPreview(@PreviewParameter(ReviewPreviewProvider::class) review: Review) {
    ReviewListItem(review = review)
}
