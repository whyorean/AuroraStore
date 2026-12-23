/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.store.R
import com.aurora.store.compose.composable.LabelBadge
import com.aurora.store.tv.ui.browse.CenteredProgress
import com.aurora.store.tv.ui.browse.PageList
import com.aurora.store.tv.ui.browse.PageTitle
import com.aurora.store.tv.ui.commons.OutlinedRow
import com.aurora.store.viewmodel.details.PermissionViewModel
import kotlinx.coroutines.android.awaitFrame

@Composable
fun PermissionsScreen(
    packageName: String,
    permissions: List<String>,
    viewModel: PermissionViewModel = hiltViewModel(
        key = "$packageName/permission",
        creationCallback = { factory: PermissionViewModel.Factory ->
            factory.create(packageName, permissions)
        }
    )
) {
    val packageManager = LocalContext.current.packageManager
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val infos by viewModel.permissionsInfo.collectAsStateWithLifecycle()
    val newPermissions by viewModel.newPermissions.collectAsStateWithLifecycle()
    val listFocus = remember { FocusRequester() }

    LaunchedEffect(groups.isNotEmpty()) {
        if (groups.isNotEmpty()) {
            awaitFrame()
            runCatching { listFocus.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.details_permission))
        if (groups.isEmpty()) {
            CenteredProgress()
            return@Column
        }
        PageList(modifier = Modifier.focusRequester(listFocus).focusGroup()) {
            groups.forEach { group ->
                item(key = "group/${group.label}") {
                    Text(
                        text = group.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_medium))
                    )
                }
                items(items = group.permissions, key = { "${group.label}/$it" }) { permission ->
                    val info = infos[permission]
                    val label = info?.loadLabel(packageManager)?.toString()
                        ?.replaceFirstChar { it.titlecase() }
                        ?: permission
                    val description = when (info) {
                        null -> stringResource(R.string.permission_unknown_desc)
                        else -> info.loadDescription(packageManager)?.toString()
                            ?: stringResource(R.string.no_description)
                    }
                    PermissionRow(
                        label = label,
                        description = description,
                        isNew = permission in newPermissions
                    )
                }
            }
        }
    }
}

@Composable
internal fun PermissionRow(label: String, description: String, isNew: Boolean) {
    OutlinedRow(onClick = {}, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium))) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_small)
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = label, style = MaterialTheme.typography.titleSmall)
                if (isNew) {
                    LabelBadge(text = stringResource(R.string.permission_new), emphasized = true)
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
