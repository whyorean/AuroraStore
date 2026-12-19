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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.App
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
        compactInstalls(app.installs, configuration)
    }?.let { stringResource(R.string.details_downloads, it) }
    val averageRating = if (app.labeledRating == "0.0" || app.labeledRating.isBlank()) {
        null
    } else {
        app.labeledRating
    }
    val paidLabel = if (app.isFree) {
        stringResource(R.string.details_free)
    } else {
        stringResource(R.string.details_paid)
    }
    val adsLabel = if (app.containsAds) {
        stringResource(R.string.details_contains_ads)
    } else {
        stringResource(R.string.details_no_ads)
    }

    val tags = mapOf(
        averageRating to R.drawable.ic_star,
        installsLabel to R.drawable.ic_download_manager,
        // Play sends 0 for an unknown size and a blank date
        app.size.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) } to
            R.drawable.ic_apk_install,
        app.updatedOn.ifBlank { null } to R.drawable.ic_updates,
        paidLabel to R.drawable.ic_paid,
        adsLabel to R.drawable.ic_campaign
    ).filterKeys { it != null }

    LazyRow(
        contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.spacing_medium)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        items(items = tags.keys.toList()) { label ->
            TagListItem(label = label!!, painter = painterResource(tags.getValue(label)))
        }
    }
}

private fun compactInstalls(installs: Long, configuration: Configuration): String? = when {
    installs < 1 -> null

    Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ->
        CompactDecimalFormat
            .getInstance(configuration.locales[0], CompactDecimalFormat.CompactStyle.SHORT)
            .format(installs)

    else -> CommonUtil.addDiPrefix(installs)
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
