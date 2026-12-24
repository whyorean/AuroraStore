/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.ui.details.composable.Privacy
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.Report

@Composable
fun PrivacyPage(
    title: String,
    report: Report?,
    reportMissing: Boolean,
    enabled: Boolean,
    trackers: Map<Int, ExodusTracker>
) {
    PageFrame(title = title) {
        Privacy(report = report, reportMissing = reportMissing, isEnabled = enabled)
        if (!enabled) return@PageFrame
        report?.trackers.orEmpty().mapNotNull(trackers::get).forEach { tracker ->
            Info(
                title = AnnotatedString(tracker.name),
                description = tracker.categories.takeIf { it.isNotEmpty() }
                    ?.let { AnnotatedString(it.joinToString()) }
            )
        }
    }
}
