/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.navigation3.runtime.NavKey
import com.aurora.store.compose.navigation.Screen

/** Login doubles as the splash: it checks the saved session before anything else opens. */
fun resolveStartDestination(introCompleted: Boolean, trusted: Screen?): NavKey = when {
    trusted != null -> trusted.toTvKey()
    introCompleted -> TvScreen.Login()
    else -> TvScreen.Onboarding
}
