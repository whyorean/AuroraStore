/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.content.pm.PackageInstaller
import com.aurora.gplayapi.PlayException
import com.google.common.truth.Truth.assertThat
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Test

class UnarchivalStatusTest {

    @Test
    fun networkFailuresAskForConnectivity() {
        assertThat(unarchivalStatusFor(UnknownHostException()))
            .isEqualTo(PackageInstaller.UNARCHIVAL_ERROR_NO_CONNECTIVITY)
        assertThat(unarchivalStatusFor(SocketTimeoutException()))
            .isEqualTo(PackageInstaller.UNARCHIVAL_ERROR_NO_CONNECTIVITY)
    }

    @Test
    fun otherFailuresAreGeneric() {
        assertThat(unarchivalStatusFor(PlayException.NotFound()))
            .isEqualTo(PackageInstaller.UNARCHIVAL_GENERIC_ERROR)
        assertThat(unarchivalStatusFor(IllegalStateException()))
            .isEqualTo(PackageInstaller.UNARCHIVAL_GENERIC_ERROR)
    }
}
