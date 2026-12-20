/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.adaptiveNavigationIcon
import com.aurora.extensions.adaptiveNavigationLabel
import com.aurora.store.R
import com.aurora.store.compose.composable.PermissionList
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType
import com.aurora.store.viewmodel.commons.PermissionRationaleViewModel
import kotlin.random.Random

/**
 * Screen to request specific set of permissions expected to be used during installing an app
 */
@Composable
fun PermissionRationaleScreen(
    requiredPermissions: Set<PermissionType> = emptySet(),
    onPermissionCallback: (type: PermissionType) -> Unit = {},
    resumesWhenGranted: Boolean = false,
    viewModel: PermissionRationaleViewModel = hiltViewModel()
) {
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    // Settings opens this with every type, to review them all: there the optional ones stay
    // optional. Anywhere else it is opened for an action that needs exactly these.
    val isReview = requiredPermissions.containsAll(PermissionType.entries)

    ScreenContent(
        isReview = isReview,
        resumesWhenGranted = resumesWhenGranted,
        permissions = permissions
            .filter { it.type in requiredPermissions }
            .map { permission -> if (isReview) permission else permission.copy(optional = false) },
        onPermissionCallback = { type ->
            viewModel.refreshPermissionsList()
            onPermissionCallback(type)
        }
    )
}

@Composable
private fun ScreenContent(
    isReview: Boolean = false,
    resumesWhenGranted: Boolean = false,
    permissions: List<Permission> = emptyList(),
    onPermissionCallback: (type: PermissionType) -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(
                    when {
                        isReview -> R.string.onboarding_title_permissions
                        permissions.size == 1 -> R.string.permission_required
                        else -> R.string.permissions_required
                    }
                ),
                navigationIcon = windowAdaptiveInfo.adaptiveNavigationIcon,
                navigationLabel = windowAdaptiveInfo.adaptiveNavigationLabel
            )
        }
    ) { paddingValues ->
        PermissionList(
            contentPadding = paddingValues,
            permissions = permissions,
            onPermissionCallback = onPermissionCallback,
            header = if (isReview) {
                null
            } else {
                { GateExplanation(count = permissions.size, resumes = resumesWhenGranted) }
            }
        )
    }
}

@Composable
private fun GateExplanation(count: Int, resumes: Boolean) {
    Column(
        modifier = Modifier.padding(
            horizontal = dimensionResource(R.dimen.margin_page),
            vertical = dimensionResource(R.dimen.spacing_medium)
        ),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        Text(
            text = pluralStringResource(R.plurals.permission_gate_desc, count),
            style = MaterialTheme.typography.bodyLarge
        )
        if (resumes) {
            Text(
                text = stringResource(R.string.permission_gate_resumes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun PermissionsScreenPreview() {
    val permissions = PermissionType.entries.map { type ->
        Permission(
            type = type,
            title = LoremIpsum(3).values.first(),
            subtitle = LoremIpsum(7).values.first(),
            optional = Random.nextBoolean(),
            isGranted = Random.nextBoolean()
        )
    }
    ScreenContent(isReview = true, permissions = permissions)
}
