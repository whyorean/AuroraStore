/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.installer.RootInstaller
import com.aurora.store.data.installer.SessionInstaller
import com.aurora.store.data.model.InstallerInfo

@Composable
fun InstallerListItem(
    modifier: Modifier = Modifier,
    installerInfo: InstallerInfo,
    isSelected: Boolean = false,
    isSetUp: Boolean? = true,
    onClick: () -> Unit = {}
) {
    val description = stringResource(installerInfo.description)
    val subtitle = stringResource(installerInfo.subtitle)

    AuroraListItem(
        modifier = modifier.selectable(
            selected = isSelected,
            role = Role.RadioButton,
            onClick = onClick
        ),
        headline = stringResource(installerInfo.title),
        supporting = when (isSetUp) {
            true -> subtitle
            false -> stringResource(
                R.string.pref_summary_joined,
                stringResource(R.string.installer_not_set_up),
                subtitle
            )
            // Holds the line a status will take, so the rows below stay put once it is known
            null -> stringResource(
                R.string.pref_summary_joined,
                stringResource(R.string.status_verifying),
                subtitle
            )
        },
        // Name the app providing this installer, where several can serve the same one
        tertiary = installerInfo.provider
            ?.let { stringResource(R.string.installer_provider, description, it) }
            ?: description,
        verticalPadding = dimensionResource(R.dimen.spacing_small),
        trailing = { RadioButton(selected = isSelected, onClick = null) }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun InstallerListItemPreview() {
    InstallerListItem(installerInfo = SessionInstaller.installerInfo, isSelected = true)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun InstallerListItemNotSetUpPreview() {
    InstallerListItem(installerInfo = RootInstaller.installerInfo, isSetUp = false)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun InstallerListItemProviderPreview() {
    InstallerListItem(
        installerInfo = SessionInstaller.installerInfo.copy(provider = "Shevery"),
        isSelected = true
    )
}
