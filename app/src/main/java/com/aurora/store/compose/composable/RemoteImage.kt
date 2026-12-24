/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

@Composable
fun AppIcon(
    model: Any?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    contentDescription: String? = null
) {
    RemoteImage(
        model = model,
        modifier = modifier,
        shape = shape,
        fallbackGlyph = R.drawable.ic_android,
        contentDescription = contentDescription
    )
}

@Composable
fun UserAvatar(model: Any?, modifier: Modifier = Modifier, contentDescription: String? = null) {
    RemoteImage(
        model = model,
        modifier = modifier,
        shape = CircleShape,
        fallbackGlyph = R.drawable.ic_account,
        contentDescription = contentDescription
    )
}

@Composable
private fun RemoteImage(
    model: Any?,
    modifier: Modifier,
    shape: Shape,
    @DrawableRes fallbackGlyph: Int,
    contentDescription: String?
) {
    val tile = MaterialTheme.colorScheme.surfaceContainerHighest
    val glyphTint = MaterialTheme.colorScheme.onSurfaceVariant
    val glyph = painterResource(fallbackGlyph)
    val loading = remember(tile) { TilePainter(tile) }
    val missing = remember(tile, glyph, glyphTint) { TilePainter(tile, glyph, glyphTint) }

    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = loading,
        error = missing,
        fallback = missing,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape)
    )
}

private class TilePainter(
    private val color: Color,
    private val glyph: Painter? = null,
    private val glyphTint: Color = Color.Unspecified
) : Painter() {

    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawRect(color)
        val glyph = glyph ?: return
        val side = size.minDimension / 2
        translate(left = (size.width - side) / 2, top = (size.height - side) / 2) {
            with(glyph) { draw(Size(side, side), colorFilter = ColorFilter.tint(glyphTint)) }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun RemoteImagePreview() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppIcon(model = null, modifier = Modifier.requiredSize(56.dp))
        UserAvatar(model = null, modifier = Modifier.requiredSize(40.dp))
    }
}
