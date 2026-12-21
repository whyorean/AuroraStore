/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

@Composable
fun NoticeCard(
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    description: String? = null,
    problem: Boolean = true,
    actionBelow: Boolean = false,
    onClick: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            )
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        val action = @Composable {
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
        val hasAction = actionLabel != null && onAction != null
        Column(
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.margin_page),
                end = dimensionResource(
                    if (hasAction || onDismiss != null) {
                        R.dimen.spacing_small
                    } else {
                        R.dimen.margin_page
                    }
                ),
                top = dimensionResource(
                    if (actionBelow || !hasAction) R.dimen.margin_page else R.dimen.spacing_small
                ),
                bottom = dimensionResource(
                    when {
                        !hasAction -> R.dimen.margin_page
                        actionBelow -> R.dimen.spacing_xsmall
                        else -> R.dimen.spacing_small
                    }
                )
            )
        ) {
            Row(
                modifier = if (actionBelow && hasAction) {
                    Modifier.padding(end = dimensionResource(R.dimen.spacing_small))
                } else {
                    Modifier
                },
                verticalAlignment = if (actionBelow) Alignment.Top else Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_default)),
                    tint = if (problem) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall)
                    if (description != null) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!actionBelow) action()
                if (onDismiss != null) {
                    TooltipIconButton(
                        painter = painterResource(R.drawable.ic_close),
                        label = stringResource(R.string.action_dismiss),
                        onClick = onDismiss
                    )
                }
            }
            if (actionBelow && hasAction) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    action()
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun NoticeCardPreview() {
    Column {
        NoticeCard(
            icon = R.drawable.ic_disclaimer,
            title = stringResource(R.string.updates_notice_failed_title),
            description = stringResource(R.string.updates_notice_failed_desc),
            actionLabel = stringResource(R.string.action_retry),
            onAction = {}
        )
        NoticeCard(
            icon = R.drawable.ic_updates,
            title = stringResource(R.string.updates_notice_off_title),
            description = stringResource(R.string.updates_notice_off_desc),
            problem = false,
            onClick = {},
            onDismiss = {}
        )
    }
}
