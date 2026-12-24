/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.aurora.extensions.isNAndAbove
import com.aurora.store.util.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class BlacklistProvider @Inject constructor(
    private val json: Json,
    @ApplicationContext val context: Context
) {

    companion object {
        private const val TAG = "BlacklistProvider"
        private const val PREFERENCE_BLACKLIST = "PREFERENCE_BLACKLIST"
        private const val PRELOAD_BLACKLIST = "/product/etc/com.aurora.store/blacklist.xml"

        /**
         * The stored list, an empty one when nothing is stored, or null when what is stored
         * cannot be read: a caller must then not write, or it would replace the user's list.
         */
        internal fun decodeBlacklist(json: Json, raw: String?): MutableSet<String>? =
            if (raw.isNullOrEmpty()) {
                mutableSetOf()
            } else {
                runCatching { json.decodeFromString<MutableSet<String>>(raw) }.getOrNull()
            }
    }

    private fun storedRaw(): String? =
        Preferences.getPrefs(context).getString(PREFERENCE_BLACKLIST, null)

    private fun preloadRaw(): String? {
        if (!isNAndAbove) return null
        return runCatching {
            val refMethod = Context::class.java.getDeclaredMethod(
                "getSharedPreferences",
                File::class.java,
                Int::class.java
            )
            val prefs = refMethod.invoke(
                context,
                File(PRELOAD_BLACKLIST),
                Context.MODE_PRIVATE
            ) as SharedPreferences
            prefs.getString(PREFERENCE_BLACKLIST, null)
        }.onFailure { Log.w(TAG, "Could not read the preloaded blacklist", it) }.getOrNull()
    }

    /**
     * The list in force: the user's own, else the preload. Null only when the user's own list
     * cannot be read, since writing then would replace it; a broken preload just counts as empty.
     */
    private fun current(): MutableSet<String>? {
        val stored = storedRaw()
        if (stored != null) return decodeBlacklist(json, stored)
        return decodeBlacklist(json, preloadRaw()) ?: mutableSetOf<String>().also {
            Log.w(TAG, "The preloaded blacklist cannot be read")
        }
    }

    val blacklist: MutableSet<String>
        get() = current() ?: mutableSetOf<String>().also {
            Log.e(TAG, "The stored blacklist cannot be read")
        }

    fun readBlacklist(): Set<String>? = current()

    fun isBlacklisted(packageName: String): Boolean = blacklist.contains(packageName)

    fun blacklist(packageName: String) = update { it.add(packageName) }

    fun whitelist(packageName: String) = update { it.remove(packageName) }

    fun blacklistAll(packageNames: Collection<String>) = update { it.addAll(packageNames) }

    fun whitelistAll(packageNames: Collection<String>) =
        update { it.removeAll(packageNames.toSet()) }

    @Synchronized
    private fun update(change: (MutableSet<String>) -> Unit): Set<String>? {
        val list = current()
        if (list == null) {
            Log.e(TAG, "The stored blacklist cannot be read, not changing it")
            return null
        }
        list.apply(change)
        Preferences.putString(context, PREFERENCE_BLACKLIST, json.encodeToString(list))
        return list
    }
}
