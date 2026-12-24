/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composition

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** The Material3 button an Aurora button stands for. */
enum class ButtonStyle { FILLED, TONAL, OUTLINED, TEXT }

/** Draws Aurora's buttons in a form factor's own way; null draws Material3's. */
interface ButtonHost {

    /** [labelColor] is unspecified unless the caller chose its own, such as for a destructive action. */
    @Composable
    fun Button(
        style: ButtonStyle,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        labelColor: Color,
        contentPadding: PaddingValues?,
        content: @Composable RowScope.() -> Unit
    )

    @Composable
    fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        content: @Composable () -> Unit
    )
}

val LocalButtonHost = staticCompositionLocalOf<ButtonHost?> { null }
