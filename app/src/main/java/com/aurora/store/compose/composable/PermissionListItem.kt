/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.theme.successColor
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType

@Composable
fun PermissionListItem(
    modifier: Modifier = Modifier,
    permission: Permission,
    onAction: () -> Unit = {}
) {
    AuroraListItem(
        modifier = modifier,
        headline = permission.title,
        supporting = permission.subtitle,
        trailing = {
            if (permission.isGranted) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.spacing_small)
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_xsmall)
                    )
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = successColor
                    )
                    Text(
                        text = stringResource(R.string.action_granted),
                        style = MaterialTheme.typography.labelLarge,
                        color = successColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                val label = stringResource(R.string.action_grant_named, permission.title)
                TextButton(
                    modifier = Modifier.semantics { contentDescription = label },
                    onClick = onAction
                ) {
                    Text(
                        text = stringResource(R.string.action_grant),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun PermissionListItemPreview() {
    PermissionListItem(
        permission = Permission(
            PermissionType.EXTERNAL_STORAGE,
            stringResource(R.string.onboarding_permission_esa),
            stringResource(R.string.onboarding_permission_esa_desc),
            false
        )
    )
}
