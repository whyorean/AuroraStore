/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.store.R
import com.aurora.store.compose.composable.LabelBadge
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.room.account.Account

val AccountAvatarSize = 40.dp

/**
 * The shared anonymous account shows as "Anonymous", never the dispenser's address or
 * picture, which belong to whoever runs the dispenser.
 */
@Immutable
data class AccountIdentity(
    val isAnonymous: Boolean,
    val name: String? = null,
    val email: String? = null,
    val pictureUrl: String? = null
) {
    companion object {
        fun of(account: Account) = AccountIdentity(
            isAnonymous = account.isAnonymous,
            name = account.displayName,
            email = account.email,
            pictureUrl = account.profilePicUrl
        )

        fun of(authProvider: AuthProvider): AccountIdentity {
            val profile = authProvider.authData?.userProfile
            return AccountIdentity(
                isAnonymous = authProvider.isAnonymous,
                name = profile?.name,
                email = profile?.email,
                pictureUrl = profile?.artwork?.url
            )
        }
    }
}

val AccountIdentity.title: String
    @Composable
    get() = when {
        isAnonymous -> stringResource(R.string.account_anonymous)
        else -> name?.takeIf { it.isNotBlank() }
            ?: email
            ?: stringResource(R.string.status_unavailable)
    }

val AccountIdentity.detail: String
    @Composable
    get() = when {
        isAnonymous -> stringResource(R.string.account_anonymous_summary)
        else -> email ?: stringResource(R.string.status_unavailable)
    }

@Composable
fun AccountAvatar(
    identity: AccountIdentity,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescription: String? = null
) {
    val pictureUrl = identity.pictureUrl?.takeUnless { identity.isAnonymous || it.isBlank() }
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

@Composable
fun AccountAvatar(
    authProvider: AuthProvider,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescription: String? = null
) {
    AccountAvatar(
        identity = AccountIdentity.of(authProvider),
        modifier = modifier,
        size = size,
        contentDescription = contentDescription
    )
}

@Composable
fun AccountSummary(
    identity: AccountIdentity,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountAvatar(identity = identity, size = AccountAvatarSize)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = identity.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = identity.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun AccountChoices(
    accounts: List<Account>,
    onSelect: (Account) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(R.dimen.spacing_xsmall))
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(vertical = dimensionResource(R.dimen.spacing_xsmall))
    ) {
        accounts.forEachIndexed { index, account ->
            if (index > 0) HorizontalDivider()
            AccountSummary(
                identity = AccountIdentity.of(account),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelect(account) }
                    .padding(
                        horizontal = dimensionResource(R.dimen.spacing_medium),
                        vertical = dimensionResource(R.dimen.spacing_small)
                    ),
                trailing = if (account.isDefault) {
                    { LabelBadge(text = stringResource(R.string.account_default)) }
                } else {
                    null
                }
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun AccountSummaryPreview() {
    Column {
        AccountSummary(identity = AccountIdentity(isAnonymous = true))
        AccountSummary(
            identity = AccountIdentity(
                isAnonymous = false,
                name = "Alex",
                email = "alex@example.com"
            ),
            trailing = { LabelBadge(text = "Default") }
        )
    }
}
