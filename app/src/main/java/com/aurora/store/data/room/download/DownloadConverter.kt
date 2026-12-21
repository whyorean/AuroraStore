/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import android.util.Log
import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter
import com.aurora.gplayapi.model.AppFile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Singleton
@ProvidedTypeConverter
class DownloadConverter @Inject constructor(private val json: Json) {

    @TypeConverter
    fun toSharedLibList(string: String): List<SharedLib> = decodeOrEmpty(string)

    @TypeConverter
    fun fromSharedLibList(list: List<SharedLib>): String = json.encodeToString(list)

    @TypeConverter
    fun toGPlayFileList(string: String): List<AppFile> = decodeOrEmpty(string)

    @TypeConverter
    fun fromGPlayFileList(list: List<AppFile>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(string: String): List<String> = decodeOrEmpty(string)

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toOlderVersionApproval(value: Int): OlderVersionApproval =
        OlderVersionApproval.entries.getOrElse(value) { OlderVersionApproval.NONE }

    @TypeConverter
    fun fromOlderVersionApproval(approval: OlderVersionApproval): Int = approval.ordinal

    /**
     * Empty rather than throwing on an undecodable value: Room reads the downloads at
     * startup, so one bad row would crash every launch. The worker re-resolves an empty list.
     */
    private inline fun <reified T> decodeOrEmpty(string: String): List<T> = try {
        json.decodeFromString<List<T>>(string)
    } catch (exception: SerializationException) {
        Log.w(TAG, "Dropping an undecodable ${T::class.simpleName} list", exception)
        emptyList()
    } catch (exception: IllegalArgumentException) {
        Log.w(TAG, "Dropping an undecodable ${T::class.simpleName} list", exception)
        emptyList()
    }

    private companion object {
        const val TAG = "DownloadConverter"
    }
}
