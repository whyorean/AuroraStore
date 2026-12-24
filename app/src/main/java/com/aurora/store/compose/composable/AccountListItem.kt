/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.aurora.store.R
import com.aurora.store.compose.ui.commons.AccountIdentity
import com.aurora.store.compose.ui.commons.AccountSummary
import com.aurora.store.data.room.account.Account

@Composable
fun AccountListItem(account: Account, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AccountSummary(
        identity = AccountIdentity.of(account),
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_large),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
        trailing = if (account.isDefault) {
            { LabelBadge(text = stringResource(R.string.account_default)) }
        } else {
            null
        }
    )
}
