/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.store.data.model.DownloadStatus

fun List<Download>.forVersion(packageName: String, versionCode: Long): Download? =
    firstOrNull { it.packageName == packageName && it.versionCode == versionCode }

/**
 * The download a page about [packageName] shows: one in flight, else the [followed] version
 * the page showed last, so a cancelled older version still reads as cancelled, else
 * [versionCode]'s.
 */
fun List<Download>.forPackage(
    packageName: String,
    versionCode: Long? = null,
    followed: Long? = null
): Download? {
    val rows = filter { it.packageName == packageName }
    return rows.firstOrNull { it.isActive || it.status == DownloadStatus.INSTALLING }
        ?: followed?.let { code -> rows.firstOrNull { it.versionCode == code } }
        ?: if (versionCode != null) {
            rows.firstOrNull { it.versionCode == versionCode }
        } else {
            rows.maxByOrNull { it.downloadedAt }
        }
}

fun List<Download>.installTarget(packageName: String, version: Long?): Download? {
    val rows = filter { it.packageName == packageName }
    return version?.let { code -> rows.firstOrNull { it.versionCode == code } }
        ?: rows.filter { it.status in installStages }.maxByOrNull { it.downloadedAt }
        ?: rows.maxByOrNull { it.downloadedAt }
}

private val installStages = setOf(
    DownloadStatus.COMPLETED,
    DownloadStatus.AWAITING_INSTALL,
    DownloadStatus.INSTALLING
)
