/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.aurora.gplayapi.model.AppFile
import com.aurora.store.data.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: Download)

    @Query(
        "UPDATE download SET olderVersionApproved = :approval " +
            "WHERE packageName = :packageName AND versionCode = :versionCode"
    )
    suspend fun approveOlderVersion(
        packageName: String,
        versionCode: Long,
        approval: OlderVersionApproval
    )

    @Query(
        "UPDATE download SET olderVersionApproved = 0 " +
            "WHERE packageName = :packageName AND versionCode = :versionCode"
    )
    suspend fun clearOlderVersionApproval(packageName: String, versionCode: Long)

    @Query(
        "UPDATE download SET downloadStatus=:downloadStatus, failureReason=NULL " +
            "WHERE packageName=:packageName AND versionCode=:versionCode"
    )
    suspend fun updateStatus(packageName: String, versionCode: Long, downloadStatus: DownloadStatus)

    @Query(
        "UPDATE download SET downloadStatus=:downloadStatus, failureReason=:reason " +
            "WHERE packageName=:packageName AND versionCode=:versionCode"
    )
    suspend fun updateStatusFailed(
        packageName: String,
        versionCode: Long,
        downloadStatus: DownloadStatus,
        reason: String?
    )

    @Query(
        "UPDATE download SET fileList=:fileList " +
            "WHERE packageName=:packageName AND versionCode=:versionCode"
    )
    suspend fun updateFiles(packageName: String, versionCode: Long, fileList: List<AppFile>)

    @Query(
        "UPDATE download SET size=:size " +
            "WHERE packageName=:packageName AND versionCode=:versionCode"
    )
    suspend fun updateSize(packageName: String, versionCode: Long, size: Long)

    @Query(
        "UPDATE download SET sharedLibs=:sharedLibs " +
            "WHERE packageName=:packageName AND versionCode=:versionCode"
    )
    suspend fun updateSharedLibs(
        packageName: String,
        versionCode: Long,
        sharedLibs: List<SharedLib>
    )

    @Query(
        """
        UPDATE download
        SET progress=:progress, speed=:speed, timeRemaining=:timeRemaining
        WHERE packageName=:packageName AND versionCode=:versionCode
        """
    )
    suspend fun updateProgress(
        packageName: String,
        versionCode: Long,
        progress: Int,
        speed: Long,
        timeRemaining: Long
    )

    @Query("SELECT * FROM download")
    fun downloads(): Flow<List<Download>>

    @Query(
        """
        SELECT * FROM download
        WHERE downloadStatus = 'AWAITING_INSTALL'
        ORDER BY downloadedAt DESC
        """
    )
    fun pendingInstalls(): Flow<List<Download>>

    @RawQuery(observedEntities = [Download::class])
    fun pagedDownloads(query: SupportSQLiteQuery): PagingSource<Int, Download>

    @Query("SELECT * FROM download WHERE packageName = :packageName AND versionCode = :versionCode")
    suspend fun getDownload(packageName: String, versionCode: Long): Download?

    @Query("SELECT * FROM download WHERE packageName = :packageName ORDER BY downloadedAt DESC")
    suspend fun getDownloads(packageName: String): List<Download>

    @Query("DELETE FROM download WHERE packageName = :packageName AND versionCode = :versionCode")
    suspend fun delete(packageName: String, versionCode: Long)

    @Query("DELETE FROM download")
    suspend fun deleteAll()
}
