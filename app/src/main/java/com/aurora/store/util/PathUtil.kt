/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.Context
import android.os.Environment
import androidx.core.content.pm.PackageInfoCompat
import com.aurora.gplayapi.model.AppFile
import com.aurora.store.data.room.download.Download
import java.io.File
import java.util.UUID

object PathUtil {

    private const val LIBRARIES = "libraries"
    private const val DOWNLOADS = "Downloads"
    private const val SPOOF = "SpoofConfigs"

    private val OBB_PARTIAL_SUFFIXES = listOf(".tmp", ".patch", ".patched")

    fun getOldDownloadDirectories(context: Context): List<File> = listOf(
        File(context.filesDir, DOWNLOADS), // till 4.4.2
        File(context.getExternalFilesDir(null), DOWNLOADS) // till 4.4.2
    )

    fun getDownloadDirectory(context: Context): File = File(context.cacheDir, DOWNLOADS)

    private fun getPackageDirectory(context: Context, packageName: String): File =
        File(getDownloadDirectory(context), packageName)

    fun getAppDownloadDir(context: Context, packageName: String, versionCode: Long): File =
        File(getPackageDirectory(context, packageName), versionCode.toString())

    fun deleteAppDownload(context: Context, packageName: String, versionCode: Long) =
        deleteVersionDir(getAppDownloadDir(context, packageName, versionCode))

    internal fun deleteVersionDir(versionDir: File) {
        versionDir.deleteRecursively()
        versionDir.parentFile?.takeIf { it.list().isNullOrEmpty() }?.delete()
    }

    fun getLibDownloadDir(
        context: Context,
        packageName: String,
        versionCode: Long,
        sharedLibPackageName: String
    ): File = File(
        getAppDownloadDir(context, packageName, versionCode),
        "$LIBRARIES/$sharedLibPackageName"
    )

    /**
     * Returns an instance of java's [File] class for the given [AppFile]
     * @param context [Context]
     * @param playFile [AppFile] to download
     * @param download An instance of [Download]
     */
    fun getLocalFile(context: Context, playFile: AppFile, download: Download): File {
        val sharedLib = download.sharedLibs.find { it.fileList.contains(playFile) }
        return when (playFile.type) {
            AppFile.Type.BASE, AppFile.Type.SPLIT -> {
                val downloadDir = if (sharedLib != null) {
                    getLibDownloadDir(
                        context,
                        download.packageName,
                        download.versionCode,
                        sharedLib.packageName
                    )
                } else {
                    getAppDownloadDir(context, download.packageName, download.versionCode)
                }
                return File(downloadDir, playFile.name)
            }

            AppFile.Type.OBB, AppFile.Type.PATCH -> {
                File(getObbDownloadDir(download.packageName), playFile.name)
            }
        }
    }

    fun getDownloadFiles(context: Context, download: Download): List<DownloadFile> = downloadFiles(
        appDir = getAppDownloadDir(context, download.packageName, download.versionCode),
        obbDir = getObbDownloadDir(download.packageName),
        download = download
    )

    internal fun downloadFiles(appDir: File, obbDir: File, download: Download): List<DownloadFile> {
        fun isObb(file: AppFile) = file.type == AppFile.Type.OBB || file.type == AppFile.Type.PATCH
        fun apksIn(files: List<AppFile>, dir: File, prefix: String) = files.filterNot(::isObb)
            .sortedWith(compareBy({ it.type != AppFile.Type.BASE }, { it.name }))
            .map { DownloadFile("$prefix${it.name}", File(dir, it.name), it.size) }

        val own = apksIn(download.fileList, appDir, "")
        val libraries = download.sharedLibs.flatMap { lib ->
            val prefix = "$LIBRARIES/${lib.packageName}/"
            apksIn(lib.fileList, File(appDir, prefix), prefix)
        }
        val obbs = (download.fileList + download.sharedLibs.flatMap { it.fileList })
            .filter(::isObb)
            .sortedBy { it.name }
            .map {
                DownloadFile(
                    "Android/obb/${download.packageName}/${it.name}",
                    File(obbDir, it.name),
                    it.size
                )
            }
        return own + libraries + obbs
    }

    internal fun <K> allPresent(expected: Map<K, File>): Map<K, File>? =
        expected.takeIf { it.isNotEmpty() && it.values.all(File::exists) }

    /**
     * Resolves every on-disk file belonging to a finished [Download] (base/split APKs,
     * shared-library APKs and OBB/patch files), mapped to the relative path it should
     * occupy inside an exported zip bundle.
     *
     * APKs are taken from the download cache, falling back to the APKs of the installed
     * app when the cache was cleared (e.g. auto-deleted after install). They keep their
     * layout relative to the app's download directory (shared libraries stay under
     * `libraries/<packageName>/`). OBB/patch files live outside the cache, survive the
     * cleanup, and are placed under `Android/obb/<packageName>/` so they can be restored
     * to their on-device location.
     *
     * Files that are missing on disk are skipped, as OBB/patch files are optional.
     */
    fun getExportableFiles(context: Context, download: Download): Map<String, File> {
        val appDir = getAppDownloadDir(context, download.packageName, download.versionCode)
        val playFiles = download.fileList + download.sharedLibs.flatMap { it.fileList }
        val (obbPlayFiles, apkPlayFiles) = playFiles.partition {
            it.type == AppFile.Type.OBB || it.type == AppFile.Type.PATCH
        }

        val cachedApks = apkPlayFiles.associate { playFile ->
            val file = getLocalFile(context, playFile, download)
            file.relativeTo(appDir).invariantSeparatorsPath to file
        }
        val apkFiles = allPresent(cachedApks)
            ?: getInstalledApkFiles(context, download.packageName, download.versionCode)

        val obbFiles = obbPlayFiles.associate { playFile ->
            val file = getLocalFile(context, playFile, download)
            "Android/obb/${download.packageName}/${file.name}" to file
        }.filterValues { it.exists() }

        return apkFiles + obbFiles
    }

    /**
     * Resolves the base and split APKs of the installed [packageName] from their on-device
     * locations, used as a fallback when the downloaded files are no longer cached. Returns
     * an empty map unless the installed version matches [versionCode], so a different
     * installed version is never exported by mistake.
     */
    private fun getInstalledApkFiles(
        context: Context,
        packageName: String,
        versionCode: Long
    ): Map<String, File> {
        val packageInfo = runCatching {
            PackageUtil.getPackageInfo(context, packageName)
        }.getOrNull() ?: return emptyMap()

        if (PackageInfoCompat.getLongVersionCode(packageInfo) != versionCode) return emptyMap()

        val appInfo = packageInfo.applicationInfo ?: return emptyMap()
        val apkPaths = buildList {
            appInfo.sourceDir?.let { add(it) }
            appInfo.splitSourceDirs?.let { addAll(it.filterNotNull()) }
        }

        return apkPaths.map { File(it) }
            .filter { it.exists() }
            .associateBy { it.name }
    }

    fun getZipFile(context: Context, packageName: String, versionCode: Long): File = File(
        getAppDownloadDir(
            context,
            packageName,
            versionCode
        ),
        "${packageName}_$versionCode.apks"
    )

    fun getObbDownloadDir(packageName: String): File =
        File(Environment.getExternalStorageDirectory(), "/Android/obb/$packageName")

    /**
     * Partial downloads left in [packageName]'s OBB folder: shared storage, out of the cache
     * cleanup's reach. Whole OBBs there are the app's data and are never listed.
     */
    fun getObbPartials(packageName: String): List<File> =
        obbPartials(getObbDownloadDir(packageName))

    internal fun obbPartials(dir: File): List<File> = dir.listFiles().orEmpty().filter { file ->
        file.isFile && OBB_PARTIAL_SUFFIXES.any { file.name.endsWith(it) }
    }

    fun getSpoofDirectory(context: Context): File = File(context.filesDir, SPOOF)

    fun getNewEmptySpoofConfig(context: Context): File {
        val file = File(getSpoofDirectory(context), "${UUID.randomUUID()}.properties")
        file.parentFile?.mkdirs()
        file.createNewFile()
        return file
    }
}

data class DownloadFile(val path: String, val file: File, val expectedSize: Long)
