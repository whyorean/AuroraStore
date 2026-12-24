/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import com.aurora.store.util.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

@Singleton
class RecentSearchesProvider @Inject constructor(
    private val json: Json,
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val PREFERENCE_RECENT_SEARCHES = "PREFERENCE_RECENT_SEARCHES"
        const val MAX_RECENT_SEARCHES = 10

        internal fun withRecent(
            queries: List<String>,
            query: String,
            max: Int = MAX_RECENT_SEARCHES
        ): List<String> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return queries
            return (listOf(trimmed) + queries.filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(max)
        }

        internal fun decodeRecent(json: Json, raw: String?): List<String> =
            if (raw.isNullOrEmpty()) {
                emptyList()
            } else {
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            }
    }

    private val _queries = MutableStateFlow(
        decodeRecent(
            json,
            Preferences.getPrefs(context).getString(PREFERENCE_RECENT_SEARCHES, null)
        )
    )
    val queries: StateFlow<List<String>> = _queries.asStateFlow()

    fun add(query: String) = save(withRecent(_queries.value, query))

    fun remove(query: String) = save(_queries.value - query)

    fun clear() = save(emptyList())

    @Synchronized
    private fun save(queries: List<String>) {
        if (queries == _queries.value) return
        _queries.value = queries
        if (queries.isEmpty()) {
            Preferences.remove(context, PREFERENCE_RECENT_SEARCHES)
        } else {
            Preferences.putString(context, PREFERENCE_RECENT_SEARCHES, json.encodeToString(queries))
        }
    }
}
