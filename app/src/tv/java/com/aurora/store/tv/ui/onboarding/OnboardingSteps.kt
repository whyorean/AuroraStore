/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.compose.composable.LabelBadge
import com.aurora.store.compose.composable.RowActionDone
import com.aurora.store.compose.composable.firstFocusOnTv
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.ui.about.AboutDialog
import com.aurora.store.compose.ui.onboarding.welcomeLinks
import com.aurora.store.data.model.Link
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType

enum class OnboardingStep { WELCOME, PERMISSIONS }

/** The permission the remote should start on: the first not yet granted, required ones first. */
internal fun permissionToFocus(permissions: List<Permission>): PermissionType? =
    permissions.sortedBy { it.optional }.firstOrNull { !it.isGranted }?.type

@Composable
internal fun OnboardingContent(
    permissions: List<Permission>,
    onRequestPermission: (PermissionType) -> Unit,
    onFinish: () -> Unit
) {
    var step by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }

    BackHandler(enabled = step == OnboardingStep.PERMISSIONS) { step = OnboardingStep.WELCOME }

    Row(modifier = Modifier.fillMaxSize()) {
        Guidance(step = step, modifier = Modifier.weight(0.4f).fillMaxHeight())

        // Keyed so each step lays out afresh and its first-focus target takes the remote
        key(step) {
            Column(
                modifier = Modifier
                    .weight(0.6f)
                    .fillMaxHeight()
                    .padding(dimensionResource(R.dimen.tv_screen_padding)),
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                when (step) {
                    OnboardingStep.WELCOME -> {
                        WelcomeStep()
                        StepButtons(
                            primary = stringResource(R.string.action_next),
                            onPrimary = { step = OnboardingStep.PERMISSIONS },
                            primaryModifier = Modifier.firstFocusOnTv()
                        )
                    }

                    OnboardingStep.PERMISSIONS -> {
                        val focusTarget = permissionToFocus(permissions)
                        PermissionsStep(
                            permissions = permissions,
                            focusTarget = focusTarget,
                            onRequestPermission = onRequestPermission
                        )
                        StepButtons(
                            primary = stringResource(R.string.action_finish),
                            onPrimary = onFinish,
                            primaryModifier = if (focusTarget == null) {
                                Modifier.firstFocusOnTv()
                            } else {
                                Modifier
                            },
                            onBack = { step = OnboardingStep.WELCOME }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Guidance(step: OnboardingStep, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(dimensionResource(R.dimen.tv_screen_padding))
    ) {
        Column(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo_alt),
                contentDescription = null,
                modifier = Modifier.size(112.dp)
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = BuildConfig.VERSION_NAME,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StepDots(current = step, modifier = Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun StepDots(current: OnboardingStep, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        OnboardingStep.entries.forEach { step ->
            val active = step == current
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (active) 24.dp else 8.dp)
                    .background(
                        color = if (active) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column {
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ColumnScope.WelcomeStep() {
    val openLink = rememberLinkOpener()
    var showAbout by rememberSaveable { mutableStateOf(false) }

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })

    StepHeader(
        title = stringResource(R.string.onboarding_title_welcome),
        subtitle = stringResource(R.string.onboarding_welcome_select)
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
    ) {
        welcomeLinks().forEach { link ->
            WelcomeRow(
                link = link,
                onClick = {
                    if (link.id == 0) showAbout = true else openLink(link.url, link.title)
                }
            )
        }
    }
}

@Composable
private fun WelcomeRow(link: Link, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    DenseListItem(
        selected = false,
        onClick = onClick,
        interactionSource = interactionSource,
        headlineContent = { Text(text = link.title) },
        supportingContent = { Text(text = link.subtitle) },
        leadingContent = {
            Icon(
                painter = painterResource(link.icon),
                contentDescription = null,
                tint = if (focused) LocalContentColor.current else MaterialTheme.colorScheme.primary
            )
        }
    )
}

@Composable
private fun ColumnScope.PermissionsStep(
    permissions: List<Permission>,
    focusTarget: PermissionType?,
    onRequestPermission: (PermissionType) -> Unit
) {
    StepHeader(
        title = stringResource(R.string.onboarding_title_permissions),
        subtitle = stringResource(R.string.onboarding_permission_select)
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        permissions.sortedBy { it.optional }.forEach { permission ->
            PermissionCard(
                permission = permission,
                takesFocus = permission.type == focusTarget,
                onGrant = { onRequestPermission(permission.type) }
            )
        }
    }
}

@Composable
private fun PermissionCard(permission: Permission, takesFocus: Boolean, onGrant: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = SurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_small)
                    )
                ) {
                    Text(text = permission.title, style = MaterialTheme.typography.titleMedium)
                    val need = when {
                        permission.optional -> R.string.item_optional
                        else -> R.string.item_required
                    }
                    LabelBadge(text = stringResource(need), emphasized = !permission.optional)
                }
                Text(
                    text = permission.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (permission.isGranted) {
                RowActionDone(text = stringResource(R.string.action_granted))
            } else {
                val label = stringResource(R.string.action_grant_named, permission.title)
                Button(
                    onClick = onGrant,
                    modifier = Modifier
                        .semantics { contentDescription = label }
                        .then(if (takesFocus) Modifier.firstFocusOnTv() else Modifier)
                ) {
                    Text(text = stringResource(R.string.action_grant))
                }
            }
        }
    }
}

@Composable
private fun StepButtons(
    primary: String,
    onPrimary: () -> Unit,
    primaryModifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            dimensionResource(R.dimen.spacing_medium),
            Alignment.End
        )
    ) {
        if (onBack != null) {
            OutlinedButton(onClick = onBack) { Text(text = stringResource(R.string.action_back)) }
        }
        Button(onClick = onPrimary, modifier = primaryModifier) { Text(text = primary) }
    }
}
