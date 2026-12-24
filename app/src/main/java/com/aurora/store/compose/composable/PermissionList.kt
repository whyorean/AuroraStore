/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.providers.PermissionProvider.Companion.isGranted
import kotlin.random.Random

/**
 * Composable to request known set of permissions
 * @param modifier Modifier to apply to the composable
 * @param permissions Set of known permissions to request from the user
 * @param onPermissionCallback Callback when a permission is granted or denied
 */
@Composable
fun PermissionList(
    modifier: Modifier = Modifier,
    permissions: List<Permission>,
    header: (@Composable (LazyItemScope.(Int) -> Unit))? = null,
    contentPadding: PaddingValues = PaddingValues(),
    onPermissionCallback: (type: PermissionType) -> Unit = {}
) {
    val requestPermission = rememberPermissionRequest(onPermissionCallback)

    val pinned = roomForPinnedHeaders()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        if (header != null) pinnableHeader(pinned, content = header)

        permissions.sortedBy { it.optional }
            .groupBy { permission -> permission.optional }
            .forEach { (key, value) ->
                pinnableHeader(pinned) {
                    TextDividerComposable(
                        title = if (!key) {
                            stringResource(R.string.item_required)
                        } else {
                            stringResource(R.string.item_optional)
                        }
                    )
                }

                items(items = value, key = { p -> p.type.name }) { permission ->
                    PermissionListItem(
                        permission = permission,
                        onAction = { requestPermission(permission.type) }
                    )
                }
            }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun PermissionListPreview() {
    val permissions = PermissionType.entries.map { type ->
        Permission(
            type = type,
            title = LoremIpsum(3).values.first(),
            subtitle = LoremIpsum(7).values.first(),
            optional = Random.nextBoolean(),
            isGranted = Random.nextBoolean()
        )
    }
    PermissionList(permissions = permissions)
}
