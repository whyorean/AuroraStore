/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.pm.PackageManager
import android.os.Build
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.data.room.download.OlderVersionApproval.INSTALL_OVER
import com.aurora.store.data.room.download.OlderVersionApproval.NONE
import com.aurora.store.data.room.download.OlderVersionApproval.UNINSTALL_FIRST
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OlderVersionTest {

    @Test
    fun anAppNotInstalledIsJustInstalled() {
        assertThat(step(download(10, UNINSTALL_FIRST), 0, installsOver = false))
            .isEqualTo(OlderVersionStep.INSTALL)
    }

    @Test
    fun aNewerOrTheSameVersionIsJustInstalled() {
        assertThat(step(download(10, UNINSTALL_FIRST), 9, installsOver = false))
            .isEqualTo(OlderVersionStep.INSTALL)
        assertThat(step(download(10, UNINSTALL_FIRST), 10, installsOver = false))
            .isEqualTo(OlderVersionStep.INSTALL)
    }

    @Test
    fun anOlderVersionNobodyApprovedNeverUninstallsTheApp() {
        assertThat(step(download(10, NONE), 11, installsOver = false))
            .isEqualTo(OlderVersionStep.INSTALL)
    }

    @Test
    fun anApprovedOlderVersionGoesOverTheNewerOneWhereTheInstallerCan() {
        assertThat(step(download(10, INSTALL_OVER), 11, installsOver = true))
            .isEqualTo(OlderVersionStep.INSTALL)
        assertThat(step(download(10, UNINSTALL_FIRST), 11, installsOver = true))
            .isEqualTo(OlderVersionStep.INSTALL)
    }

    @Test
    fun anOlderVersionApprovedForUninstallingUninstallsTheNewerOneFirst() {
        assertThat(step(download(10, UNINSTALL_FIRST), 11, installsOver = false))
            .isEqualTo(OlderVersionStep.UNINSTALL_FIRST)
    }

    @Test
    fun anApprovalToKeepTheDataNeverTurnsIntoAnUninstall() {
        assertThat(step(download(10, INSTALL_OVER), 11, installsOver = false))
            .isEqualTo(OlderVersionStep.REFUSE)
    }

    @Test
    fun anOlderVersionIsRefusedWhenUninstallingWouldStillLeaveANewerOne() {
        assertThat(step(download(10, UNINSTALL_FIRST), 12, installsOver = false, leftBehind = 11))
            .isEqualTo(OlderVersionStep.REFUSE)
        assertThat(step(download(10, UNINSTALL_FIRST), 12, installsOver = false, leftBehind = 10))
            .isEqualTo(OlderVersionStep.UNINSTALL_FIRST)
    }

    @Test
    fun uninstallingAnAppInstalledOnlyHereLeavesNothing() {
        assertThat(
            versionLeftByUninstall(
                installedVersionCode = 11,
                isSystem = false,
                factoryVersionCode = null,
                inOtherProfile = false
            )
        ).isEqualTo(0)
    }

    @Test
    fun uninstallingAnUpdatedSystemAppLeavesTheVersionThatCameWithTheDevice() {
        assertThat(
            versionLeftByUninstall(
                installedVersionCode = 11,
                isSystem = true,
                factoryVersionCode = 5,
                inOtherProfile = false
            )
        ).isEqualTo(5)
        assertThat(
            versionLeftByUninstall(
                installedVersionCode = 11,
                isSystem = true,
                factoryVersionCode = null,
                inOtherProfile = false
            )
        ).isEqualTo(11)
    }

    @Test
    fun uninstallingAnAppAlsoInAnotherProfileLeavesItOnTheDevice() {
        assertThat(
            versionLeftByUninstall(
                installedVersionCode = 11,
                isSystem = false,
                factoryVersionCode = null,
                inOtherProfile = true
            )
        ).isEqualTo(11)
        assertThat(
            versionLeftByUninstall(
                installedVersionCode = 11,
                isSystem = true,
                factoryVersionCode = 5,
                inOtherProfile = true
            )
        ).isEqualTo(11)
    }

    @Test
    fun theDownloadedApkReplacesTheAppWhenItIsTheChosenVersionBySameDeveloper() {
        assertThat(apk().check(download(10), installedSigners = setOf("key", "old"), SDK_14))
            .isEqualTo(ApkCheck.OK)
    }

    @Test
    fun anApkOfAnotherAppDoesNotReplaceIt() {
        assertThat(apk(packageName = "other").check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.NOT_THE_DOWNLOAD)
    }

    @Test
    fun anApkOfAnotherVersionDoesNotReplaceIt() {
        assertThat(apk(versionCode = 9).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.NOT_THE_DOWNLOAD)
    }

    @Test
    fun anApkSignedByAnotherDeveloperDoesNotReplaceIt() {
        assertThat(apk().check(download(10), installedSigners = setOf("theirs"), SDK_14))
            .isEqualTo(ApkCheck.NOT_THE_DOWNLOAD)
    }

    @Test
    fun nothingIsReplacedWhenEitherSideCannotBeRead() {
        assertThat((null as ApkIdentity?).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.NOT_THE_DOWNLOAD)
        assertThat(apk().check(download(10), installedSigners = emptySet(), SDK_14))
            .isEqualTo(ApkCheck.NOT_THE_DOWNLOAD)
    }

    @Test
    fun anApkNeedingANewerAndroidDoesNotReplaceTheApp() {
        assertThat(apk(minSdk = 35).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.INCOMPATIBLE)
        assertThat(apk(minSdk = 34).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.OK)
    }

    @Test
    fun anApkTargetingAnAndroidTooOldToInstallDoesNotReplaceTheApp() {
        assertThat(apk(targetSdk = 22).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.INCOMPATIBLE)
        assertThat(apk(targetSdk = 23).check(download(10), setOf("key"), SDK_14))
            .isEqualTo(ApkCheck.OK)
        assertThat(apk(targetSdk = 23).check(download(10), setOf("key"), SDK_14 + 1))
            .isEqualTo(ApkCheck.INCOMPATIBLE)
        assertThat(apk(targetSdk = 22).check(download(10), setOf("key"), SDK_14 - 1))
            .isEqualTo(ApkCheck.OK)
    }

    @Test
    fun anApkFileIsReadWithTheOldSignaturesFlagThatAndroid9And10NeedToCollectItsCertificates() {
        listOf(Build.VERSION_CODES.P, Build.VERSION_CODES.Q, Build.VERSION_CODES.R).forEach {
            assertThat(signingFlags(it) and PackageManager.GET_SIGNATURES)
                .isEqualTo(PackageManager.GET_SIGNATURES)
            assertThat(signingFlags(it) and PackageManager.GET_SIGNING_CERTIFICATES)
                .isEqualTo(PackageManager.GET_SIGNING_CERTIFICATES)
        }
        assertThat(signingFlags(Build.VERSION_CODES.O)).isEqualTo(PackageManager.GET_SIGNATURES)
    }

    private fun step(
        download: Download,
        installedVersionCode: Long,
        installsOver: Boolean,
        leftBehind: Long = 0
    ) = olderVersionStep(download, installedVersionCode, installsOver) { leftBehind }

    private fun apk(
        packageName: String = PACKAGE,
        versionCode: Long = 10,
        signers: Set<String> = setOf("key"),
        minSdk: Int = 21,
        targetSdk: Int = 34
    ) = ApkIdentity(packageName, versionCode, signers, minSdk, targetSdk)

    private fun download(versionCode: Long, approval: OlderVersionApproval = UNINSTALL_FIRST) =
        Download(
            packageName = PACKAGE,
            versionCode = versionCode,
            offerType = 1,
            isInstalled = true,
            displayName = "Example",
            iconURL = "",
            size = 0,
            id = 0,
            status = DownloadStatus.COMPLETED,
            progress = 100,
            speed = 0,
            timeRemaining = 0,
            totalFiles = 1,
            downloadedFiles = 1,
            fileList = emptyList(),
            sharedLibs = emptyList(),
            olderVersionApproval = approval
        )

    private companion object {
        const val PACKAGE = "com.example"
        const val SDK_14 = Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }
}
