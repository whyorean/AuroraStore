/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.ui.details.composable.compactCount
import java.text.NumberFormat

sealed interface HeroFact {
    data class Rating(val stars: Float) : HeroFact
    data class Downloads(val count: Long) : HeroFact
    data class Size(val bytes: Long) : HeroFact
    data object Free : HeroFact
    data class Price(val label: String) : HeroFact
    data object Ads : HeroFact
    data object InAppPurchases : HeroFact
}

internal fun heroFacts(app: App): List<HeroFact> = listOfNotNull(
    (app.rating.average.takeIf { it > 0f } ?: app.labeledRating.toFloatOrNull()?.takeIf { it > 0f })
        ?.let(HeroFact::Rating),
    app.installs.takeIf { it > 0 }?.let(HeroFact::Downloads),
    // Play sends 0 for an unknown size
    app.size.takeIf { it > 0 }?.let(HeroFact::Size),
    // A listing fetched anonymously can say "not free" with no price to back it
    when {
        app.isFree -> HeroFact.Free
        app.price.isNotBlank() -> HeroFact.Price(app.price)
        else -> null
    },
    HeroFact.Ads.takeIf { app.containsAds },
    HeroFact.InAppPurchases.takeIf { app.inAppPurchases.isNotBlank() }
)

@Composable
internal fun heroFactLabel(fact: HeroFact): String? = when (fact) {
    is HeroFact.Rating -> NumberFormat.getNumberInstance(LocalLocale.current.platformLocale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(fact.stars).let { "★ $it" }
    is HeroFact.Downloads -> compactCount(fact.count, LocalConfiguration.current)
        ?.let { stringResource(R.string.details_downloads, it) }
    is HeroFact.Size -> Formatter.formatShortFileSize(LocalContext.current, fact.bytes)
    HeroFact.Free -> stringResource(R.string.details_free)
    is HeroFact.Price -> fact.label
    HeroFact.Ads -> stringResource(R.string.details_contains_ads)
    HeroFact.InAppPurchases -> stringResource(R.string.details_more_in_app_purchases)
}
