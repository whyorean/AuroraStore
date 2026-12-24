/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import android.content.Context
import com.aurora.store.R
import com.aurora.store.compose.ui.commons.SortOrder
import com.aurora.store.compose.ui.commons.enumValueOrDefault
import com.aurora.store.data.room.update.Update
import com.aurora.store.util.Preferences
import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

enum class UpdateSortBy { NAME, DATE_UPDATED, PACKAGE_NAME, RELEVANCE }

data class UpdateSort(
    val sortBy: UpdateSortBy = UpdateSortBy.NAME,
    val sortOrder: SortOrder = SortOrder.ASC
) {
    companion object {
        fun of(sortBy: String, sortOrder: String): UpdateSort {
            val default = UpdateSort()
            return UpdateSort(
                sortBy = enumValueOrDefault(sortBy, default.sortBy),
                sortOrder = enumValueOrDefault(sortOrder, default.sortOrder)
            )
        }

        fun load(context: Context): UpdateSort = of(
            Preferences.getString(context, Preferences.PREFERENCE_UPDATES_SORT_BY),
            Preferences.getString(context, Preferences.PREFERENCE_UPDATES_SORT_ORDER)
        )
    }

    fun save(context: Context) {
        Preferences.putString(context, Preferences.PREFERENCE_UPDATES_SORT_BY, sortBy.name)
        Preferences.putString(context, Preferences.PREFERENCE_UPDATES_SORT_ORDER, sortOrder.name)
    }
}

fun UpdateSortBy.labelRes(): Int = when (this) {
    UpdateSortBy.NAME -> R.string.installed_sort_name
    UpdateSortBy.DATE_UPDATED -> R.string.installed_sort_date_updated
    UpdateSortBy.PACKAGE_NAME -> R.string.installed_sort_package_name
    UpdateSortBy.RELEVANCE -> R.string.updates_sort_relevance
}

val Update.key: String get() = "$packageName/$versionCode"

/**
 * Relevance puts first the updates that bring no new permission and no new tracker. Until
 * [newTrackers] is known (`null`) it keeps name order, so rows move once rather than twice.
 * A count that is missing or `null` (the lookup failed) is not taken to mean none.
 * @param locale Play's language, which [Update.updatedOn] is written in
 */
fun List<Update>.sortedFor(
    sort: UpdateSort,
    newTrackers: Map<String, Int?>?,
    locale: Locale = Locale.getDefault()
): List<Update> {
    val byName = compareBy<Update> { it.displayName.lowercase(locale) }
    val comparator = when (sort.sortBy) {
        UpdateSortBy.NAME -> byName
        UpdateSortBy.DATE_UPDATED -> {
            val dates = associate { it.packageName to updatedOnMillis(it.updatedOn, locale) }
            compareBy<Update, Long?>(nullsFirst()) { dates[it.packageName] }.then(byName)
        }
        UpdateSortBy.PACKAGE_NAME -> compareBy { it.packageName }
        UpdateSortBy.RELEVANCE -> if (newTrackers == null) {
            byName
        } else {
            compareBy<Update> {
                it.newPermissions.isNotEmpty() || newTrackers[it.key] != 0
            }.then(byName)
        }
    }
    val descending = Comparator<Update> { a, b -> comparator.compare(b, a) }
    return sortedWith(if (sort.sortOrder == SortOrder.ASC) comparator else descending)
}

/** Updates whose new trackers were never looked up, or whose lookup failed. */
internal fun List<Update>.trackerLookupsDue(results: Map<String, Int?>) =
    filter { results[it.key] == null }

/** Play gives the date as display text in the session's language, e.g. "Aug 27, 2026". */
internal fun updatedOnMillis(text: String, locale: Locale): Long? {
    if (text.isBlank()) return null
    val formats = listOf(
        DateFormat.getDateInstance(DateFormat.MEDIUM, locale),
        DateFormat.getDateInstance(DateFormat.LONG, locale),
        SimpleDateFormat("MMM d, yyyy", Locale.US)
    )
    return formats.firstNotNullOfOrNull { format ->
        format.isLenient = false
        val position = ParsePosition(0)
        format.parse(text.trim(), position)?.time?.takeIf { position.index == text.trim().length }
    }
}
