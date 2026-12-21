/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallCreateArgsTest {

    @Test
    fun anInstallIsCreatedAsPlayForTheUserWithItsSize() {
        assertThat(installCreateArgs(userId = 10, totalSize = 2048, olderVersion = false))
            .containsExactly(
                "pm", "install-create", "-i", "com.android.vending", "--user", "10", "-r",
                "-S", "2048"
            ).inOrder()
    }

    @Test
    fun anOlderVersionAsksToReplaceTheNewerOne() {
        assertThat(installCreateArgs(userId = 0, totalSize = 1, olderVersion = true))
            .contains("-d")
    }

    @Test
    fun otherInstallsDoNotAskToReplaceANewerVersion() {
        assertThat(installCreateArgs(userId = 0, totalSize = 1, olderVersion = false))
            .doesNotContain("-d")
    }
}
