/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.accounts

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class GoogleSignInUrlTest {

    @Test
    fun googleSignInPagesStay() {
        listOf(
            "https://accounts.google.com/EmbeddedSetup",
            "https://accounts.google.com/signin/v2/challenge/pwd?flowName=EmbeddedSetupAndroid",
            "https://support.google.com/accounts/answer/1066447",
            "https://policies.google.com/privacy",
            "https://accounts.google.co.uk/accounts/SetSID",
            "https://accounts.google.com.br/accounts/SetSID",
            "https://accounts.google.de/accounts/SetSID",
            "https://accounts.youtube.com/accounts/SetSID",
            "https://google.com/",
            "https://ACCOUNTS.GOOGLE.COM/EmbeddedSetup"
        ).forEach { assertWithMessage(it).that(isGoogleSignInUrl(it)).isTrue() }
    }

    @Test
    fun everythingElseLeaves() {
        listOf(
            "http://accounts.google.com/EmbeddedSetup",
            "https://example.com/",
            "https://google.com.evil.example/",
            "https://accounts.google.com.evil.example/",
            "https://notgoogle.com/",
            "https://evilgoogle.com/",
            "https://accounts.google.com@evil.example/",
            "https://youtube.com.evil.example/",
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///data/data/com.aurora.store/shared_prefs/x.xml",
            "not a url",
            ""
        ).forEach { assertWithMessage(it).that(isGoogleSignInUrl(it)).isFalse() }
    }

    @Test
    fun aPageOffGoogleOpensInTheBrowser() {
        listOf(
            "https://example.com/help",
            "http://example.com/",
            "https://accounts.example-sso.com/saml"
        ).forEach {
            assertWithMessage(it).that(loginNavigation(it)).isEqualTo(LoginNavigation.BROWSER)
        }
    }

    @Test
    fun otherSchemesGoNowhere() {
        listOf("javascript:alert(1)", "intent://scan/#Intent;end", "file:///sdcard/x", "")
            .forEach {
                assertWithMessage(it).that(loginNavigation(it)).isEqualTo(LoginNavigation.BLOCK)
            }
    }

    @Test
    fun signInPagesStayHere() {
        listOf(
            "https://accounts.google.com/EmbeddedSetup",
            "https://accounts.youtube.com/accounts/SetSID",
            "https://accounts.google.co.in/accounts/SetSID"
        ).forEach {
            assertWithMessage(it).that(loginNavigation(it)).isEqualTo(LoginNavigation.STAY)
        }
    }
}
