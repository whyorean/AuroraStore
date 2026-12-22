/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.data.model.AppState

/** A paid app the account hasn't got may have been bought with another of the user's accounts. */
internal fun offersAccountSwitch(app: App, state: AppState): Boolean {
    val acquiring = state is AppState.Unavailable || state is AppState.Archived
    return acquiring && !app.isFree && app.price.isNotBlank()
}

@Composable
fun AccountSwitchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AuroraTextButton(
            onClick = onClick,
            contentPadding = ButtonDefaults.TextButtonWithIconContentPadding
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_account),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.action_switch_account))
        }
    }
}
