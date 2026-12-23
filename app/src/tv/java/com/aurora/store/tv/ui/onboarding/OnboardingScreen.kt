/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.compose.composable.rememberPermissionRequest
import com.aurora.store.tv.viewmodel.OnboardingViewModel
import com.aurora.store.viewmodel.commons.PermissionRationaleViewModel

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
    permissionViewModel: PermissionRationaleViewModel = hiltViewModel()
) {
    val permissions by permissionViewModel.permissions.collectAsStateWithLifecycle()
    val requestPermission =
        rememberPermissionRequest { permissionViewModel.refreshPermissionsList() }

    OnboardingContent(
        permissions = permissions,
        onRequestPermission = requestPermission,
        onFinish = {
            viewModel.finishOnboarding()
            onFinished()
        }
    )
}
