/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.security

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The process-wide codec, shared with [com.aurora.store.util.Preferences] which has no DI. */
object Secrets {
    val codec: SecretCodec by lazy { SecretCodec(KeystoreSecretCipher()) }
}

@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {

    @Provides
    @Singleton
    fun providesSecretCodec(): SecretCodec = Secrets.codec
}
