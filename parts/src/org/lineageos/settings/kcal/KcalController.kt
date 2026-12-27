/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.kcal

import android.content.Context
import android.provider.Settings
import androidx.annotation.StringRes
import org.lineageos.settings.R
import org.lineageos.settings.utils.FileUtils
import org.lineageos.settings.utils.SurfaceFlingerUtils
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// min and max are the kernel's limits; it rejects anything outside them.
enum class KcalChannel(
    val prefKey: String,
    @StringRes val nodeRes: Int,
    @StringRes val titleRes: Int,
    val default: Int,
    val min: Int,
    val max: Int,
) {
    RED("color_red", R.string.config_kcalRedSysNode, R.string.color_red, 256, 20, 256),
    GREEN("color_green", R.string.config_kcalGreenSysNode, R.string.color_green, 256, 20, 256),
    BLUE("color_blue", R.string.config_kcalBlueSysNode, R.string.color_blue, 256, 20, 256),
    SATURATION("saturation", R.string.config_kcalSatSysNode, R.string.saturation, 255, 128, 383),
    VALUE("value", R.string.config_kcalValSysNode, R.string.value, 255, 128, 383),
    CONTRAST("contrast", R.string.config_kcalContSysNode, R.string.contrast, 255, 128, 383),
    HUE("hue", R.string.config_kcalHueSysNode, R.string.hue, 0, 0, 1536),
    ;

    companion object {
        val COLOR = listOf(RED, GREEN, BLUE)
        val CALIBRATION = listOf(SATURATION, VALUE, CONTRAST, HUE)
    }
}

object KcalController {

    private const val PREF_SET_ON_BOOT = "set_on_boot"

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    @JvmStatic
    fun isSetOnBoot(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, PREF_SET_ON_BOOT, 0) == 1

    fun setSetOnBoot(context: Context, enabled: Boolean) {
        Settings.Secure.putInt(context.contentResolver, PREF_SET_ON_BOOT, if (enabled) 1 else 0)
    }

    private fun readSaved(context: Context, channel: KcalChannel): Int =
        Settings.Secure.getInt(context.contentResolver, channel.prefKey, channel.default)
            .coerceIn(channel.min, channel.max)

    private fun readNode(context: Context, channel: KcalChannel): Int? =
        FileUtils.readOneLine(context.getString(channel.nodeRes))?.trim()?.toIntOrNull()

    fun read(context: Context, channel: KcalChannel): Int =
        readNode(context, channel) ?: readSaved(context, channel)

    fun save(context: Context, values: Map<KcalChannel, Int>) {
        for ((channel, value) in values) {
            Settings.Secure.putInt(
                context.contentResolver,
                channel.prefKey,
                value.coerceIn(channel.min, channel.max),
            )
        }
    }

    fun apply(context: Context, values: Map<KcalChannel, Int>) {
        val appContext = context.applicationContext
        executor.execute {
            save(appContext, values)
            for ((channel, value) in values) {
                FileUtils.setValue(
                    appContext.getString(channel.nodeRes),
                    value.coerceIn(channel.min, channel.max),
                )
            }
            SurfaceFlingerUtils.forceComposite()
        }
    }

    @JvmStatic
    fun restore(context: Context) {
        if (!isSetOnBoot(context)) return
        val appContext = context.applicationContext
        executor.execute {
            var changed = false
            for (channel in KcalChannel.entries) {
                val saved = readSaved(appContext, channel)
                if (readNode(appContext, channel) != saved) {
                    FileUtils.setValue(appContext.getString(channel.nodeRes), saved)
                    changed = true
                }
            }
            if (changed) SurfaceFlingerUtils.forceComposite()
        }
    }
}
