/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.aurora.extensions.browse

/** Replaces the browser for web links, for devices that have none, such as Android TV. */
val LocalLinkOpener: ProvidableCompositionLocal<((url: String, title: String) -> Unit)?> =
    staticCompositionLocalOf { null }

@Composable
fun rememberLinkOpener(): (url: String, title: String) -> Unit {
    val provided = LocalLinkOpener.current
    val context = LocalContext.current
    return remember(provided, context) { provided ?: { url, _ -> context.browse(url) } }
}
