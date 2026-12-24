/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.gplayapi.model.AppFile
import java.io.File

/**
 * The APKs [fileList] names in [dir], not whatever sits there: a split left by an earlier
 * attempt (another device or locale) must not be installed with them. Empty when one is
 * missing, so an incomplete set is never installed; null when the list names no APK.
 */
internal fun listedApks(fileList: List<AppFile>, dir: File): List<File>? {
    val apks = fileList.filter { it.type == AppFile.Type.BASE || it.type == AppFile.Type.SPLIT }
    if (apks.isEmpty()) return null

    val files = apks.map { File(dir, it.name) }
    return if (files.all { it.isFile }) files else emptyList()
}
