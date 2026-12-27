/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.utils

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import org.lineageos.settings.charging.ChargingModeUtils
import org.lineageos.settings.kcal.KcalChannel
import org.lineageos.settings.kcal.KcalController

object OldSettings {

    private const val OLD_KCAL_PREFS = "kcal"
    private const val OLD_KCAL_ENABLED = "enabled"
    private const val OLD_KCAL_CHANNEL = "channel_"

    private const val OLD_TOUCH_POLLING = "SHAREDHTSR"
    private const val PREF_TOUCH_POLLING = "high_touch_polling"

    private const val OLD_CHARGING_LIMITER = "charging_limiter"

    private const val OLD_THERMAL_CONTROL = "thermal_control"
    private const val PREF_THERMAL_CONTROL = "thermal_control_v2"
    private const val OLD_THERMAL_GROUPS = 6

    @JvmStatic
    fun migrate(context: Context) {
        migrateKcal(context)
        migrateTouchPolling(context)
        migrateChargingSpeed(context)
        migrateThermalProfiles(context)
    }

    private fun migrateKcal(context: Context) {
        val old = context.getSharedPreferences(OLD_KCAL_PREFS, Context.MODE_PRIVATE)
        if (!old.contains(OLD_KCAL_ENABLED)) return
        // The channels had the same order and ranges.
        KcalController.save(
            context,
            KcalChannel.entries.associateWith {
                old.getInt("$OLD_KCAL_CHANNEL${it.ordinal}", it.default)
            },
        )
        KcalController.setSetOnBoot(context, old.getBoolean(OLD_KCAL_ENABLED, false))
        context.deleteSharedPreferences(OLD_KCAL_PREFS)
    }

    private fun migrateTouchPolling(context: Context) {
        val old = context.getSharedPreferences(OLD_TOUCH_POLLING, Context.MODE_PRIVATE)
        if (!old.contains(OLD_TOUCH_POLLING)) return
        val enabled = old.getInt(OLD_TOUCH_POLLING, 0) == 1
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putBoolean(PREF_TOUCH_POLLING, enabled)
        }
        context.deleteSharedPreferences(OLD_TOUCH_POLLING)
    }

    private fun migrateChargingSpeed(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.contains(OLD_CHARGING_LIMITER)) return
        val limited = prefs.getBoolean(OLD_CHARGING_LIMITER, true)
        prefs.edit {
            remove(OLD_CHARGING_LIMITER)
            if (!limited) putString(ChargingModeUtils.KEY_PROFILE, ChargingModeUtils.PROFILE_FAST)
        }
    }

    private fun migrateThermalProfiles(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val old = prefs.getString(OLD_THERMAL_CONTROL, null) ?: return
        val apps = old.split(":").map { it.substringAfter("=") }
        prefs.edit {
            remove(OLD_THERMAL_CONTROL)
            if (apps.size != OLD_THERMAL_GROUPS || prefs.contains(PREF_THERMAL_CONTROL)) return@edit
            val (benchmark, browser, camera, dialer, gaming) = apps
            // Streaming now means video calls, so its old apps go to the new video group.
            val streaming = apps.last()
            putString(
                PREF_THERMAL_CONTROL,
                listOf(
                    "benchmark" to benchmark,
                    "browser" to browser,
                    "camera" to camera,
                    "dialer" to dialer,
                    "gaming" to gaming,
                    "navigation" to "",
                    "streaming" to "",
                    "video" to streaming,
                    "default" to "",
                ).joinToString(":") { (group, packages) -> "thermal.$group=$packages" },
            )
        }
    }
}
