/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composition

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Draws Aurora's dialogs, sheets and menus in a form factor's own way; null draws Material3's. */
interface PopupHost {

    @Composable
    fun Dialog(
        onDismissRequest: () -> Unit,
        confirmButton: @Composable () -> Unit,
        dismissButton: (@Composable () -> Unit)?,
        icon: (@Composable () -> Unit)?,
        title: (@Composable () -> Unit)?,
        text: (@Composable () -> Unit)?
    )

    @Composable
    fun Sheet(
        onDismissRequest: () -> Unit,
        title: String?,
        scrollable: Boolean,
        footer: (@Composable ColumnScope.() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit
    )

    @Composable
    fun Menu(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit)
}

val LocalPopupHost = staticCompositionLocalOf<PopupHost?> { null }
