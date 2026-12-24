/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import android.content.SharedPreferences
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.isTAndAbove
import com.aurora.store.R
import com.aurora.store.compose.composable.ConsentHost
import com.aurora.store.compose.composition.LocalAppMarkers
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.LocalNetworkStatus
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.composition.rememberMessenger
import com.aurora.store.compose.navigation.NavDisplay
import com.aurora.store.compose.navigation.NavigationToken.trustedScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.theme.AuroraTheme
import com.aurora.store.compose.ui.lock.AppLockScreen
import com.aurora.store.data.AppLockManager
import com.aurora.store.data.model.AppMarkers
import com.aurora.store.data.model.NetworkStatus
import com.aurora.store.data.providers.AppMarkersProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.data.providers.NetworkProvider
import com.aurora.store.data.providers.withOfflineGrace
import com.aurora.store.data.receiver.MigrationReceiver
import com.aurora.store.data.windowPrivacy
import com.aurora.store.util.AppLockAuthenticator
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_ENABLED
import com.aurora.store.util.save
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ComposeActivity : FragmentActivity() {

    @Inject lateinit var networkProvider: NetworkProvider

    @Inject lateinit var appMarkersProvider: AppMarkersProvider

    @Inject lateinit var appLockManager: AppLockManager

    @Inject lateinit var tokenProvider: GoogleAccountTokenProvider

    private var isLocked = false

    // Held here: SharedPreferences keeps its listeners only weakly
    private val appLockPreferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == PREFERENCE_APP_LOCK_ENABLED) applyWindowPrivacy()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        MigrationReceiver.runMigrationsIfRequired(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        intent.setExtrasClassLoader(Screen::class.java.classLoader)

        val startDestination = resolveStartDestination()

        Preferences.getPrefs(this)
            .registerOnSharedPreferenceChangeListener(appLockPreferenceListener)

        setContent {
            val statusFlow = remember { networkProvider.status.withOfflineGrace() }
            val networkStatus by statusFlow.collectAsStateWithLifecycle(
                initialValue = NetworkStatus.AVAILABLE
            )
            val appMarkers by appMarkersProvider.markers.collectAsStateWithLifecycle(
                initialValue = AppMarkers()
            )
            AuroraTheme {
                var lockState by remember {
                    mutableStateOf(
                        if (appLockManager.shouldLock(this@ComposeActivity)) {
                            LockState.AUTHENTICATING
                        } else {
                            LockState.UNLOCKED
                        }
                    )
                }

                var canAuthenticate by remember {
                    mutableStateOf(AppLockAuthenticator.canAuthenticate(this@ComposeActivity))
                }

                // Keep FLAG_SECURE on until unlocked; auto-prompt while authenticating
                LaunchedEffect(lockState) {
                    isLocked = lockState != LockState.UNLOCKED
                    applyWindowPrivacy()
                    if (lockState == LockState.AUTHENTICATING) {
                        promptUnlock(
                            onSuccess = { lockState = LockState.UNLOCKED },
                            onError = { lockState = LockState.LOCKED }
                        )
                    }
                }

                // Re-lock when returning from the background past the grace timeout
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            // A rotation or theme change stops the activity too, but the app
                            // never left the screen: with "lock immediately" it would re-prompt
                            Lifecycle.Event.ON_STOP ->
                                if (!isChangingConfigurations) appLockManager.onBackgrounded()

                            Lifecycle.Event.ON_START -> {
                                canAuthenticate =
                                    AppLockAuthenticator.canAuthenticate(this@ComposeActivity)
                                if (lockState == LockState.UNLOCKED &&
                                    appLockManager.shouldLock(this@ComposeActivity)
                                ) {
                                    lockState = LockState.AUTHENTICATING
                                }
                            }

                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Outside the content below, which leaves composition while locked: a consent
                // screen open meanwhile still has somewhere to send its result
                ConsentHost(tokenProvider.consent, enabled = lockState == LockState.UNLOCKED)

                // The content leaves composition while locked, so nothing renders or reads out
                // behind the lock; this keeps its saved state, the back stack included, for when
                // it comes back
                val contentState = rememberSaveableStateHolder()
                val messenger = rememberMessenger()

                when (lockState) {
                    LockState.UNLOCKED -> CompositionLocalProvider(
                        LocalNetworkStatus provides networkStatus,
                        LocalAppMarkers provides appMarkers,
                        LocalMessenger provides messenger
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            contentState.SaveableStateProvider(CONTENT_STATE_KEY) {
                                NavDisplay(startDestination = startDestination)
                            }
                            MessengerHost(modifier = Modifier.align(Alignment.BottomCenter))
                        }
                    }

                    // Plain surface behind the prompt so dismissing it doesn't flash the lock card
                    LockState.AUTHENTICATING -> Surface(modifier = Modifier.fillMaxSize()) {}

                    LockState.LOCKED -> AppLockScreen(
                        canAuthenticate = canAuthenticate,
                        onUnlock = { lockState = LockState.AUTHENTICATING },
                        onTurnOff = {
                            // Only offered without a screen lock, when anyone holding the phone
                            // could set one up and pass the prompt anyway
                            save(PREFERENCE_APP_LOCK_ENABLED, false)
                            appLockManager.markUnlocked()
                            lockState = LockState.UNLOCKED
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        Preferences.getPrefs(this)
            .unregisterOnSharedPreferenceChangeListener(appLockPreferenceListener)
        super.onDestroy()
    }

    private fun applyWindowPrivacy() {
        val privacy = windowPrivacy(
            lockEnabled = Preferences.getBoolean(this, PREFERENCE_APP_LOCK_ENABLED, false),
            locked = isLocked,
            canHideRecentsOnly = isTAndAbove
        )
        if (privacy.secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (isTAndAbove) setRecentsScreenshotEnabled(privacy.recentsScreenshot)
    }

    private fun promptUnlock(onSuccess: () -> Unit, onError: () -> Unit) {
        AppLockAuthenticator.authenticate(
            activity = this,
            title = getString(R.string.app_lock_prompt_title),
            subtitle = getString(R.string.app_lock_prompt_subtitle),
            onSuccess = {
                appLockManager.markUnlocked()
                onSuccess()
            },
            onError = { onError() }
        )
    }

    /**
     * The screen Aurora itself asked for, else the usual start. Anything else in the intent is
     * ignored: this activity is exported, and honouring it would skip the link confirmation.
     */
    private fun resolveStartDestination(): Screen = intent.trustedScreen(this) ?: defaultStart()

    private fun defaultStart(): Screen = when {
        !Preferences.getBoolean(this, Preferences.PREFERENCE_INTRO) -> Screen.Onboarding
        else -> Screen.Splash()
    }

    private enum class LockState { AUTHENTICATING, LOCKED, UNLOCKED }

    private companion object {
        const val CONTENT_STATE_KEY = "content"
    }
}
