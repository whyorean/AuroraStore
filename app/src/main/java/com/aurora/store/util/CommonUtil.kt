/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.Context
import android.util.Log
import com.aurora.extensions.isQAndAbove
import com.aurora.store.R
import com.aurora.store.data.model.DownloadMath
import com.aurora.store.data.model.ProxyInfo
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

/** One of the app's install sessions; [isCommitted] is null where Android can't tell (before 10). */
internal data class SessionState(val sessionId: Int, val isCommitted: Boolean?)

/**
 * Sessions a cold start may abandon: staged but never committed. A committed one awaits
 * the user's confirmation or is installing, and abandoning it fails that install. Where
 * Android can't tell, it's kept: the system drops sessions left uncommitted for days.
 */
internal fun staleSessionIds(sessions: List<SessionState>): List<Int> =
    sessions.filter { it.isCommitted == false }.map { it.sessionId }

object CommonUtil {

    private const val TAG = "CommonUtil"

    private val diPrefixes: Map<Int, String> = hashMapOf(
        Pair(0, ""),
        Pair(1, ""),
        Pair(3, "K"),
        Pair(6, "M"),
        Pair(9, "B")
    )

    /** [value] shortened to "1B", "100K" and so on; null when it is unknown (0). */
    fun addDiPrefix(value: Long): String? {
        if (value < 1L) return null
        var tempValue = value
        var order = 0
        // "B" is the largest suffix: a trillion stays "1000B" rather than "1null"
        while (tempValue >= 1000 && order < 9) {
            tempValue /= 1000.0.toLong()
            order += 3
        }
        return tempValue.toString() + diPrefixes[order]
    }

    fun getETAString(context: Context, etaInMilliSeconds: Long): String {
        if (etaInMilliSeconds < 0) {
            return context.getString(R.string.download_eta_calculating)
        }
        val (hours, minutes, seconds) = DownloadMath.etaParts(etaInMilliSeconds)
        return when {
            hours > 0 -> {
                context.getString(R.string.download_eta_hrs, hours, minutes, seconds)
            }

            minutes > 0 -> {
                context.getString(R.string.download_eta_min, minutes, seconds)
            }

            else -> {
                context.getString(R.string.download_eta_sec, seconds)
            }
        }
    }

    fun humanReadableByteSpeed(bytes: Long, si: Boolean): String {
        val unit = if (si) 1000 else 1024
        if (bytes < unit) return "$bytes B"
        val exp = (ln(bytes.toDouble()) / ln(unit.toDouble())).toInt()
        val pre = (if (si) "kMGTPE" else "KMGTPE")[exp - 1].toString() + if (si) "" else "i"
        return String.format(
            Locale.getDefault(),
            "%.1f %sB/s",
            bytes / unit.toDouble().pow(exp.toDouble()),
            pre
        )
    }

    fun cleanupInstallationSessions(context: Context) {
        val packageInstaller = context.packageManager.packageInstaller
        val sessions = try {
            packageInstaller.mySessions.map {
                SessionState(it.sessionId, if (isQAndAbove) it.isCommitted else null)
            }
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to list installation sessions", exception)
            return
        }
        for (sessionId in staleSessionIds(sessions)) {
            try {
                packageInstaller.abandonSession(sessionId)
                Log.i(TAG, "Abandoned session id -> $sessionId")
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to abandon session $sessionId", exception)
            }
        }
    }

    private fun String.percentDecoded(): String =
        runCatching { java.net.URLDecoder.decode(replace("+", "%2B"), "UTF-8") }.getOrDefault(this)

    fun parseProxyUrl(proxyUrl: String): ProxyInfo? {
        // The password runs to the last '@', so it may hold ':' and '@'; either part may also be
        // percent-encoded. No https://: OkHttp can't speak TLS to a proxy, so it would run as
        // plain HTTP with the password in cleartext.
        val pattern = """^(http|socks5?)://(?:([^\s:@]+):(\S+)@)?([^\s:@]+):(\d+)$"""
        val match = pattern.toRegex().find(proxyUrl)

        return when {
            match != null -> {
                val protocol = match.groupValues[1].uppercase()
                val username = match.groupValues[2].percentDecoded()
                val password = match.groupValues[3].percentDecoded()
                val url = match.groupValues[4]
                val port = match.groupValues[5].toIntOrNull()?.takeIf { it in 1..65535 }

                port?.let { ProxyInfo(protocol, url, it, username, password) }
            }

            else -> null
        }
    }

    fun proxyDisplayUrl(proxyUrl: String): String? = parseProxyUrl(proxyUrl)?.let {
        "${it.protocol.lowercase()}://${it.host}:${it.port}"
    }
}
