/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AccountIdentityTest {

    @Test
    fun everyAccountShowsItsPictureTheAnonymousOneToo() {
        val url = "https://example.com/picture"
        assertThat(AccountIdentity(isAnonymous = true, pictureUrl = url).avatarUrl).isEqualTo(url)
        assertThat(AccountIdentity(isAnonymous = false, pictureUrl = url).avatarUrl).isEqualTo(url)
    }

    @Test
    fun anAccountWithoutAPictureGetsTheFallback() {
        assertThat(AccountIdentity(isAnonymous = false, pictureUrl = " ").avatarUrl).isNull()
        assertThat(AccountIdentity(isAnonymous = true).avatarUrl).isNull()
    }
}
