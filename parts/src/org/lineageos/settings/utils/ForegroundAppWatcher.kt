/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.utils

import android.app.ActivityTaskManager
import android.app.TaskStackListener
import android.os.RemoteException
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object ForegroundAppWatcher {

    private const val TAG = "ForegroundAppWatcher"

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    private val listeners = mutableListOf<(String) -> Unit>()
    private var currentApp = ""

    private val taskStackListener = object : TaskStackListener() {
        override fun onTaskStackChanged() = executor.execute { update() }
    }

    fun addListener(listener: (String) -> Unit) = executor.execute {
        if (listeners.isEmpty()) {
            try {
                ActivityTaskManager.getService().registerTaskStackListener(taskStackListener)
            } catch (e: RemoteException) {
                Log.e(TAG, "Failed to watch the app in front", e)
            }
        }
        listeners += listener
        update()
        listener(currentApp)
    }

    private fun update() {
        val packageName = try {
            ActivityTaskManager.getService().focusedRootTaskInfo?.topActivity?.packageName
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to get the app in front", e)
            null
        } ?: return
        if (packageName == currentApp) return
        currentApp = packageName
        listeners.forEach { it(packageName) }
    }
}
