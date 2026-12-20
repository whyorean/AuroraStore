/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.aurora.store.compose.ui.sheets

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.aurora.store.R
import com.aurora.store.compose.composable.ActionItem
import com.aurora.store.compose.composable.AuroraBottomSheet
import com.aurora.store.compose.composable.SheetDivider
import com.aurora.store.compose.ui.commons.AccountIdentity
import com.aurora.store.compose.ui.commons.AccountSummary
import com.aurora.store.data.room.account.Account

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountActionsSheet(
    account: Account,
    onSetDefault: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    AuroraBottomSheet(onDismiss = onDismiss) {
        AccountSummary(
            identity = AccountIdentity.of(account),
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.spacing_large),
                vertical = dimensionResource(R.dimen.spacing_small)
            )
        )

        SheetDivider()

        if (!account.isDefault) {
            ActionItem(
                label = stringResource(R.string.account_set_default),
                onClick = onSetDefault
            )
        }

        ActionItem(
            label = stringResource(R.string.account_remove),
            destructive = true,
            onClick = onRemove
        )
    }
}
