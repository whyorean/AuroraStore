/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlinx.coroutines.launch

/** Marks the focused clickable with a tint and a bright outline, readable from across a room. */
data class FocusIndication(val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusIndicationNode(interactionSource, color)
}

private class FocusIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color
) : Modifier.Node(), DrawModifierNode {

    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            var focusCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount--
                }
                if ((focusCount > 0) != focused) {
                    focused = focusCount > 0
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) return
        val radius = CornerRadius(12.dp.toPx())
        val stroke = 1.5.dp.toPx()
        val (left, right) = outlineSpan()
        drawRoundRect(
            color = color.copy(alpha = 0.12f),
            topLeft = Offset(left, 0f),
            size = Size(right - left, size.height),
            cornerRadius = radius
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(left + stroke / 2, stroke / 2),
            size = Size(right - left - stroke, size.height - stroke),
            cornerRadius = radius,
            style = Stroke(width = stroke)
        )
    }

    /**
     * Sits a gap outside the item so it never touches the content, shrinking for items about as
     * wide as the window, which lists centre, so it stays clear of the window's edge. Taken from
     * sizes, not positions: a panel sliding in moves its items without redrawing them. Horizontal
     * only: lists clip their items top and bottom but let them draw a little past their sides.
     */
    private fun ContentDrawScope.outlineSpan(): Pair<Float, Float> {
        val windowWidth = requireLayoutCoordinates().findRootCoordinates().size.width
        val outset = min(OutlineGap.toPx(), (windowWidth - size.width) / 2 - WindowMargin.toPx())
        val span = -outset to size.width + outset
        return if (span.second - span.first > 4.dp.toPx()) span else 0f to size.width
    }
}

private val OutlineGap = 12.dp
private val WindowMargin = 8.dp
