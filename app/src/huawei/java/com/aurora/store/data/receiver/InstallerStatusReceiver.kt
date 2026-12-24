/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import com.aurora.Constants.PACKAGE_NAME_APP_GALLERY
import com.huawei.appgallery.coreservice.api.ApiClient
import com.huawei.appgallery.coreservice.api.ApiCode
import com.huawei.appgallery.coreservice.api.IConnectionResult
import com.huawei.appgallery.coreservice.api.PendingCall
import com.huawei.appgallery.coreservice.internal.framework.ipc.transport.data.BaseIPCRequest
import com.huawei.appgallery.coreservice.internal.framework.ipc.transport.data.BaseIPCResponse
import com.huawei.appmarket.framework.coreservice.Status
import com.huawei.appmarket.service.externalservice.distribution.thirdsilentinstall.SilentInstallRequest
import com.huawei.appmarket.service.externalservice.distribution.thirdsilentinstall.SilentInstallResponse
import dagger.hilt.android.AndroidEntryPoint

private const val TAG = "InstallerStatusReceiver"

@AndroidEntryPoint
class InstallerStatusReceiver : BaseInstallerStatusReceiver() {

    private companion object {
        // Process-wide: every broadcast gets a new receiver, and the one that ends the install
        // must reach (and close) the client the prompting one connected
        @Volatile
        var apiClient: ApiClient? = null
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        super.onReceive(context, intent)
    }

    override fun doAppropriatePrompt(context: Context, intent: Intent, sessionId: Int) {
        if (isHuaweiSilentInstallSupported(context)) {
            Log.i(
                TAG,
                "Huawei silent install supported, proceeding with ApiClient connection"
            )
            connectApiClient(context, intent, sessionId)
        } else {
            promptUser(context, intent)
        }
    }

    override fun postStatus(status: Int, packageName: String, extra: String?, context: Context) {
        super.postStatus(status, packageName, extra, context)

        apiClient?.takeIf { it.isConnected }?.disconnect()
        apiClient = null
    }

    private fun connectApiClient(context: Context, intent: Intent, sessionId: Int) {
        // Check if the ApiClient is already initialized and connected
        if (apiClient?.isConnected == true) {
            Log.i(TAG, "ApiClient already connected, requesting silent install")
            requestSilentInstall(context, intent, sessionId)
            return
        }

        val client = ApiClient.Builder(context.applicationContext)
            .setHomeCountry("CN")
            .addConnectionCallbacks(object : ApiClient.ConnectionCallback {
                override fun onConnected() {
                    Log.i(TAG, "ApiClient connected")
                    requestSilentInstall(context, intent, sessionId)
                }

                override fun onConnectionSuspended(cause: Int) {
                    Log.w(TAG, "ApiClient connection suspended: $cause")
                }

                override fun onConnectionFailed(result: IConnectionResult?) {
                    Log.e(TAG, "ApiClient failed to connect with result: $result, prompting user")
                    promptUser(context, intent)
                }
            })
            .build()

        apiClient = client
        client.connect()
    }

    private fun requestSilentInstall(context: Context, intent: Intent, sessionId: Int) {
        val request = SilentInstallRequest().apply {
            setSessionId(sessionId)
        }

        val client = apiClient
        if (client != null && client.isConnected) {
            PendingCall<BaseIPCRequest, BaseIPCResponse>(client, request)
                .setCallback { handleIPCResponse(context, intent, it) }
        } else {
            Log.e(TAG, "ApiClient null or not connected")
            promptUser(context, intent)
        }
    }

    private fun handleIPCResponse(
        context: Context,
        intent: Intent,
        ipcResponse: Status<BaseIPCResponse>
    ) {
        val response = ipcResponse.response
        val statusCode = ipcResponse.statusCode

        when (response) {
            is SilentInstallResponse -> {
                Log.i(TAG, "IPC Response: ${ApiCode.getStatusCodeString(statusCode)}")

                if (statusCode != ApiCode.SUCCESS || response.result != ApiCode.SUCCESS) {
                    Log.e(TAG, "Silent install unavailable: $statusCode")
                    promptUser(context, intent)
                }
            }

            null -> {
                Log.e(TAG, "IPC response is null.")
                promptUser(context, intent)
            }

            else -> {
                Log.e(TAG, "Unexpected IPC response type: ${response.javaClass.name}")
                promptUser(context, intent)
            }
        }
    }

    private fun isHuaweiSilentInstallSupported(context: Context): Boolean = try {
        val applicationInfo: ApplicationInfo = context.packageManager.getApplicationInfo(
            PACKAGE_NAME_APP_GALLERY,
            PackageManager.GET_META_DATA
        )

        val supportFunction = applicationInfo.metaData.getInt("appgallery_support_function")
        Log.i(TAG, "Huawei silent install support function: $supportFunction")

        (supportFunction and (1 shl 5)) != 0
    } catch (_: Exception) {
        false
    }
}
