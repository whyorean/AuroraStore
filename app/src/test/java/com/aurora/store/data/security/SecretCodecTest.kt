/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.security

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SecretCodecTest {

    private class FakeCipher(var works: Boolean = true) : SecretCipher {
        override fun encrypt(plain: String): String? = if (works) plain.reversed() else null
        override fun decrypt(encoded: String): String? = if (works) encoded.reversed() else null
    }

    private val cipher = FakeCipher()
    private val codec = SecretCodec(cipher)

    @Test
    fun sealedValuesAreNotThePlainText() {
        val sealed = codec.seal("super-secret-token")

        assertThat(sealed).doesNotContain("super-secret-token")
        assertThat(codec.isSealed(sealed)).isTrue()
    }

    @Test
    fun aSealedValueOpensToTheOriginal() {
        assertThat(codec.open(codec.seal("super-secret-token"))).isEqualTo("super-secret-token")
    }

    @Test
    fun sealingTwiceDoesNotDoubleEncrypt() {
        val once = codec.seal("token")
        assertThat(codec.seal(once)).isEqualTo(once)
    }

    @Test
    fun emptyStaysEmpty() {
        assertThat(codec.seal("")).isEmpty()
        assertThat(codec.open("")).isEmpty()
    }

    @Test
    fun aLegacyPlaintextValueStillOpens() {
        assertThat(codec.open("old-plain-token")).isEqualTo("old-plain-token")
        assertThat(codec.isSealed("old-plain-token")).isFalse()
    }

    @Test
    fun aValueThatCannotBeDecryptedOpensEmpty() {
        val sealed = codec.seal("token")
        cipher.works = false

        assertThat(codec.open(sealed)).isEmpty()
    }

    @Test
    fun aBrokenKeystoreStoresPlaintextInsteadOfLosingTheLogin() {
        cipher.works = false

        assertThat(codec.seal("token")).isEqualTo("token")
    }
}
