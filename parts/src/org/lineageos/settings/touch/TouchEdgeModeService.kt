/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.touch

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Display

/**
 * The panel ignores touches along the edges that the hands hold, which differ in landscape.
 * MODE_ORIENTATION takes the values of Surface.ROTATION_*.
 */
class TouchEdgeModeService : Service() {

    private var displayManager: DisplayManager? = null
    private var lastOrientation = -1
    private var screenReceiverRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                updateOrientation(force = false)
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (Intent.ACTION_SCREEN_ON == intent.action) {
                updateOrientation(force = true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!TouchFeatureClient.isAvailable) {
            Log.w(TAG, "ITouchFeature is not available, stopping service")
            stopSelf()
            return
        }

        displayManager = getSystemService(DisplayManager::class.java)
        displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true

        updateOrientation(force = true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        displayManager?.unregisterDisplayListener(displayListener)
        if (screenReceiverRegistered) {
            unregisterReceiver(screenReceiver)
            screenReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun updateOrientation(force: Boolean) {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val orientation = display.rotation
        if (!force && orientation == lastOrientation) return
        if (TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_ORIENTATION, orientation)) {
            lastOrientation = orientation
        }
    }

    companion object {
        private const val TAG = "TouchEdgeModeService"
        @JvmStatic
        fun startService(context: Context) {
            if (TouchFeatureClient.isAvailable) {
                context.startService(Intent(context, TouchEdgeModeService::class.java))
            }
        }
    }
}
