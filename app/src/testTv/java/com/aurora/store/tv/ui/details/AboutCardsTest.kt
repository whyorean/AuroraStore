/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.gplayapi.model.App
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AboutCardsTest {

    @Test
    fun fullAppShowsAllCardsInOrder() {
        val app = App(packageName = "com.example", changes = "Bug fixes")

        assertThat(aboutCards(app, hasDataSafety = true)).containsExactly(
            AboutCard.WHATS_NEW,
            AboutCard.DESCRIPTION,
            AboutCard.PERMISSIONS,
            AboutCard.PRIVACY,
            AboutCard.DATA_SAFETY,
            AboutCard.COMPATIBILITY,
            AboutCard.DEVELOPER,
            AboutCard.MORE_INFO
        ).inOrder()
    }

    @Test
    fun blankChangelogHidesWhatsNew() {
        val app = App(packageName = "com.example", changes = "  ")

        assertThat(aboutCards(app, hasDataSafety = true)).doesNotContain(AboutCard.WHATS_NEW)
    }

    @Test
    fun noReportHidesDataSafety() {
        val app = App(packageName = "com.example", changes = "Bug fixes")

        assertThat(aboutCards(app, hasDataSafety = false)).doesNotContain(AboutCard.DATA_SAFETY)
    }

    @Test
    fun emptyAppShowsOnlyAlwaysPresentCards() {
        assertThat(aboutCards(App(packageName = "x"), hasDataSafety = false)).containsExactly(
            AboutCard.DESCRIPTION,
            AboutCard.PERMISSIONS,
            AboutCard.PRIVACY,
            AboutCard.COMPATIBILITY,
            AboutCard.DEVELOPER,
            AboutCard.MORE_INFO
        ).inOrder()
    }
}
