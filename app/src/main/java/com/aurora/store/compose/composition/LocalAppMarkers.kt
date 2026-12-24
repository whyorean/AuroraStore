/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composition

import androidx.compose.runtime.compositionLocalOf
import com.aurora.store.data.model.AppMarkers

val LocalAppMarkers = compositionLocalOf { AppMarkers() }
