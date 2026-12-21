/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import android.content.Context
import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import com.aurora.extensions.requiresGMS
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppFile
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.AppFileParceler
import com.aurora.store.data.room.suite.ExternalApk
import com.aurora.store.data.room.update.Update
import com.aurora.store.util.PathUtil
import java.util.Date
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler

@Parcelize
@TypeParceler<AppFile, AppFileParceler>
@Entity(tableName = "download", primaryKeys = ["packageName", "versionCode"])
data class Download(
    val packageName: String,
    val versionCode: Long,
    val offerType: Int,
    val isInstalled: Boolean,
    val displayName: String,
    val iconURL: String,
    val size: Long,
    val id: Int,
    @ColumnInfo("downloadStatus")
    var status: DownloadStatus,
    var progress: Int,
    var speed: Long,
    var timeRemaining: Long,
    var totalFiles: Int,
    var downloadedFiles: Int,
    var fileList: List<AppFile>,
    val sharedLibs: List<SharedLib>,
    val targetSdk: Int = 1,
    val downloadedAt: Long = 0,
    val requiresGMS: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isAutomatic: Boolean = false,
    val failureReason: String? = null,
    @ColumnInfo(defaultValue = "")
    val versionName: String = "",
    @ColumnInfo(name = "olderVersionApproved", defaultValue = "0")
    val olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
) : Parcelable {
    val key: String get() = "$packageName/$versionCode"

    val isFinished get() = status in DownloadStatus.finished
    val isRunning get() = status in DownloadStatus.running
    private val isSuccessful get() = status in DownloadStatus.installable

    /**
     * `true` while the download is queued, purchasing, downloading or verifying, i.e.
     * the pipeline is actively working on it. Unlike [isRunning] this also covers
     * [DownloadStatus.VERIFYING], which sits between downloading and completion.
     */
    val isActive get() = isRunning || status == DownloadStatus.VERIFYING

    val isAwaitingInstall get() = status == DownloadStatus.AWAITING_INSTALL

    /** This download, with what [request] approved for an older version when that is more. */
    fun withApprovalOf(request: Download): Download =
        if (request.olderVersionApproval > olderVersionApproval) {
            copy(olderVersionApproval = request.olderVersionApproval)
        } else {
            this
        }

    companion object {
        fun fromApp(app: App): Download = Download(
            app.packageName,
            app.versionCode,
            app.offerType,
            app.isInstalled,
            app.displayName,
            app.iconArtwork.url,
            app.size,
            app.id,
            DownloadStatus.QUEUED,
            0,
            0L,
            0L,
            0,
            0,
            app.fileList.filterNot { it.url.isBlank() },
            app.dependencies.dependentLibraries.map { SharedLib.fromApp(it) },
            app.targetSdk,
            Date().time,
            app.requiresGMS(),
            versionName = app.versionName
        )

        fun fromUpdate(update: Update): Download = Download(
            update.packageName,
            update.versionCode,
            update.offerType,
            true,
            update.displayName,
            update.iconURL,
            update.size,
            update.id,
            DownloadStatus.QUEUED,
            0,
            0L,
            0L,
            0,
            0,
            update.fileList.filterNot { it.url.isBlank() },
            update.sharedLibs,
            update.targetSdk,
            Date().time,
            versionName = update.versionName
        )

        fun fromExternalApk(externalApk: ExternalApk): Download = Download(
            packageName = externalApk.packageName,
            versionCode = externalApk.versionCode,
            offerType = 0,
            isInstalled = false,
            displayName = externalApk.displayName,
            iconURL = externalApk.iconURL,
            size = 0,
            id = 0,
            status = DownloadStatus.QUEUED,
            progress = 0,
            speed = 0L,
            timeRemaining = 0L,
            totalFiles = 1,
            downloadedFiles = 0,
            fileList = externalApk.fileList,
            sharedLibs = emptyList(),
            versionName = externalApk.versionName
        )
    }

    /**
     * Whether this is the build [other] downloads. The version code alone isn't enough: a
     * nightly self-update keeps it from build to build, and only file hashes tell builds
     * apart. A side without a hash (a Play download before purchase) leaves it to the code.
     */
    fun isSameBuild(other: Download): Boolean {
        if (versionCode != other.versionCode) return false
        val theirs = other.fileList.associateBy { it.name }
        return fileList.none { file ->
            val their = theirs[file.name] ?: return@none false
            when {
                file.sha256.isNotBlank() && their.sha256.isNotBlank() -> file.sha256 != their.sha256
                file.sha1.isNotBlank() && their.sha1.isNotBlank() -> file.sha1 != their.sha1
                else -> false
            }
        }
    }

    fun canInstall(context: Context): Boolean = isSuccessful && hasDownloadedFiles(context)

    fun hasDownloadedFiles(context: Context): Boolean {
        val dir = PathUtil.getAppDownloadDir(context, packageName, versionCode)
        // Every APK the download lists; an empty/partially-cleaned directory must not look
        // installable. Without a list, at least one actual APK on disk.
        return listedApks(fileList, dir)?.isNotEmpty()
            ?: (dir.listFiles()?.any { it.name.endsWith(".apk") } == true)
    }
}
