/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.aurora.extensions.getPackageName
import com.aurora.store.compose.navigation.NavigationToken.putScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.theme.AuroraTheme
import com.aurora.store.compose.ui.sheets.DeepLinkConfirmSheet
import com.aurora.store.util.Preferences

/**
 * Translucent trampoline that gates every external way into a listing: [Intent.ACTION_VIEW]
 * market:// and play.google.com links, shared links ([Intent.ACTION_SEND]) and
 * [Intent.ACTION_SHOW_APP_INFO]. These are the vector ads exploit to launch Aurora into a listing
 * without intent, so a Play Store-style confirmation sheet is shown floating over the launching
 * app before forwarding to [ComposeActivity], which honours only screens this app asked for.
 * When the user has opted out, or the intent doesn't resolve to a listing, it forwards
 * immediately without prompting.
 */
class DeepLinkConfirmActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val target = resolveDeepLink()
        val shouldConfirm = target != null &&
            Preferences.getBoolean(this, Preferences.PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK, true)

        if (!shouldConfirm) {
            forwardToAurora(target)
            return
        }

        val referrerLabel = resolveReferrerLabel()
        setContent {
            AuroraTheme {
                DeepLinkConfirmSheet(
                    targetLabel = target.deepLinkLabel(),
                    sourceLabel = referrerLabel,
                    onOpen = { forwardToAurora(target) },
                    onDismiss = { finish() }
                )
            }
        }
    }

    /**
     * Resolves the listing the incoming intent asks for, or null when it names none (see
     * [listingFor]). Anything unreadable in the intent counts as naming none.
     */
    private fun resolveDeepLink(): Screen? = runCatching {
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { data ->
                when (val keyword = data.lastPathSegment ?: data.host) {
                    "search" -> searchFor(data.getQueryParameter("q"))
                    else -> listingFor(keyword, data.getQueryParameter("id"))
                }
            }

            Intent.ACTION_SEND, Intent.ACTION_SHOW_APP_INFO ->
                listingFor("details", intent.getPackageName())

            else -> null
        }
    }.getOrNull()

    /**
     * Best-effort human-readable name of the app that fired the intent, derived from the activity
     * referrer. Resolves an android-app:// referrer to its app label, falling back to the raw host.
     * Returns null when no referrer is available.
     */
    private fun resolveReferrerLabel(): String? {
        // getReferrer() returns EXTRA_REFERRER first, which is whatever the caller wrote: drop it,
        // so the label names the package the system saw start this activity
        intent.removeExtra(Intent.EXTRA_REFERRER)
        intent.removeExtra(Intent.EXTRA_REFERRER_NAME)
        val ref = referrer ?: return null
        val pkg = if (ref.scheme == "android-app") ref.host else null
        if (pkg != null) {
            return runCatching {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(pkg, 0)
                ).toString()
            }.getOrDefault(pkg)
        }
        return ref.host ?: ref.toString()
    }

    private fun forwardToAurora(target: Screen?) {
        startActivity(
            Intent(this, ComposeActivity::class.java).apply {
                target?.let { putScreen(this@DeepLinkConfirmActivity, it) }
                // Start ComposeActivity fresh so the parcel is honoured even when Aurora is already
                // running; without this a reused instance keeps its current screen. Mirrors the
                // deep-link PendingIntents in NotificationUtil.
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    private fun Screen.deepLinkLabel(): String = when (this) {
        is Screen.AppDetails -> packageName
        is Screen.DevProfile -> developerId
        is Screen.PublisherProfile -> publisherId
        is Screen.Search -> getString(R.string.confirm_deeplink_search, query)
        else -> ""
    }
}
