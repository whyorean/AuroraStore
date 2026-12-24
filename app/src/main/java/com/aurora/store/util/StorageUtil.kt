/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.Context
import android.content.Intent
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.getSystemService
import com.aurora.extensions.isNMR1AndAbove
import com.aurora.extensions.isOAndAbove
import com.aurora.store.data.model.StorageRequirement
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "StorageUtil"

object StorageUtil {

    private const val BUFFER_BYTES = 64L * 1024 * 1024

    /**
     * Play reports only the download size, so the install copy is approximated as the same
     * again. Downloads run one at a time, each followed by its install, so only one install
     * copy exists at once. With [autoDelete] each download is also gone once installed, and
     * the largest one is what must fit; without, every download stays.
     *
     * Returns 0 for an unknown size, so a 0-byte app is never blocked on a guess.
     */
    fun requiredBytes(downloadSizes: List<Long>, autoDelete: Boolean): Long {
        val sizes = downloadSizes.filter { it > 0 }
        val largest = sizes.maxOrNull() ?: return 0
        val downloads = if (autoDelete) largest else sizes.sum()
        return downloads + largest + BUFFER_BYTES
    }

    /**
     * On Android O+ this is the allocatable size, which counts cache the system would evict,
     * matching what the worker later reserves via [StorageManager.allocateBytes].
     */
    suspend fun availableBytes(context: Context): Long = withContext(Dispatchers.IO) {
        val dir = PathUtil.getDownloadDirectory(context).apply { mkdirs() }
        if (isOAndAbove) {
            runCatching {
                val storageManager = context.getSystemService<StorageManager>()!!
                return@withContext storageManager
                    .getAllocatableBytes(storageManager.getUuidForPath(dir))
            }.onFailure { Log.w(TAG, "Failed to query allocatable bytes", it) }
        }
        dir.usableSpace
    }

    suspend fun check(
        context: Context,
        downloadSizes: List<Long>,
        appName: String? = null
    ): StorageRequirement = StorageRequirement(
        required = requiredBytes(
            downloadSizes,
            Preferences.getBoolean(context, Preferences.PREFERENCE_AUTO_DELETE, true)
        ),
        available = availableBytes(context),
        appName = appName,
        appCount = downloadSizes.size
    )

    /** The screens that can free [bytes] for downloads, best first. */
    fun freeUpSpaceIntents(context: Context, bytes: Long): List<Intent> = buildList {
        if (isNMR1AndAbove) {
            add(
                Intent(StorageManager.ACTION_MANAGE_STORAGE).apply {
                    putExtra(StorageManager.EXTRA_REQUESTED_BYTES, bytes)
                    downloadVolume(context)?.let { putExtra(StorageManager.EXTRA_UUID, it) }
                }
            )
        }
        add(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    }

    private fun downloadVolume(context: Context): UUID? = if (isOAndAbove) {
        runCatching {
            val dir = PathUtil.getDownloadDirectory(context).apply { mkdirs() }
            context.getSystemService<StorageManager>()!!.getUuidForPath(dir)
        }.onFailure { Log.w(TAG, "Failed to find the download volume", it) }.getOrNull()
    } else {
        null
    }
}
