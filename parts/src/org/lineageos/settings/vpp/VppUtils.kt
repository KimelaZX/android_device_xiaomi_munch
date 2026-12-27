/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.vpp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemProperties
import android.util.Log
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import org.lineageos.settings.utils.ForegroundAppWatcher

object VppUtils {

    private const val TAG = "VppUtils"

    private const val PREF_S2H_ENABLE = "screen_enhance_engine_s2h_enable"
    private const val PREF_MEMC_ENABLE = "screen_enhance_engine_memc_enable"
    private const val PREF_VIDEO_APPS = "vpp_video_apps"

    private const val PROP_VIDEO_VPP = "debug.media.video.vpp"
    private const val PROP_VIDEO_FRC = "debug.media.video.frc"
    private const val PROP_VPP_ENABLE = "debug.media.vpp.enable"

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var started = false

    // Only used on the executor
    private var currentApp = ""
    private var screenOn = true
    private var applied: Pair<Boolean, Boolean>? = null

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context)

    fun isS2hEnabled(context: Context): Boolean = prefs(context).getBoolean(PREF_S2H_ENABLE, false)

    fun setS2hEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(PREF_S2H_ENABLE, enabled) }
        onSettingsChanged(context)
    }

    fun isMemcEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_MEMC_ENABLE, false)

    fun setMemcEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(PREF_MEMC_ENABLE, enabled) }
        onSettingsChanged(context)
    }

    fun getVideoApps(context: Context): Set<String> =
        prefs(context).getStringSet(PREF_VIDEO_APPS, null).orEmpty().toSet()

    fun setVideoApp(context: Context, packageName: String, enabled: Boolean) {
        val apps = getVideoApps(context)
        prefs(context).edit {
            putStringSet(PREF_VIDEO_APPS, if (enabled) apps + packageName else apps - packageName)
        }
        onSettingsChanged(context)
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) = onSettingsChanged(context)

    private fun onSettingsChanged(context: Context) {
        val inUse = (isS2hEnabled(context) || isMemcEnabled(context)) &&
            getVideoApps(context).isNotEmpty()
        if (inUse) start(context.applicationContext)
        update(context.applicationContext) {}
    }

    @Synchronized
    private fun start(context: Context) {
        if (started) return
        started = true
        context.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) =
                    update(context) { screenOn = intent.action == Intent.ACTION_SCREEN_ON }
            },
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            Context.RECEIVER_NOT_EXPORTED,
        )
        ForegroundAppWatcher.addListener { update(context) { currentApp = it } }
    }

    private fun update(context: Context, change: () -> Unit) = executor.execute {
        change()
        val active = screenOn && currentApp in getVideoApps(context)
        apply(active && isS2hEnabled(context), active && isMemcEnabled(context))
    }

    private fun apply(s2h: Boolean, memc: Boolean) {
        if (applied == s2h to memc) return
        try {
            SystemProperties.set(PROP_VIDEO_VPP, s2h.toString())
            SystemProperties.set(PROP_VIDEO_FRC, memc.toString())
            SystemProperties.set(PROP_VPP_ENABLE, (s2h || memc).toString())
            applied = s2h to memc
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to set the video properties", e)
        }
    }
}
