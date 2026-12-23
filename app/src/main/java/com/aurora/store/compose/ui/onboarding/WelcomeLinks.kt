/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.data.model.Link

/** The welcome step's entries, on phone and TV. Id 0 is About, shown in the app. */
@Composable
fun welcomeLinks(): List<Link> = listOf(
    Link(
        id = 0,
        title = stringResource(R.string.title_about),
        subtitle = stringResource(R.string.about_aurora_store_subtitle),
        icon = R.drawable.ic_menu_about,
        url = "https://auroraoss.com/"
    ),
    Link(
        id = 1,
        title = stringResource(R.string.faqs_title),
        subtitle = stringResource(R.string.faqs_subtitle),
        icon = R.drawable.ic_faq,
        url = "https://gitlab.com/AuroraOSS/AuroraStore/-/wikis/Frequently%20Asked%20Questions"
    ),
    Link(
        id = 2,
        title = stringResource(R.string.source_code_title),
        subtitle = stringResource(R.string.source_code_subtitle),
        icon = R.drawable.ic_code,
        url = "https://gitlab.com/AuroraOSS/AuroraStore/"
    ),
    Link(
        id = 3,
        title = stringResource(R.string.menu_license),
        subtitle = stringResource(R.string.license_subtitle),
        icon = R.drawable.ic_license,
        url = Constants.URL_LICENSE
    ),
    Link(
        id = 4,
        title = stringResource(R.string.privacy_policy_title),
        subtitle = stringResource(R.string.privacy_policy_subtitle),
        icon = R.drawable.ic_privacy,
        url = Constants.URL_POLICY
    ),
    Link(
        id = 5,
        title = stringResource(R.string.menu_disclaimer),
        subtitle = stringResource(R.string.disclaimer_subtitle),
        icon = R.drawable.ic_gavel,
        url = Constants.URL_DISCLAIMER
    )
)
