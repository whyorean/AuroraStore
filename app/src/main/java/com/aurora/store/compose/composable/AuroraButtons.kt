/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingActionButtonElevation
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aurora.store.compose.composition.ButtonStyle
import com.aurora.store.compose.composition.LocalButtonHost

@Composable
fun AuroraButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        host.Button(
            ButtonStyle.FILLED,
            onClick,
            modifier,
            enabled,
            Color.Unspecified,
            contentPadding,
            content
        )
        return
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        content = content
    )
}

@Composable
fun AuroraFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        host.Button(
            ButtonStyle.TONAL,
            onClick,
            modifier,
            enabled,
            Color.Unspecified,
            contentPadding,
            content
        )
        return
    }
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        content = content
    )
}

@Composable
fun AuroraOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        host.Button(
            ButtonStyle.OUTLINED,
            onClick,
            modifier,
            enabled,
            Color.Unspecified,
            contentPadding,
            content
        )
        return
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        content = content
    )
}

@Composable
fun AuroraTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        val labelColor = colors?.contentColor ?: Color.Unspecified
        host.Button(
            ButtonStyle.TEXT,
            onClick,
            modifier,
            enabled,
            labelColor,
            contentPadding,
            content
        )
        return
    }
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors ?: ButtonDefaults.textButtonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.TextButtonContentPadding,
        content = content
    )
}

@Composable
fun AuroraIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        host.IconButton(onClick, modifier, enabled, content)
        return
    }
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
}

@Composable
fun AuroraFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    elevation: FloatingActionButtonElevation? = null,
    content: @Composable () -> Unit
) {
    val host = LocalButtonHost.current
    if (host != null) {
        host.IconButton(onClick, modifier, true, content)
        return
    }
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        elevation = elevation ?: FloatingActionButtonDefaults.elevation(),
        content = content
    )
}
