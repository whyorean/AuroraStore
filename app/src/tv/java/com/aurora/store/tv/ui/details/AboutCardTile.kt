/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.store.R
import com.aurora.store.compose.theme.successColor
import com.aurora.store.compose.theme.warningColor

private val AboutCardWidth = 300.dp
private val AboutCardHeight = 156.dp

@Composable
internal fun AboutCardTile(
    card: AboutCard,
    title: String,
    status: String?,
    style: AboutCardStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = style.tone.color()
    Card(onClick = onClick, modifier = modifier.width(AboutCardWidth).height(AboutCardHeight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.linearGradient(
                            0f to accent.copy(alpha = 0.24f),
                            0.7f to Color.Transparent,
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                }
                .padding(dimensionResource(R.dimen.spacing_medium)),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AboutBadge(card, style.monogram, accent)
                Spacer(modifier = Modifier.weight(1f))
                style.figure?.let {
                    Text(text = it, style = MaterialTheme.typography.displaySmall, color = accent)
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                status?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutBadge(card: AboutCard, monogram: String?, accent: Color) {
    Box(
        modifier = Modifier.size(40.dp).background(accent.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (monogram != null) {
            Text(text = monogram, style = MaterialTheme.typography.titleMedium, color = accent)
        } else {
            Icon(
                painter = painterResource(card.icon()),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@DrawableRes
private fun AboutCard.icon(): Int = when (this) {
    AboutCard.WHATS_NEW -> R.drawable.ic_updates
    AboutCard.DESCRIPTION -> R.drawable.ic_menu_about
    AboutCard.PERMISSIONS -> R.drawable.ic_key
    AboutCard.PRIVACY -> R.drawable.ic_privacy
    AboutCard.DATA_SAFETY -> R.drawable.ic_lock
    AboutCard.COMPATIBILITY -> R.drawable.ic_google
    AboutCard.DEVELOPER -> R.drawable.ic_account
    AboutCard.MORE_INFO -> R.drawable.ic_android
}

@Composable
private fun AboutTone.color(): Color = when (this) {
    AboutTone.NEUTRAL -> MaterialTheme.colorScheme.primary
    AboutTone.GOOD -> successColor
    AboutTone.WARNING -> warningColor
    AboutTone.BAD -> MaterialTheme.colorScheme.error
}
