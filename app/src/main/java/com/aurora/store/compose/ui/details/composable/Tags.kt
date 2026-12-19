/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import android.content.res.Configuration
import android.icu.text.CompactDecimalFormat
import android.os.Build
import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.extensions.averageRating
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Rating
import com.aurora.store.R
import com.aurora.store.compose.composable.app.TagListItem
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.CommonUtil

/**
 * Composable to display tags related to the app, supposed to be used as a part
 * of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param app App to show tags
 */
@Composable
fun Tags(app: App) {
    val context = LocalContext.current

    val configuration = LocalConfiguration.current
    val installsLabel = remember(app.installs, configuration) {
        compactCount(app.installs, configuration)
    }?.let { stringResource(R.string.details_downloads, it) }
    val locale = LocalLocale.current.platformLocale
    val averageRating = remember(app, locale) { app.averageRating(locale) }
    val reviews = reviewsLabel(app.rating)
    val ratingLabel = averageRating?.let { average ->
        reviews?.let { stringResource(R.string.details_rating_chip, average, it) } ?: average
    }
    val ratingDescription = averageRating?.let { average ->
        listOfNotNull(stringResource(R.string.details_rating_description, average), reviews)
            .joinToString(", ")
    }
    // "Paid" needs a price to back it: a listing fetched anonymously can say "not free" with
    // none, and then the tag would be a guess
    val paidLabel = when {
        app.isFree -> stringResource(R.string.details_free)
        app.price.isNotBlank() -> stringResource(R.string.details_paid)
        else -> null
    }
    val adsLabel = if (app.containsAds) {
        stringResource(R.string.details_contains_ads)
    } else {
        stringResource(R.string.details_no_ads)
    }

    // Play sends 0 for an unknown size and a blank date
    val sizeLabel = app.size.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
    val updatedLabel = app.updatedOn.ifBlank { null }
        ?.let { stringResource(R.string.details_updated_on, it) }

    val tags = listOfNotNull(
        ratingLabel?.let { Tag(it, R.drawable.ic_star, ratingDescription) },
        installsLabel?.let { Tag(it, R.drawable.ic_download_manager) },
        sizeLabel?.let {
            Tag(
                label = it,
                icon = R.drawable.ic_apk_install,
                description = stringResource(R.string.details_size_description, it)
            )
        },
        updatedLabel?.let { Tag(it, R.drawable.ic_updates) },
        paidLabel?.let { Tag(it, R.drawable.ic_paid) },
        Tag(adsLabel, R.drawable.ic_campaign)
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.spacing_medium)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        items(items = tags, key = { it.icon }) { tag ->
            TagListItem(
                modifier = tag.description?.let { description ->
                    Modifier.clearAndSetSemantics { contentDescription = description }
                } ?: Modifier,
                label = tag.label,
                painter = painterResource(tag.icon)
            )
        }
    }
}

private data class Tag(
    val label: String,
    @DrawableRes val icon: Int,
    val description: String? = null
)

/** Play's own abbreviated count lacks the word "reviews", so it is formatted here. */
@Composable
internal fun reviewsLabel(rating: Rating): String? {
    val configuration = LocalConfiguration.current
    val total = rating.count.takeIf { it > 0 }
        ?: (rating.oneStar + rating.twoStar + rating.threeStar + rating.fourStar + rating.fiveStar)
    val compact = remember(total, configuration) { compactCount(total, configuration) }
        ?: return null
    return pluralStringResource(
        R.plurals.details_reviews_count,
        total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        compact
    )
}

internal fun compactCount(count: Long, configuration: Configuration): String? = when {
    count < 1 -> null

    Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ->
        CompactDecimalFormat
            .getInstance(configuration.locales[0], CompactDecimalFormat.CompactStyle.SHORT)
            .format(count)

    else -> CommonUtil.addDiPrefix(count)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun TagsPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Tags(app = app)
    }
}
