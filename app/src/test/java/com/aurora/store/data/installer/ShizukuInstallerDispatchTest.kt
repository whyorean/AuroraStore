/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.aurora.store.data.room.download.Download
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * An `install(download, sharedLibPkgName = "")` overload would make the override's own
 * `install(download)` call itself. Checked by shape: a real install needs Shizuku, which a
 * JVM test lacks.
 */
class ShizukuInstallerDispatchTest {

    @Test
    fun installHasNoOverloadAOneArgumentCallCouldFallInto() {
        val installs = ShizukuInstaller::class.java.declaredMethods
            .filter { it.name == "install" }
            .map { it.parameterTypes.toList() }
        assertThat(installs).containsExactly(listOf(Download::class.java))
    }
}
