/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.dp
import com.aurora.store.compose.composition.ButtonHost
import com.aurora.store.compose.composition.ButtonStyle

/**
 * Room a text button keeps around its pill. Phone layouts space a text button by the padding
 * inside it, which the pill fills, so without this it runs up to the edge beside it.
 */
internal val LocalTextButtonMargin = staticCompositionLocalOf { 12.dp }

/** Draws Aurora's buttons the way Compose for TV draws its own: a pill that fills when focused. */
object TvButtonHost : ButtonHost {

    @Composable
    override fun Button(
        style: ButtonStyle,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        labelColor: Color,
        contentPadding: PaddingValues?,
        content: @Composable RowScope.() -> Unit
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val colors = tvButtonColors(interactionSource, labelColor)
        WithoutRipple {
            Button(
                onClick = onClick,
                modifier = if (style == ButtonStyle.TEXT) {
                    modifier.padding(horizontal = LocalTextButtonMargin.current)
                } else {
                    modifier
                },
                enabled = enabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.container,
                    contentColor = colors.content,
                    disabledContainerColor = colors.disabledContainer,
                    disabledContentColor = colors.disabledContent
                ),
                elevation = null,
                contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
                interactionSource = interactionSource,
                content = content
            )
        }
    }

    @Composable
    override fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        content: @Composable () -> Unit
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val colors = tvButtonColors(interactionSource, Color.Unspecified)
        WithoutRipple {
            IconButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = colors.container,
                    contentColor = colors.content,
                    disabledContainerColor = colors.disabledContainer,
                    disabledContentColor = colors.disabledContent
                ),
                interactionSource = interactionSource,
                content = content
            )
        }
    }
}

private class TvButtonColors(
    val container: Color,
    val content: Color,
    val disabledContainer: Color,
    val disabledContent: Color
)

@Composable
private fun tvButtonColors(
    interactionSource: MutableInteractionSource,
    labelColor: Color
): TvButtonColors {
    val focused by interactionSource.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    return TvButtonColors(
        container = if (focused) scheme.onSurface else scheme.surfaceVariant.copy(alpha = 0.8f),
        content = if (focused) {
            scheme.inverseOnSurface
        } else {
            labelColor.takeOrElse { scheme.onSurface.copy(alpha = 0.8f) }
        },
        disabledContainer = scheme.surfaceVariant.copy(alpha = 0.4f),
        disabledContent = scheme.onSurface.copy(alpha = 0.4f)
    )
}

// The filled container is the focus mark; Material3's focus layer would tint it off-colour
@Composable
private fun WithoutRipple(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
}
