/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.network

import android.content.Context
import android.util.Base64
import android.util.Log
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.data.model.Algorithm
import com.aurora.store.data.model.ProxyInfo
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_INFO
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.CertificatePinner
import okhttp3.Interceptor
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object OkHttpClientModule {

    private const val TAG = "HttpClient"
    private const val INVALID_HOST = "invalid-proxy.invalid"
    private val SUPPORTED_PROXY_PROTOCOLS = setOf("HTTP", "SOCKS", "SOCKS5")

    internal const val UNMATCHABLE_PIN = "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="

    private const val CERT_BEGIN = "-----BEGIN CERTIFICATE-----"
    private const val CERT_END = "-----END CERTIFICATE-----"

    // The chain ends at whichever root the device trusts, so pinning only one fails on some
    private val LETS_ENCRYPT_ROOTS = arrayOf(
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=", // ISRG Root X1
        "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=", // ISRG Root X2
        "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=", // ISRG Root YE
        "sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=" // ISRG Root YR
    )

    // Google Trust Services, which auroraoss.com's CDN certificate comes from: its chain ends at
    // R4 today, and the CDN may move to another root of the set, or to Let's Encrypt
    private val GTS_ROOTS = arrayOf(
        "sha256/hxqRlPTu1bMS/0DITB1SSu0vd4u/8l8TjPgfaAp63Gc=", // GTS Root R1
        "sha256/Vfd95BwDeSQo+NUYxVEEIlvkOlWY2SalKK1lPhzOx78=", // GTS Root R2
        "sha256/QXnt2YHvdHR3tJYmQIr0Paosp6t/nggsEGD4QJZ3Q0g=", // GTS Root R3
        "sha256/mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c=" // GTS Root R4
    )
    private val SECTIGO_ROOTS = arrayOf(
        "sha256/x4QzPSC810K5/cMjb05Qm4k3Bw5zBn4lTdO/nEW/Td4=", // USERTrust RSA
        "sha256/Douxi77vs4G+Ib/BogbTFymEYq0QSFXwSgVCaZcI09Q=" // Sectigo Root R46
    )

    /**
     * This network interceptor tags authenticated responses with `Vary: Authorization` so the cache
     * partitions entries per account instead of by URL alone.
     */
    private val varyByAuthorizationInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        val needsVary = request.header("Authorization") != null &&
            response.headers("Vary").none { it.contains("Authorization", ignoreCase = true) }
        if (needsVary) {
            response.newBuilder().addHeader("Vary", "Authorization").build()
        } else {
            response
        }
    }

    @Provides
    @Singleton
    fun providesOkHttpClientInstance(
        certificatePinner: CertificatePinner,
        proxy: Proxy?,
        cache: Cache,
        @ApplicationContext context: Context,
        json: Json
    ): OkHttpClient {
        val okHttpClientBuilder = OkHttpClient().newBuilder()
            .cache(cache)
            .addNetworkInterceptor(varyByAuthorizationInterceptor)
            .proxy(proxy)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)

        if (!BuildConfig.DEBUG) {
            okHttpClientBuilder.certificatePinner(certificatePinner)
        }

        // SOCKS takes its credentials from the JVM Authenticator set with the proxy; an HTTP
        // proxy only gets them through OkHttp's own
        if (proxy?.type() == Proxy.Type.HTTP) {
            storedProxyInfo(context, json)?.let { info ->
                val user = info.proxyUser
                val password = info.proxyPassword
                if (!user.isNullOrBlank() && !password.isNullOrBlank()) {
                    okHttpClientBuilder.proxyAuthenticator(proxyAuthenticator(user, password))
                }
            }
        }

        return okHttpClientBuilder.build()
    }

    @Provides
    @Singleton
    fun providesCertificatePinnerInstance(@ApplicationContext context: Context): CertificatePinner =
        certificatePinner(getGoogleRootCertHashes(context))

    /**
     * Pins each host Aurora talks to on the roots its chain may end at, never on one key alone:
     * a CA or root change on the server side would otherwise cut the app off from it.
     */
    internal fun certificatePinner(googleRootHashes: List<String>): CertificatePinner {
        // Google needs special handling, see: https://pki.goog/faq/#faq-27
        val googleRootCerts = googlePins(googleRootHashes)

        return CertificatePinner.Builder()
            .add("**.googleapis.com", *googleRootCerts)
            .add("**.google.com", *googleRootCerts)
            .add("**.auroraoss.com", *GTS_ROOTS, *LETS_ENCRYPT_ROOTS)
            .add("gitlab.com", *SECTIGO_ROOTS)
            .add("plexus.techlore.tech", *LETS_ENCRYPT_ROOTS)
            .build()
    }

    @Provides
    @Singleton
    fun providesProxyInstance(@ApplicationContext context: Context, json: Json): Proxy? {
        val proxyInfoString = Preferences.getString(context, PREFERENCE_PROXY_INFO)
        if (proxyInfoString.isNotBlank() && proxyInfoString != "{}") {
            val proxyInfo = storedProxyInfo(context, json)
            if (proxyInfo == null) {
                // Fail closed: the user asked for a proxy, so never fall back to a direct
                // connection (that would leak their IP). Point at an unresolvable host so
                // requests fail until the proxy is fixed or cleared in Settings.
                Log.w(TAG, "Stored proxy configuration is invalid, blocking network access")
                return Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(INVALID_HOST, 1))
            }

            val proxy = Proxy(
                if (proxyInfo.protocol.removeSuffix("5") == "SOCKS") {
                    Proxy.Type.SOCKS
                } else {
                    Proxy.Type.HTTP
                },
                InetSocketAddress.createUnresolved(proxyInfo.host, proxyInfo.port)
            )

            val proxyUser = proxyInfo.proxyUser
            val proxyPassword = proxyInfo.proxyPassword

            if (!proxyUser.isNullOrBlank() && !proxyPassword.isNullOrBlank()) {
                Authenticator.setDefault(object : Authenticator() {
                    // Process-wide: answer the proxy only, never a server's own challenge.
                    // libcore's SOCKS client asks as a server, with protocol "SOCKS5".
                    override fun getPasswordAuthentication(): PasswordAuthentication? =
                        if (requestorType == RequestorType.PROXY ||
                            requestingProtocol.equals("SOCKS5", ignoreCase = true)
                        ) {
                            PasswordAuthentication(proxyUser, proxyPassword.toCharArray())
                        } else {
                            null
                        }
                })
            }
            return proxy
        } else {
            Log.i(TAG, "Proxy is disabled")
            return null
        }
    }

    /**
     * The stored proxy, or null when there is none or it is invalid. Must never throw: this
     * runs while Hilt builds the OkHttpClient in Application.onCreate.
     */
    private fun storedProxyInfo(context: Context, json: Json): ProxyInfo? {
        val proxyInfoString = Preferences.getString(context, PREFERENCE_PROXY_INFO)
        if (proxyInfoString.isBlank() || proxyInfoString == "{}") return null
        return usableProxyInfo(
            runCatching { json.decodeFromString<ProxyInfo>(proxyInfoString) }.getOrNull()
        )
    }

    /**
     * [info] when usable. An HTTPS proxy, which older versions stored, is not: OkHttp can't
     * speak TLS to a proxy, so it would go plain HTTP with the password in cleartext.
     */
    internal fun usableProxyInfo(info: ProxyInfo?): ProxyInfo? = info?.takeIf {
        it.port in 1..65535 && it.host.isNotBlank() && it.protocol in SUPPORTED_PROXY_PROTOCOLS
    }

    @Provides
    @Singleton
    fun providesCacheDir(@ApplicationContext context: Context): Cache {
        val legacyCache = File(context.cacheDir, "http_cache")
        if (legacyCache.exists()) legacyCache.deleteRecursively()

        return Cache(
            directory = File(context.cacheDir, "http_cache_v2"),
            maxSize = 100L * 1024 * 1024
        )
    }

    /**
     * Pins for Google's hosts from the bundled roots' hashes. When none could be read, an
     * unmatchable pin rather than none: no pins would mean no pinning, silently.
     */
    internal fun googlePins(hashes: List<String>): Array<String> = if (hashes.isEmpty()) {
        Log.e(TAG, "No Google root pins could be read, Google hosts will fail to connect")
        arrayOf(UNMATCHABLE_PIN)
    } else {
        hashes.map { "sha256/$it" }.toTypedArray()
    }

    private fun getGoogleRootCertHashes(context: Context): List<String> = try {
        val certs =
            getX509Certificates(context.resources.openRawResource(R.raw.google_roots_ca))
        certs.map {
            val messageDigest = MessageDigest.getInstance(Algorithm.SHA256.value)
            messageDigest.update(it.publicKey.encoded)
            Base64.encodeToString(messageDigest.digest(), Base64.NO_WRAP)
        }
    } catch (exception: Exception) {
        Log.e(TAG, "Failed to get SHA256 certificate hash", exception)
        emptyList()
    }

    private fun getX509Certificates(inputStream: InputStream): List<X509Certificate> {
        val certificateFactory = CertificateFactory.getInstance("X509")
        val rawCerts = inputStream
            .bufferedReader()
            .use { it.readText() }
            .split(CERT_END)
            .map { it.substringAfter(CERT_BEGIN).substringBefore(CERT_END).replace("\n", "") }
            .filterNot { it.isBlank() }
        val decodedCerts = rawCerts.map { Base64.decode(it, Base64.DEFAULT) }
        return decodedCerts.map {
            certificateFactory.generateCertificate(ByteArrayInputStream(it)) as X509Certificate
        }
    }
}
