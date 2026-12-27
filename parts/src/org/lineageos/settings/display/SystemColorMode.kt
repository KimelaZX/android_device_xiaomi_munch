/*
 * Copyright (C) 2023 Paranoid Android
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.display.AmbientDisplayConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import org.lineageos.settings.display.DisplayFeatureClient.ColorProfile
import org.lineageos.settings.utils.FileUtils

/** The panel calibration of munch needs the system color mode set by the DisplayFeature HAL. */
object SystemColorMode {

    private const val TAG = "SystemColorMode"

    private const val DISP_PARAM_NODE = "/sys/class/drm/card0-DSI-1/disp_param"
    private const val DISP_PARAM_GIR_OFF = "0xf0000000"

    private const val SETTING_COLOR_ADJUSTMENT = "display_color_adjustment"
    private const val NEUTRAL_COLOR_ADJUSTMENT = "1.0 1.0 1.0"

    private const val FEATURE_VIVID = 0
    private const val FEATURE_SATURATED = 1
    private const val FEATURE_STANDARD = 2
    private const val FEATURE_EXPERT = DisplayFeatureClient.EXPERT_MODE

    private const val MESSAGE_COLOR_MODE = 39

    // Values of Settings.System.DISPLAY_COLOR_MODE
    private const val MODE_SATURATED = 256
    private const val MODE_ORIGINAL = 257
    private const val MODE_VIVID = 258
    private const val MODE_EXPERT_NATIVE = 266
    private const val MODE_EXPERT_SRGB = 267
    private const val MODE_EXPERT_P3 = 268
    private const val MODE_EXPERT_WCG_SRGB = 269

    private data class Feature(val mode: Int, val value: Int, val cookie: Int)

    private val COLOR_MODES = mapOf(
        MODE_VIVID to Feature(FEATURE_VIVID, 2, 255),
        MODE_SATURATED to Feature(FEATURE_SATURATED, 2, 255),
        MODE_ORIGINAL to Feature(FEATURE_STANDARD, 2, 255),
        MODE_EXPERT_NATIVE to Feature(FEATURE_EXPERT, 0, 0),
        MODE_EXPERT_WCG_SRGB to Feature(FEATURE_EXPERT, 1, 0),
        MODE_EXPERT_P3 to Feature(FEATURE_EXPERT, 2, 0),
        MODE_EXPERT_SRGB to Feature(FEATURE_EXPERT, 3, 0),
    )

    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var isDozing = false
    private var lastColorMode = -1

    private fun isExpert(colorMode: Int) = COLOR_MODES[colorMode]?.mode == FEATURE_EXPERT

    private fun isInUse(context: Context) =
        DisplayColorUtils.getProfile(context) == ColorProfile.DEFAULT

    fun start(context: Context) {
        if (started || !DisplayFeatureClient.isAvailable) return
        started = true
        val appContext = context.applicationContext

        appContext.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.DISPLAY_COLOR_MODE),
            false,
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = apply(appContext)
            },
            UserHandle.USER_ALL,
        )
        appContext.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) =
                    onScreenStateChanged(appContext, intent.action == Intent.ACTION_SCREEN_ON)
            },
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            Context.RECEIVER_NOT_EXPORTED,
        )

        clearColorAdjustment(appContext)
        apply(appContext)
    }

    /** The white point that older versions saved there would add to the one of the panel. */
    private fun clearColorAdjustment(context: Context) {
        val adjustment = Settings.System.getStringForUser(
            context.contentResolver,
            SETTING_COLOR_ADJUSTMENT,
            UserHandle.USER_CURRENT,
        )
        if (!adjustment.isNullOrEmpty() && adjustment != NEUTRAL_COLOR_ADJUSTMENT) {
            Settings.System.putStringForUser(
                context.contentResolver,
                SETTING_COLOR_ADJUSTMENT,
                NEUTRAL_COLOR_ADJUSTMENT,
                UserHandle.USER_CURRENT,
            )
        }
    }

    private fun onScreenStateChanged(context: Context, screenOn: Boolean) {
        handler.removeCallbacksAndMessages(null)
        if (screenOn) {
            if (!isDozing) return
            isDozing = false
            handler.postDelayed({ apply(context) }, 100L)
        } else {
            isDozing = isInUse(context) &&
                DisplayColorUtils.isAodStandardEnabled(context) &&
                AmbientDisplayConfiguration(context).alwaysOnEnabled(UserHandle.USER_CURRENT)
            if (isDozing) {
                setFeature(COLOR_MODES.getValue(MODE_VIVID))
                lastColorMode = -1
            }
        }
    }

    fun apply(context: Context) {
        if (!started || isDozing || !isInUse(context)) return
        val colorMode = Settings.System.getIntForUser(
            context.contentResolver,
            Settings.System.DISPLAY_COLOR_MODE,
            SystemProperties.getInt("persist.sys.sf.native_mode", MODE_VIVID),
            UserHandle.USER_CURRENT,
        )
        val feature = COLOR_MODES[colorMode]
        if (feature == null) {
            Log.w(TAG, "Color mode $colorMode is not known")
            return
        }

        if (lastColorMode != colorMode) leave(lastColorMode, isExpert(colorMode))
        if (colorMode == MODE_ORIGINAL && !isExpert(lastColorMode)) {
            // Sets the D65 white point
            DisplayFeatureClient.setFeature(FEATURE_EXPERT, 1, 0)
        }
        setFeature(feature)
        if (colorMode == MODE_EXPERT_NATIVE) {
            turnGirOff()
            handler.postDelayed({ turnGirOff() }, 50L)
        }
        if (colorMode == MODE_ORIGINAL || colorMode == MODE_EXPERT_WCG_SRGB) {
            DisplayFeatureClient.sendMessage(MESSAGE_COLOR_MODE, colorMode)
        }
        lastColorMode = colorMode
    }

    fun release(profile: ColorProfile) {
        leave(lastColorMode, profile.isExpert)
        lastColorMode = -1
    }

    private fun leave(colorMode: Int, toExpert: Boolean) {
        when (colorMode) {
            MODE_SATURATED -> DisplayFeatureClient.setFeature(FEATURE_SATURATED, 0, 0)
            MODE_VIVID, MODE_ORIGINAL, MODE_EXPERT_WCG_SRGB ->
                DisplayFeatureClient.setFeature(FEATURE_VIVID, 0, 0)
        }
        if (isExpert(colorMode) && !toExpert) DisplayFeatureClient.disableExpertMode()
    }

    private fun setFeature(feature: Feature) =
        DisplayFeatureClient.setFeature(feature.mode, feature.value, feature.cookie)

    private fun turnGirOff() {
        FileUtils.writeLine(DISP_PARAM_NODE, DISP_PARAM_GIR_OFF)
    }
}
