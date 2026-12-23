/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aurora.store.compose.composable.InsufficientStorageDialog
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.util.StorageUtil
import kotlinx.coroutines.flow.Flow

/** Shows each download [warnings] says won't fit, until the viewer dismisses it. */
@Composable
fun StorageWarnings(warnings: Flow<StorageRequirement>) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf<StorageRequirement?>(null) }
    LaunchedEffect(warnings) { warnings.collect { shown = it } }
    shown?.let { requirement ->
        InsufficientStorageDialog(
            requirement = requirement,
            onFreeUpSpace = {
                shown = null
                StorageUtil.openFreeUpSpace(context)
            },
            onDismiss = { shown = null }
        )
    }
}
