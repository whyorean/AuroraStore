/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.accounts

import android.content.Intent
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.model.AuthState
import com.aurora.store.util.AC2DMUtil
import com.aurora.store.util.Preferences
import com.aurora.store.viewmodel.auth.AuthViewModel
import java.net.URI
import java.util.Locale

private const val TAG = "GoogleLoginScreen"
private const val EMBEDDED_SETUP_URL = "https://accounts.google.com/EmbeddedSetup"
private const val AUTH_TOKEN = "oauth_token"

// Google's EmbeddedSetup post-login page renders the account as e.g.
// <div data-profile-identifier data-email="user@gmail.com">...</div>;
// the legacy id="profileIdentifier" selector no longer matches.
private const val JS_PROFILE_EMAIL = """
    (function() {
        var el = document.querySelector('[data-profile-identifier][data-email]');
        return el ? el.getAttribute('data-email') : null;
    })();
"""

// google.com and its country domains (google.de, google.co.uk, google.com.br), and youtube.com,
// which Google's sign-in redirects through to set its cookies there too
private val GOOGLE_HOST = Regex(
    """^(?:[a-z0-9-]+\.)*(?:google\.(?:com|[a-z]{2}|co\.[a-z]{2}|com\.[a-z]{2})|youtube\.com)$"""
)

internal fun isGoogleSignInUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase(Locale.ROOT) ?: return false
    return GOOGLE_HOST.matches(host)
}

internal enum class LoginNavigation { STAY, BROWSER, BLOCK }

/**
 * The login WebView holds the Google session and runs JavaScript: off-Google pages open
 * in the browser, other schemes nowhere. Redirects too, as Google has open redirectors.
 */
internal fun loginNavigation(url: String): LoginNavigation {
    val scheme = runCatching { URI(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
    return when {
        isGoogleSignInUrl(url) -> LoginNavigation.STAY
        scheme == "https" || scheme == "http" -> LoginNavigation.BROWSER
        else -> LoginNavigation.BLOCK
    }
}

/**
 * The Google session's cookies, DOM storage and page cache would otherwise stay on disk,
 * through a logout too; none of it is needed once the token is taken.
 */
private fun clearSignInData(webView: WebView) {
    webView.clearCache(true)
    webView.clearFormData()
    webView.clearHistory()
    CookieManager.getInstance().apply {
        removeAllCookies(null)
        flush()
    }
    WebStorage.getInstance().deleteAllData()
}

@Composable
fun GoogleLoginScreen(
    onNavigateTo: (Destination) -> Unit,
    onClose: () -> Unit,
    addAccount: Boolean = false,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    var progress by remember { mutableFloatStateOf(0f) }
    var isIndeterminate by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }

    // CookieManager throws without a WebView implementation (some TVs, Android Go builds)
    val hasWebView = remember { runCatching { CookieManager.getInstance() }.isSuccess }

    LaunchedEffect(Unit) {
        AuroraApp.events.authEvent.collect { event ->
            if (event is AuthEvent.GoogleLogin) {
                if (event.success) {
                    if (addAccount) {
                        viewModel.addGoogleAuthData(event.email, event.token)
                    } else {
                        viewModel.buildGoogleAuthData(
                            event.email,
                            event.token,
                            TokenType.AAS
                        )
                    }
                } else {
                    Toast.makeText(
                        context,
                        event.error ?: resources.getString(R.string.toast_aas_token_failed),
                        Toast.LENGTH_LONG
                    ).show()
                    if (addAccount) onClose() else onNavigateTo(Destination.Splash())
                }
            }
        }
    }

    // In add-account mode the default session is left untouched, so don't let the authState
    // effect bounce to Main. Navigate back to the account screen once the add completes.
    if (addAccount) {
        LaunchedEffect(Unit) {
            viewModel.accountAdded.collect { error ->
                if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                onClose()
            }
        }
    } else {
        LaunchedEffect(authState) {
            when (authState) {
                AuthState.SignedIn, AuthState.Valid -> onNavigateTo(
                    Destination.Main(
                        Preferences.getInteger(context, Preferences.PREFERENCE_DEFAULT_SELECTED_TAB)
                    )
                )
                is AuthState.Failed -> onNavigateTo(Destination.Splash())
                else -> Unit
            }
        }
    }

    if (!hasWebView) {
        LaunchedEffect(Unit) {
            Toast.makeText(context, R.string.webview_unavailable, Toast.LENGTH_LONG).show()
            if (addAccount) onClose() else onNavigateTo(Destination.Splash())
        }
        return
    }

    // The WebView can't use the app's proxy (that takes androidx.webkit's ProxyController), so
    // Google would see the user's own IP address: say so before the page loads
    val usesProxy = remember {
        Preferences.getString(context, Preferences.PREFERENCE_PROXY_INFO)
            .let { it.isNotBlank() && it != "{}" }
    }
    var proxyWarningAccepted by rememberSaveable { mutableStateOf(false) }
    // Taken outside the dialog, which has a dispatcher of its own
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    if (usesProxy && !proxyWarningAccepted) {
        // Back, not a push of the previous screen: a push would leave this screen, and its saved
        // state, under it for the next sign-in to pick up
        val leave = {
            if (backDispatcher != null) {
                backDispatcher.onBackPressed()
            } else {
                if (addAccount) onClose() else onNavigateTo(Destination.Splash())
            }
        }
        AuroraAlertDialog(
            onDismissRequest = leave,
            title = { Text(stringResource(R.string.login_proxy_warning_title)) },
            text = { Text(stringResource(R.string.login_proxy_warning)) },
            confirmButton = {
                AuroraTextButton(onClick = { proxyWarningAccepted = true }) {
                    Text(stringResource(R.string.action_continue))
                }
            },
            dismissButton = {
                AuroraTextButton(onClick = leave) { Text(stringResource(R.string.action_cancel)) }
            }
        )
        return
    }

    BackHandler(enabled = canGoBack) { webView?.goBack() }

    Scaffold(
        topBar = { TopAppBar(title = stringResource(R.string.account_add_google)) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .imePadding()
        ) {
            if (isLoading || signingIn) {
                if (isIndeterminate || signingIn) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (signingIn) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = dimensionResource(R.dimen.margin_page),
                            vertical = dimensionResource(R.dimen.spacing_medium)
                        )
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    text = stringResource(R.string.google_login_signing_in),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (loadFailed) {
                Placeholder(
                    painter = painterResource(R.drawable.ic_cloud_off),
                    message = stringResource(R.string.google_login_load_failed),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = {
                        loadFailed = false
                        webView?.reload()
                    }
                )
            }
            AndroidView(
                // Kept while the error shows, so Retry reloads the same page
                modifier = if (loadFailed) Modifier.size(0.dp) else Modifier.fillMaxSize(),
                factory = { ctx ->
                    val cookieManager = CookieManager.getInstance()
                    // onPageFinished runs again for every later page while the token cookie is set
                    var isTokenTaken = false
                    WebView(ctx).apply {
                        webView = this
                        cookieManager.removeAllCookies(null)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                if (newProgress != 0) {
                                    isIndeterminate = false
                                    progress = newProgress / 100f
                                    isLoading = newProgress < 100
                                } else {
                                    isIndeterminate = true
                                    isLoading = true
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                if (!request.isForMainFrame) return false
                                return when (loginNavigation(request.url.toString())) {
                                    LoginNavigation.STAY -> false
                                    LoginNavigation.BROWSER -> {
                                        runCatching {
                                            view.context.startActivity(
                                                Intent(Intent.ACTION_VIEW, request.url)
                                            )
                                        }.onFailure { Log.w(TAG, "No browser for a link", it) }
                                        true
                                    }
                                    LoginNavigation.BLOCK -> true
                                }
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView,
                                url: String?,
                                isReload: Boolean
                            ) {
                                canGoBack = view.canGoBack()
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) loadFailed = true
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                // Only Google's: any other site can set a cookie of that name
                                if (isTokenTaken || !isGoogleSignInUrl(url)) return
                                val cookies = CookieManager.getInstance().getCookie(url) ?: return
                                val cookieMap = AC2DMUtil.parseCookieString(cookies)
                                val oauthToken = cookieMap[AUTH_TOKEN] ?: return
                                isTokenTaken = true
                                signingIn = true
                                view.evaluateJavascript(JS_PROFILE_EMAIL) { result ->
                                    val email = result.trim('"')
                                    viewModel.buildAuthData(view.context, email, oauthToken)
                                }
                            }
                        }

                        settings.apply {
                            allowContentAccess = false
                            allowFileAccess = false
                            domStorageEnabled = true
                            javaScriptEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                safeBrowsingEnabled = true
                            }
                        }

                        loadUrl(EMBEDDED_SETUP_URL)
                    }
                },
                onRelease = { view ->
                    webView = null
                    view.stopLoading()
                    clearSignInData(view)
                    view.destroy()
                }
            )
        }
    }
}
