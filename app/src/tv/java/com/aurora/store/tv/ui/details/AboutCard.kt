/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.gplayapi.model.App

enum class AboutCard {
    WHATS_NEW,
    DESCRIPTION,
    PERMISSIONS,
    PRIVACY,
    DATA_SAFETY,
    COMPATIBILITY,
    DEVELOPER,
    MORE_INFO
}

internal fun aboutCards(app: App, hasDataSafety: Boolean): List<AboutCard> =
    AboutCard.entries.filter { card ->
        when (card) {
            AboutCard.WHATS_NEW -> app.changes.isNotBlank()
            AboutCard.DATA_SAFETY -> hasDataSafety
            else -> true
        }
    }
