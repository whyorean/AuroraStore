/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.FragmentActivity
import com.aurora.extensions.getPackageName
import com.aurora.store.compose.navigation.NavigationToken.putScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.theme.AuroraTheme
import com.aurora.store.compose.ui.commons.DeepLinkConfirmDialog
import com.aurora.store.compose.ui.commons.DeepLinkTarget
import com.aurora.store.util.Preferences

/**
 * Translucent trampoline that gates every external way into a listing: [Intent.ACTION_VIEW]
 * market:// and play.google.com links, shared links ([Intent.ACTION_SEND]) and
 * [Intent.ACTION_SHOW_APP_INFO]. These are the vector ads exploit to launch Aurora into a listing
 * without intent, so a confirmation dialog is shown floating over the launching app before
 * forwarding to [ComposeActivity], which honours only screens this app asked for.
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
                DeepLinkConfirmDialog(
                    target = target.deepLinkTarget(),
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
        // Start ComposeActivity fresh so the parcel is honoured even when Aurora is already
        // running; without this a reused instance keeps its current screen
        val start = Intent(this, ComposeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        if (target == null) {
            startActivity(start)
        } else {
            val listing = Intent(this, ComposeActivity::class.java).putScreen(this, target)
            startActivities(arrayOf(start, listing))
        }
        finish()
    }

    /** Read from the phone only: nothing is asked of Google Play before the user agrees. */
    private fun Screen.deepLinkTarget(): DeepLinkTarget = when (this) {
        is Screen.AppDetails -> installedApp(packageName) ?: DeepLinkTarget(title = packageName)
        is Screen.DevProfile ->
            DeepLinkTarget(title = getString(R.string.confirm_deeplink_developer, developerId))
        is Screen.PublisherProfile ->
            DeepLinkTarget(title = getString(R.string.confirm_deeplink_developer, publisherId))
        is Screen.Search ->
            DeepLinkTarget(title = getString(R.string.confirm_deeplink_search, query))
        else -> DeepLinkTarget(title = "")
    }

    private fun installedApp(packageName: String): DeepLinkTarget? = runCatching {
        val info = packageManager.getApplicationInfo(packageName, 0)
        DeepLinkTarget(
            title = packageManager.getApplicationLabel(info).toString(),
            id = packageName,
            icon = packageManager.getApplicationIcon(info).toBitmap().asImageBitmap()
        )
    }.getOrNull()
}
