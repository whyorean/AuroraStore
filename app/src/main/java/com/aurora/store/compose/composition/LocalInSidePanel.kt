/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composition

import androidx.compose.runtime.staticCompositionLocalOf

/** True while a page draws inside TV's side panel, where the remote's Back key replaces the back arrow. */
val LocalInSidePanel = staticCompositionLocalOf { false }
