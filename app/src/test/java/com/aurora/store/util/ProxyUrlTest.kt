/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.store.data.model.ProxyInfo
import com.aurora.store.data.network.OkHttpClientModule
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProxyUrlTest {

    @Test
    fun acceptsValidPorts() {
        assertThat(CommonUtil.parseProxyUrl("http://127.0.0.1:8080")?.port).isEqualTo(8080)
        assertThat(CommonUtil.parseProxyUrl("socks5://host:1")?.port).isEqualTo(1)
        assertThat(CommonUtil.parseProxyUrl("http://host:65535")?.port).isEqualTo(65535)
    }

    @Test
    fun rejectsOutOfRangePorts() {
        assertThat(CommonUtil.parseProxyUrl("http://127.0.0.1:99999")).isNull()
        assertThat(CommonUtil.parseProxyUrl("http://127.0.0.1:0")).isNull()
        assertThat(CommonUtil.parseProxyUrl("http://127.0.0.1:65536")).isNull()
    }

    @Test
    fun rejectsPortsThatOverflowInt() {
        assertThat(CommonUtil.parseProxyUrl("http://127.0.0.1:12345678901")).isNull()
    }

    @Test
    fun passwordsMayContainColonsAndAts() {
        val info = CommonUtil.parseProxyUrl("http://me:p:a@ss@host:3128")!!

        assertThat(info.proxyUser).isEqualTo("me")
        assertThat(info.proxyPassword).isEqualTo("p:a@ss")
        assertThat(info.host).isEqualTo("host")
    }

    @Test
    fun percentEncodedCredentialsAreDecoded() {
        val info = CommonUtil.parseProxyUrl("http://me%40x:p%3As@host:3128")!!

        assertThat(info.proxyUser).isEqualTo("me@x")
        assertThat(info.proxyPassword).isEqualTo("p:s")
    }

    @Test
    fun httpsProxiesAreRejected() {
        assertThat(CommonUtil.parseProxyUrl("https://me:secret@host:443")).isNull()
        assertThat(CommonUtil.parseProxyUrl("http://me:secret@host:3128")).isNotNull()
        assertThat(CommonUtil.parseProxyUrl("socks://host:1080")).isNotNull()
    }

    @Test
    fun aStoredHttpsProxyIsNotUsedAsPlainHttp() {
        val stored = ProxyInfo("HTTPS", "host", 443, "me", "secret")

        assertThat(OkHttpClientModule.usableProxyInfo(stored)).isNull()
        assertThat(OkHttpClientModule.usableProxyInfo(stored.copy(protocol = "HTTP")))
            .isNotNull()
        assertThat(OkHttpClientModule.usableProxyInfo(stored.copy(protocol = "SOCKS5")))
            .isNotNull()
        assertThat(OkHttpClientModule.usableProxyInfo(stored.copy(protocol = "HTTP", port = 0)))
            .isNull()
    }

    @Test
    fun theSettingsRowShowsTheProxyWithoutItsCredentials() {
        assertThat(CommonUtil.proxyDisplayUrl("socks5://user:p@ss:word@10.0.0.1:1080"))
            .isEqualTo("socks5://10.0.0.1:1080")
        assertThat(CommonUtil.proxyDisplayUrl("http://127.0.0.1:8080"))
            .isEqualTo("http://127.0.0.1:8080")
    }

    @Test
    fun theSettingsRowShowsNothingWithoutAUsableProxy() {
        assertThat(CommonUtil.proxyDisplayUrl("")).isNull()
        assertThat(CommonUtil.proxyDisplayUrl("not a proxy")).isNull()
    }
}
