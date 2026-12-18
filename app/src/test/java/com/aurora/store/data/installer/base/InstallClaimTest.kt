/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer.base

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertThrows
import org.junit.Test

class InstallClaimTest {

    private val claims: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Test
    fun anInstallRunsAndFreesThePackage() {
        var ran = false
        assertThat(claims.runClaimed("com.example") { ran = true }).isTrue()
        assertThat(ran).isTrue()
        assertThat(claims).isEmpty()
    }

    @Test
    fun aSecondRequestWhileOneRunsIsDropped() {
        var inner = false
        claims.runClaimed("com.example") {
            assertThat(claims.runClaimed("com.example") { inner = true }).isFalse()
        }
        assertThat(inner).isFalse()
    }

    @Test
    fun otherPackagesAreNotHeldUp() {
        var other = false
        claims.runClaimed("com.example") {
            claims.runClaimed("com.example.other") { other = true }
        }
        assertThat(other).isTrue()
    }

    @Test
    fun aFailedInstallStillFreesThePackage() {
        assertThrows(IllegalStateException::class.java) {
            claims.runClaimed("com.example") { error("pm died") }
        }
        assertThat(claims).isEmpty()
        assertThat(claims.runClaimed("com.example") {}).isTrue()
    }

    @Test
    fun concurrentRequestsRunOnce() {
        val threads = 8
        val ready = CountDownLatch(threads)
        val go = CountDownLatch(1)
        val ran = AtomicInteger()
        val pool = Executors.newFixedThreadPool(threads)
        repeat(threads) {
            pool.execute {
                ready.countDown()
                go.await()
                claims.runClaimed("com.example") {
                    ran.incrementAndGet()
                    // Hold the claim until every other thread has had its try
                    Thread.sleep(200)
                }
            }
        }
        ready.await()
        go.countDown()
        pool.shutdown()
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue()
        assertThat(ran.get()).isEqualTo(1)
    }
}
