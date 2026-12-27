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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import org.lineageos.settings.utils.FileUtils

object TouchFeatureUtils {

    private const val PREF_TOUCH_POLLING = "high_touch_polling"
    private const val PREF_GAME_MODE = "touch_feature_game_mode"
    private const val PREF_SENSITIVITY = "touch_feature_sensitivity"
    private const val PREF_TOLERANCE = "touch_feature_tolerance"
    private const val PREF_EDGE_FILTER = "touch_feature_edge_filter"

    @Volatile
    private var screenReceiverRegistered = false

    private fun prefs(context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context)

    fun isGameModeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_GAME_MODE, false)

    fun getSensitivity(context: Context): Int =
        prefs(context).getInt(PREF_SENSITIVITY, TouchFeatureClient.SENSITIVITY_DEFAULT)
            .coerceIn(TouchFeatureClient.SENSITIVITY_MIN, TouchFeatureClient.SENSITIVITY_MAX)

    fun getTolerance(context: Context): Int =
        prefs(context).getInt(PREF_TOLERANCE, TouchFeatureClient.TOLERANCE_DEFAULT)
            .coerceIn(TouchFeatureClient.TOLERANCE_MIN, TouchFeatureClient.TOLERANCE_MAX)

    fun getEdgeFilter(context: Context): Int =
        prefs(context).getInt(PREF_EDGE_FILTER, TouchFeatureClient.EDGE_FILTER_DEFAULT)
            .coerceIn(TouchFeatureClient.EDGE_FILTER_MIN, TouchFeatureClient.EDGE_FILTER_MAX)

    fun setGameModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_GAME_MODE, enabled).apply()
        applyAll(context)
    }

    fun setSensitivity(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.SENSITIVITY_MIN,
            TouchFeatureClient.SENSITIVITY_MAX,
        )
        prefs(context).edit().putInt(PREF_SENSITIVITY, clamped).apply()
        if (isGameModeEnabled(context)) {
            TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_UP_THRESHOLD, clamped)
        }
    }

    fun setTolerance(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.TOLERANCE_MIN,
            TouchFeatureClient.TOLERANCE_MAX,
        )
        prefs(context).edit().putInt(PREF_TOLERANCE, clamped).apply()
        if (isGameModeEnabled(context)) {
            TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_TOLERANCE, clamped)
        }
    }

    fun setEdgeFilter(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.EDGE_FILTER_MIN,
            TouchFeatureClient.EDGE_FILTER_MAX,
        )
        prefs(context).edit().putInt(PREF_EDGE_FILTER, clamped).apply()
        if (isGameModeEnabled(context)) {
            TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_EDGE_FILTER, clamped)
        }
    }

    fun resetDefaults(context: Context) {
        prefs(context).edit()
            .putInt(PREF_SENSITIVITY, TouchFeatureClient.SENSITIVITY_DEFAULT)
            .putInt(PREF_TOLERANCE, TouchFeatureClient.TOLERANCE_DEFAULT)
            .putInt(PREF_EDGE_FILTER, TouchFeatureClient.EDGE_FILTER_DEFAULT)
            .apply()
        if (isGameModeEnabled(context)) {
            applyTuningValues(getGlobalTuning(context))
        }
    }

    fun applyAll(context: Context) {
        if (!TouchFeatureClient.isAvailable) return
        val appTuning = AppTouchUtils.activeTuning
        when {
            appTuning != null -> applyGameMode(context, appTuning)
            isGameModeEnabled(context) -> applyGameMode(context, getGlobalTuning(context))
            else -> TouchFeatureClient.resetMode(TouchFeatureClient.MODE_GAME_MODE)
        }
    }

    private fun getGlobalTuning(context: Context) = TouchTuning(
        sensitivity = getSensitivity(context),
        tolerance = getTolerance(context),
        edgeFilter = getEdgeFilter(context),
    )

    private fun applyGameMode(context: Context, tuning: TouchTuning) {
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_GAME_MODE, 1)
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_ACTIVE, 1)
        applyTuningValues(tuning)
        registerScreenOnReceiver(context)
    }

    @Synchronized
    private fun registerScreenOnReceiver(context: Context) {
        if (screenReceiverRegistered) return
        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (Intent.ACTION_SCREEN_ON == intent.action && isInUse(appContext)) {
                    applyAll(appContext)
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    private fun applyTuningValues(tuning: TouchTuning) {
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_UP_THRESHOLD, tuning.sensitivity)
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_TOLERANCE, tuning.tolerance)
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_EDGE_FILTER, tuning.edgeFilter)
    }

    private fun isInUse(context: Context): Boolean =
        AppTouchUtils.activeTuning != null || isGameModeEnabled(context)

    private fun touchPollingNode(context: Context): String =
        context.getString(R.string.config_touchPollingSysNode)

    fun isTouchPollingSupported(context: Context): Boolean =
        FileUtils.isFileWritable(touchPollingNode(context))

    fun isTouchPollingEnabled(context: Context): Boolean =
        FileUtils.readOneLine(touchPollingNode(context))?.trim() == "1"

    fun setTouchPolling(context: Context, enabled: Boolean): Boolean {
        if (!FileUtils.writeLine(touchPollingNode(context), if (enabled) "1" else "0")) return false
        prefs(context).edit().putBoolean(PREF_TOUCH_POLLING, enabled).apply()
        if (isInUse(context)) applyAll(context)
        return true
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) {
        if (isGameModeEnabled(context)) {
            applyAll(context)
        }
        AppTouchUtils.restoreOnBoot(context)
    }
}
