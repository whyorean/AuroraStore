/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.DataSafetyEntry
import com.aurora.gplayapi.model.DataSafetyEntryType
import com.aurora.gplayapi.model.DataSafetyReport
import com.aurora.store.R
import com.aurora.store.compose.composable.ExternalLinkIcon
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable to display app's data safety report, supposed to be used as a part
 * of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param report App's data safety report
 * @param privacyPolicyUrl App's privacy policy URL
 */
@Composable
fun DataSafety(report: DataSafetyReport, privacyPolicyUrl: String) {
    val openLink = rememberLinkOpener()
    val policyUrl = privacyPolicyUrl.ifBlank { report.privacyUrl }
    val shared = report.sectionFor(DataSafetyEntryType.DATA_SHARED)
    val collected = report.sectionFor(DataSafetyEntryType.DATA_COLLECTED)

    SectionHeader(
        title = stringResource(R.string.details_data_safety_title),
        subtitle = stringResource(R.string.details_data_safety_subtitle)
    )

    if (shared == DataSafetySection.NotProvided && collected == DataSafetySection.NotProvided) {
        Info(
            painter = painterResource(R.drawable.ic_privacy),
            title = AnnotatedString(stringResource(R.string.details_data_safety_unavailable)),
            description = AnnotatedString(
                stringResource(R.string.details_data_safety_unavailable_desc)
            )
        )
    } else {
        DeclaredSections(shared = shared, collected = collected)
    }

    if (policyUrl.isNotBlank()) {
        val policyTitle = stringResource(R.string.privacy_policy_title)
        Info(
            painter = painterResource(R.drawable.ic_privacy),
            title = AnnotatedString(policyTitle),
            description = AnnotatedString(text = policyUrl),
            descriptionColor = MaterialTheme.colorScheme.primary,
            trailing = { ExternalLinkIcon() },
            onClickLabel = stringResource(R.string.action_open),
            onClick = { openLink(policyUrl, policyTitle) }
        )
    }
}

@Composable
private fun DeclaredSections(shared: DataSafetySection, collected: DataSafetySection) {
    Info(
        painter = painterResource(R.drawable.ic_share),
        title = AnnotatedString(stringResource(R.string.details_data_safety_shared)),
        description = AnnotatedString(
            shared.describe(R.string.details_data_safety_share_none)
        )
    )
    Info(
        painter = painterResource(R.drawable.ic_cloud_upload),
        title = AnnotatedString(stringResource(R.string.details_data_safety_collect)),
        description = AnnotatedString(
            collected.describe(R.string.details_data_safety_collect_none)
        )
    )
}

@Composable
private fun DataSafetySection.describe(@StringRes declaredNone: Int): String = when (this) {
    is DataSafetySection.Listed -> names.joinToString(", ")
    DataSafetySection.DeclaredNone -> stringResource(declaredNone)
    DataSafetySection.NotProvided -> stringResource(R.string.details_data_safety_unavailable)
}

internal sealed interface DataSafetySection {
    data class Listed(val names: List<String>) : DataSafetySection

    data object DeclaredNone : DataSafetySection

    /**
     * Play has nothing for the section: the developer never filled in the form. The web lane
     * still sends the section, blank, and the getItems lane leaves it out.
     */
    data object NotProvided : DataSafetySection
}

internal fun DataSafetyReport.sectionFor(type: DataSafetyEntryType): DataSafetySection {
    val entry = entries.firstOrNull { it.type == type } ?: return DataSafetySection.NotProvided
    val names = entry.subEntries.map { it.name }.filter { it.isNotBlank() }
    return when {
        names.isNotEmpty() -> DataSafetySection.Listed(names)
        entry.name.isNotBlank() || entry.description.isNotBlank() -> DataSafetySection.DeclaredNone
        else -> DataSafetySection.NotProvided
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun DataSafetyPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        DataSafety(
            privacyPolicyUrl = app.privacyPolicyUrl,
            report = DataSafetyReport(
                packageName = app.packageName,
                entries = listOf(
                    DataSafetyEntry(
                        type = DataSafetyEntryType.DATA_COLLECTED,
                        name = String(),
                        description = String()
                    ),
                    DataSafetyEntry(
                        type = DataSafetyEntryType.DATA_SHARED,
                        name = String(),
                        description = String()
                    )
                )
            )
        )
    }
}
