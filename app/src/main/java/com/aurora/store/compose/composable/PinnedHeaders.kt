/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.window.core.layout.WindowSizeClass
import com.aurora.store.util.PackageUtil

private const val LARGE_FONT_SCALE = 1.3f

@Composable
fun roomForPinnedHeaders(): Boolean {
    // On a TV, Compose scrolls focus to 30% down a list, measured from below the pinned header.
    // The header pins and unpins as that target moves, so some rows never stop scrolling.
    val context = LocalContext.current
    if (remember(context) { PackageUtil.isTv(context) }) return false
    val tallEnough = currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    return tallEnough && LocalDensity.current.fontScale <= LARGE_FONT_SCALE
}

/** Unpinned, [content] always gets index 0: don't rely on the index. */
fun LazyListScope.pinnableHeader(
    pinned: Boolean,
    key: Any? = null,
    content: @Composable LazyItemScope.(Int) -> Unit
) {
    if (pinned) {
        stickyHeader(key = key, content = content)
    } else {
        item(key = key) { content(0) }
    }
}
