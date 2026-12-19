/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.store.R
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.providers.AuthProvider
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            AccountHeader(
                viewModel = viewModel,
                onNavigateToAccounts = {
                    onNavigateTo(Destination.Accounts)
                    onDismiss()
                }
            )

            HorizontalDivider()

            Column(
                Modifier.padding(
                    horizontal = dimensionResource(R.dimen.spacing_small),
                    vertical = dimensionResource(R.dimen.spacing_small)
                )
            ) {
                mainItems.forEach { item ->
                    SheetItem(
                        iconRes = item.iconRes,
                        titleRes = item.titleRes,
                        onClick = {
                            item.onClick()
                            onDismiss()
                        }
                    )
                }
            }

            HorizontalDivider()

            Column(
                Modifier.padding(
                    horizontal = dimensionResource(R.dimen.spacing_small),
                    vertical = dimensionResource(R.dimen.spacing_small)
                )
            ) {
                extraItems.forEach { item ->
                    SheetItem(
                        iconRes = item.iconRes,
                        titleRes = item.titleRes,
                        onClick = {
                            item.onClick()
                            onDismiss()
                        }
                    )
                }
            }

            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun SheetItem(@DrawableRes iconRes: Int, @StringRes titleRes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccountHeader(viewModel: MoreViewModel, onNavigateToAccounts: () -> Unit) {
    val isAnonymous = viewModel.authProvider.isAnonymous

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(dimensionResource(R.dimen.spacing_large)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountAvatar(authProvider = viewModel.authProvider, size = 40.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = dimensionResource(R.dimen.spacing_medium))
        ) {
            Text(
                text = if (isAnonymous) {
                    stringResource(R.string.account_anonymous)
                } else {
                    viewModel.authProvider.authData?.userProfile?.name
                        ?: stringResource(R.string.status_unavailable)
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isAnonymous) {
                    stringResource(R.string.account_anonymous_summary)
                } else {
                    viewModel.authProvider.authData?.userProfile?.email
                        ?: stringResource(R.string.status_unavailable)
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        WithTooltip(label = stringResource(R.string.manage_account)) {
            IconButton(onClick = onNavigateToAccounts) {
                Icon(
                    painter = painterResource(R.drawable.ic_account_manager),
                    contentDescription = stringResource(R.string.manage_account)
                )
            }
        }
    }
}

@Composable
fun AccountAvatar(
    authProvider: AuthProvider,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescription: String? = null
) {
    val pictureUrl = authProvider.authData?.userProfile?.artwork?.url
        ?.takeUnless { authProvider.isAnonymous || it.isBlank() }
    val person = painterResource(R.drawable.ic_account)
    if (pictureUrl == null) {
        Icon(
            painter = person,
            contentDescription = contentDescription,
            modifier = modifier.requiredSize(size)
        )
        return
    }
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(pictureUrl)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        placeholder = person,
        error = person,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .requiredSize(size)
            .clip(CircleShape)
    )
}
