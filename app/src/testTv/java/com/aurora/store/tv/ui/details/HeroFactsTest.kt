/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Rating
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HeroFactsTest {

    @Test
    fun allFactsInOrder() {
        val app = App(
            packageName = "com.disney.disneyplus",
            rating = Rating(average = 3.8f),
            installs = 500_000_000,
            size = 54_000_000,
            isFree = true,
            containsAds = true,
            inAppPurchases = "In-app purchases"
        )

        assertThat(heroFacts(app)).containsExactly(
            HeroFact.Rating(3.8f),
            HeroFact.Downloads(500_000_000),
            HeroFact.Size(54_000_000),
            HeroFact.Free,
            HeroFact.Ads,
            HeroFact.InAppPurchases
        ).inOrder()
    }

    @Test
    fun paidAppShowsPrice() {
        val app = App(packageName = "com.paid", isFree = false, price = "$4.99")

        assertThat(heroFacts(app)).containsExactly(HeroFact.Price("$4.99"))
    }

    @Test
    fun notFreeWithoutPriceShowsNeither() {
        val app = App(packageName = "com.anon", isFree = false, price = "")

        assertThat(heroFacts(app)).isEmpty()
    }

    @Test
    fun missingFactsAreSkipped() {
        assertThat(heroFacts(App(packageName = "x"))).isEmpty()
    }
}
