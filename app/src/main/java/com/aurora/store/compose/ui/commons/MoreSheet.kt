/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.aurora.store.R
import com.aurora.store.compose.composable.ActionItem
import com.aurora.store.compose.composable.AuroraBottomSheet
import com.aurora.store.compose.composable.SheetDivider
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.viewmodel.commons.MoreViewModel

private data class MoreItem(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSheet(
    onDismiss: () -> Unit,
    onNavigateTo: (Destination) -> Unit = {},
    viewModel: MoreViewModel = hiltViewModel()
) {
    val mainItems = listOf(
        MoreItem(R.string.title_apps_games, R.drawable.ic_installed_apps) {
            onNavigateTo(Destination.Installed)
        },
        MoreItem(R.string.title_blacklist_manager, R.drawable.ic_blacklist) {
            onNavigateTo(Destination.Blacklist)
        },
        MoreItem(R.string.title_favourites_manager, R.drawable.ic_favorite_unchecked) {
            onNavigateTo(Destination.Favourite)
        },
        MoreItem(R.string.title_spoof_manager, R.drawable.ic_spoof) {
            onNavigateTo(Destination.Spoof)
        }
    )
    val extraItems = listOf(
        MoreItem(R.string.title_settings, R.drawable.ic_menu_settings) {
            onNavigateTo(Destination.Settings)
        },
        MoreItem(R.string.title_about, R.drawable.ic_menu_about) { onNavigateTo(Destination.About) }
    )

    AuroraBottomSheet(onDismiss = onDismiss) {
        AccountSummary(
            identity = AccountIdentity.of(viewModel.authProvider),
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.spacing_large),
                end = dimensionResource(R.dimen.spacing_xsmall),
                top = dimensionResource(R.dimen.spacing_small),
                bottom = dimensionResource(R.dimen.spacing_small)
            ),
            trailing = {
                TooltipIconButton(
                    painter = painterResource(R.drawable.ic_account_manager),
                    label = stringResource(R.string.manage_account),
                    onClick = {
                        onNavigateTo(Destination.Accounts)
                        onDismiss()
                    }
                )
            }
        )

        listOf(mainItems, extraItems).forEach { group ->
            SheetDivider()
            group.forEach { item ->
                ActionItem(
                    label = stringResource(item.titleRes),
                    icon = painterResource(item.iconRes),
                    onClick = {
                        item.onClick()
                        onDismiss()
                    }
                )
            }
        }
    }
}
