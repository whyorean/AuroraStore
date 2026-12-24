/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraDropdownMenu
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.AppState
import com.aurora.store.util.PackageUtil

/**
 * Menu for the app details screen
 * @param modifier The modifier to be applied to the composable
 * @param onMenuItemClicked Callback when a menu item has been clicked
 * @see MenuItem
 */
@Composable
fun AppDetailsMenu(
    modifier: Modifier = Modifier,
    state: AppState = AppState.Unavailable,
    isFavorite: Boolean = false,
    isExpanded: Boolean = false,
    canManualDownload: Boolean = true,
    canUseOtherAccount: Boolean = false,
    onMenuItemClicked: (menuItem: MenuItem) -> Unit = {}
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(isExpanded) }
    fun onClick(menuItem: MenuItem) {
        onMenuItemClicked(menuItem)
        expanded = false
    }

    val favoriteState = stringResource(
        if (isFavorite) R.string.favorite_state_on else R.string.favorite_state_off
    )
    val favoriteLabel = stringResource(R.string.action_favourite)
    val haptics = LocalHapticFeedback.current
    WithTooltip(label = favoriteLabel) {
        IconToggleButton(
            modifier = Modifier.semantics { stateDescription = favoriteState },
            checked = isFavorite,
            onCheckedChange = { checked ->
                haptics.performHapticFeedback(
                    if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
                )
                onClick(MenuItem.FAVORITE)
            }
        ) {
            Icon(
                painter = if (isFavorite) {
                    painterResource(R.drawable.ic_favorite_checked)
                } else {
                    painterResource(R.drawable.ic_favorite_unchecked)
                },
                contentDescription = favoriteLabel
            )
        }
    }

    TooltipIconButton(
        painter = painterResource(R.drawable.ic_share),
        label = stringResource(R.string.action_share),
        onClick = { onClick(MenuItem.SHARE) }
    )

    Box(modifier = modifier) {
        TooltipIconButton(
            painter = painterResource(R.drawable.ic_more_vert),
            label = stringResource(R.string.menu),
            onClick = { expanded = true }
        )
        AuroraDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.title_manual_download)) },
                onClick = { onClick(MenuItem.MANUAL_DOWNLOAD) },
                enabled = canManualDownload && !state.inProgress()
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(
                            if (state is AppState.Updatable) {
                                R.string.action_update_other_account
                            } else {
                                R.string.action_install_other_account
                            }
                        )
                    )
                },
                onClick = { onClick(MenuItem.INSTALL_OTHER_ACCOUNT) },
                enabled = canUseOtherAccount &&
                    !state.inProgress() &&
                    state !is AppState.Installed
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.action_info)) },
                onClick = { onClick(MenuItem.APP_INFO) },
                enabled = state is AppState.Installed || state is AppState.Updatable
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.action_home_screen)) },
                onClick = { onClick(MenuItem.ADD_TO_HOME) },
                enabled = state is AppState.Installed || state is AppState.Updatable
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.action_view_on_play)) },
                onClick = { onClick(MenuItem.PLAY_STORE) },
                enabled = PackageUtil.isInstalled(context, Constants.PACKAGE_NAME_PLAY_STORE)
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun AppDetailsMenuPreview() {
    TopAppBar(
        actions = {
            AppDetailsMenu(isFavorite = true, isExpanded = true)
        }
    )
}
