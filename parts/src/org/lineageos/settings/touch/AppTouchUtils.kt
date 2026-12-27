/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.touch

import android.content.Context
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.ForegroundAppWatcher

data class TouchTuning(
    val sensitivity: Int = TouchFeatureClient.SENSITIVITY_DEFAULT,
    val tolerance: Int = TouchFeatureClient.TOLERANCE_DEFAULT,
    val edgeFilter: Int = TouchFeatureClient.EDGE_FILTER_DEFAULT,
)

object AppTouchUtils {

    // "game mode,response,sensitivity,resistant" under the package name, as the old app saved it.
    // Response is the up threshold (called sensitivity here) and sensitivity is the tolerance.
    private val VALUE_REGEX = Regex("""\d+,\d+,\d+,\d+""")

    private var listening = false

    @Volatile
    var activeTuning: TouchTuning? = null
        private set

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context)

    private fun parse(value: String?): List<Int>? =
        value?.takeIf { VALUE_REGEX.matches(it) }?.split(",")?.map { it.toInt() }

    fun isEnabled(context: Context, packageName: String): Boolean =
        parse(prefs(context).getString(packageName, null))?.first() == 1

    fun getTuning(context: Context, packageName: String): TouchTuning {
        val values = parse(prefs(context).getString(packageName, null))
        if (values == null || values.all { it == 0 }) return TouchTuning()
        return TouchTuning(
            sensitivity = values[1].coerceIn(
                TouchFeatureClient.SENSITIVITY_MIN,
                TouchFeatureClient.SENSITIVITY_MAX,
            ),
            tolerance = values[2].coerceIn(
                TouchFeatureClient.TOLERANCE_MIN,
                TouchFeatureClient.TOLERANCE_MAX,
            ),
            edgeFilter = values[3].coerceIn(
                TouchFeatureClient.EDGE_FILTER_MIN,
                TouchFeatureClient.EDGE_FILTER_MAX,
            ),
        )
    }

    fun setTuning(context: Context, packageName: String, enabled: Boolean, tuning: TouchTuning) {
        val value = with(tuning) {
            "${if (enabled) 1 else 0},$sensitivity,$tolerance,$edgeFilter"
        }
        prefs(context).edit().putString(packageName, value).apply()
        if (enabled) startListening(context)
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) {
        if (prefs(context).all.values.any { parse(it as? String)?.first() == 1 }) {
            startListening(context)
        }
    }

    @Synchronized
    private fun startListening(context: Context) {
        if (listening || !TouchFeatureClient.isAvailable) return
        listening = true
        val appContext = context.applicationContext
        ForegroundAppWatcher.addListener { onAppChanged(appContext, it) }
    }

    private fun onAppChanged(context: Context, packageName: String) {
        val previous = activeTuning
        activeTuning = if (isEnabled(context, packageName)) {
            getTuning(context, packageName)
        } else {
            null
        }
        if (activeTuning != previous) TouchFeatureUtils.applyAll(context)
    }
}
