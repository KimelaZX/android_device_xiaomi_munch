/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.content.Context
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.SurfaceFlingerUtils

object SaturationUtils {

    private const val PREF_SATURATION = "saturation"

    const val MIN = 0
    const val MAX = 200
    const val DEFAULT = 100

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context)

    fun get(context: Context): Int = prefs(context).getInt(PREF_SATURATION, DEFAULT)

    fun set(context: Context, saturation: Int) {
        prefs(context).edit().putInt(PREF_SATURATION, saturation).apply()
        apply(saturation)
    }

    private fun apply(saturation: Int) {
        // A factor of exactly 1.0 turns the color matrix of SurfaceFlinger off.
        SurfaceFlingerUtils.setSaturation(if (saturation == DEFAULT) 1.001f else saturation / 100f)
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) {
        val saturation = get(context)
        if (saturation != DEFAULT) apply(saturation)
    }
}
