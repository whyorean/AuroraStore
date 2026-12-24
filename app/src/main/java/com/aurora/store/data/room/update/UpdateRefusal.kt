/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.update

import android.content.Context
import androidx.annotation.StringRes
import com.aurora.gplayapi.PlayException
import com.aurora.store.R
import com.aurora.store.util.Preferences

data class UpdateRefusal(val packageName: String, val versionCode: Long, val reason: Reason) {

    enum class Reason(@StringRes val label: Int) {
        NOT_AVAILABLE_TO_ACCOUNT(R.string.update_refused_not_available),

        NOT_IN_COUNTRY(R.string.update_refused_country),

        INCOMPATIBLE(R.string.update_refused_incompatible),

        REMOVED(R.string.update_refused_removed),

        NEEDS_ACCOUNT(R.string.update_refused_needs_account)
    }

    fun encode(): String = "$packageName/$versionCode/${reason.name}"

    companion object {

        /**
         * Why Play refused a version, or null for anything that may go away on its own (rate
         * limits, server and network errors, an expired session, an empty file list).
         */
        fun reasonOf(exception: Throwable): Reason? = when (exception) {
            is PlayException.AppNotPurchased -> Reason.NOT_AVAILABLE_TO_ACCOUNT
            is PlayException.AppNotSupported -> when (exception.code) {
                2 -> Reason.NOT_IN_COUNTRY
                else -> Reason.INCOMPATIBLE
            }
            is PlayException.AppRemoved -> Reason.REMOVED
            is PlayException.RequiresAccount -> Reason.NEEDS_ACCOUNT
            else -> null
        }

        fun decode(entry: String): UpdateRefusal? {
            val parts = entry.split('/')
            if (parts.size != 3 || parts[0].isBlank()) return null
            val versionCode = parts[1].toLongOrNull() ?: return null
            val reason = Reason.entries.firstOrNull { it.name == parts[2] } ?: return null
            return UpdateRefusal(parts[0], versionCode, reason)
        }

        fun refusalFor(
            packageName: String,
            versionCode: Long,
            refusals: Map<String, UpdateRefusal>
        ): UpdateRefusal? = refusals[packageName]?.takeIf { it.versionCode == versionCode }

        fun all(context: Context): Map<String, UpdateRefusal> =
            Preferences.getStringSet(context, Preferences.PREFERENCE_REFUSED_UPDATES)
                .mapNotNull { decode(it) }
                .associateBy { it.packageName }

        @Synchronized
        fun record(context: Context, refusal: UpdateRefusal) {
            val others = Preferences.getStringSet(context, Preferences.PREFERENCE_REFUSED_UPDATES)
                .filterNot { decode(it)?.packageName == refusal.packageName }
            Preferences.putStringSet(
                context,
                Preferences.PREFERENCE_REFUSED_UPDATES,
                (others + refusal.encode()).toSet()
            )
        }

        @Synchronized
        fun clear(context: Context, packageName: String) {
            val stored = Preferences.getStringSet(context, Preferences.PREFERENCE_REFUSED_UPDATES)
            val kept = stored.filterNot { decode(it)?.packageName == packageName }.toSet()
            if (kept.size != stored.size) {
                Preferences.putStringSet(context, Preferences.PREFERENCE_REFUSED_UPDATES, kept)
            }
        }
    }
}

fun Update.refusalIn(refusals: Map<String, UpdateRefusal>): UpdateRefusal? =
    UpdateRefusal.refusalFor(packageName, versionCode, refusals)
