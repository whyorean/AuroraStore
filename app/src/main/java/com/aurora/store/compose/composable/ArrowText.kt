/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.aurora.store.R

private const val ARROW = "→"
private const val ARROW_ID = "arrow"

internal fun arrowParts(text: String): List<String> = text.split(ARROW)

fun AnnotatedString.Builder.appendArrow(alternateText: String = ARROW) =
    appendInlineContent(ARROW_ID, alternateText)

/** Draws each [appendArrow] as the arrow icon, as tall as [style]'s text. */
@Composable
fun arrowContent(style: TextStyle): Map<String, InlineTextContent> {
    val size = style.fontSize.takeIf { it.isSpecified } ?: 14.sp
    return mapOf(
        ARROW_ID to InlineTextContent(
            Placeholder(
                width = size,
                height = size,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
            )
        ) {
            Icon(painter = painterResource(R.drawable.ic_arrow_forward), contentDescription = null)
        }
    )
}

/** [text] with each "→" drawn as the arrow icon of the version line. */
@Composable
fun ArrowText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified
) {
    Text(
        text = buildAnnotatedString {
            arrowParts(text).forEachIndexed { index, part ->
                if (index > 0) appendArrow()
                append(part)
            }
        },
        modifier = modifier,
        style = style,
        color = color,
        inlineContent = arrowContent(style)
    )
}
