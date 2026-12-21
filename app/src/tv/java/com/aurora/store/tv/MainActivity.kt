/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.compose.composable.ConsentHost
import com.aurora.store.compose.composition.LocalAppMarkers
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.LocalNetworkStatus
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.composition.rememberMessenger
import com.aurora.store.compose.navigation.NavigationToken.trustedScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.data.model.AppMarkers
import com.aurora.store.data.model.NetworkStatus
import com.aurora.store.data.providers.AppMarkersProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.data.providers.NetworkProvider
import com.aurora.store.data.providers.withOfflineGrace
import com.aurora.store.data.receiver.MigrationReceiver
import com.aurora.store.tv.navigation.Navigation
import com.aurora.store.tv.navigation.resolveStartDestination
import com.aurora.store.tv.theme.Theme
import com.aurora.store.util.Preferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var networkProvider: NetworkProvider

    @Inject lateinit var appMarkersProvider: AppMarkersProvider

    @Inject lateinit var tokenProvider: GoogleAccountTokenProvider

    override fun onCreate(savedInstanceState: Bundle?) {
        MigrationReceiver.runMigrationsIfRequired(this)
        super.onCreate(savedInstanceState)
        intent.setExtrasClassLoader(Screen::class.java.classLoader)
        val startDestination = resolveStartDestination(
            introCompleted = Preferences.getBoolean(this, Preferences.PREFERENCE_INTRO),
            trusted = intent.trustedScreen(this)
        )

        setContent {
            val statusFlow = remember { networkProvider.status.withOfflineGrace() }
            val networkStatus by statusFlow.collectAsStateWithLifecycle(
                initialValue = NetworkStatus.AVAILABLE
            )
            val appMarkers by appMarkersProvider.markers.collectAsStateWithLifecycle(
                initialValue = AppMarkers()
            )
            val messenger = rememberMessenger()
            Theme {
                ConsentHost(tokenProvider.consent, enabled = true)
                CompositionLocalProvider(
                    LocalNetworkStatus provides networkStatus,
                    LocalAppMarkers provides appMarkers,
                    LocalMessenger provides messenger
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Navigation(startDestination = startDestination)
                        MessengerHost(modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }
}
