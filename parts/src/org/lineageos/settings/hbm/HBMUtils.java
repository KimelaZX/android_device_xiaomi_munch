/*
 * Copyright (C) 2016-2022 The OmniROM Project
 * Copyright (C) 2022 The Evolution X Project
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

package org.lineageos.settings.hbm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.display.DcDimmingUtils;
import org.lineageos.settings.utils.FileUtils;

public final class HBMUtils {
    // disp_param takes commands and does not report the HBM state, so keep it here.
    private static final String DISP_PARAM_NODE = "/sys/class/drm/card0/card0-DSI-1/disp_param";
    private static final String DISP_PARAM_HBM_ON = "0x10000";
    private static final String DISP_PARAM_HBM_OFF = "0xF0000";
    private static final String BACKLIGHT_NODE =
            "/sys/class/backlight/panel0-backlight/brightness";
    private static final int BACKLIGHT_MAX = 2047;
    private static final int BRIGHTNESS_MAX = 255;

    private static final String KEY_HBM_ACTIVE = "hbm_active";
    private static final String KEY_SAVED_BRIGHTNESS = "hbm_saved_brightness";

    public static final String KEY_HBM = "hbm";
    public static final String KEY_AUTO_HBM = "auto_hbm";
    public static final String KEY_AUTO_HBM_THRESHOLD = "auto_hbm_threshold";
    public static final String KEY_HBM_DISABLE_TIME = "hbm_disable_time";
    public static final int DEFAULT_THRESHOLD_LUX = 7000;

    private static volatile boolean sServiceEnabled = false;
    private static boolean sReceiverRegistered = false;

    private HBMUtils() {
    }

    public static boolean isInteractive(Context context) {
        if (context == null) return false;
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isInteractive();
    }

    public static boolean isSupported() {
        return FileUtils.isFileWritable(DISP_PARAM_NODE);
    }

    private static SharedPreferences getPrefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static boolean isActive(Context context) {
        return getPrefs(context).getBoolean(KEY_HBM_ACTIVE, false);
    }

    // Does nothing while the screen is off: a panel write in suspend can wedge it until reboot.
    public static synchronized boolean setActive(Context context, boolean active) {
        if (!isInteractive(context)) {
            return false;
        }
        if (active == isActive(context)) {
            return true;
        }
        SharedPreferences prefs = getPrefs(context);
        if (active && prefs.getBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, false)) {
            return false;
        }
        if (!FileUtils.writeLine(DISP_PARAM_NODE,
                active ? DISP_PARAM_HBM_ON : DISP_PARAM_HBM_OFF)) {
            return false;
        }
        if (active) {
            int current = Settings.System.getInt(context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, BRIGHTNESS_MAX);
            prefs.edit()
                    .putBoolean(KEY_HBM_ACTIVE, true)
                    .putInt(KEY_SAVED_BRIGHTNESS, current)
                    .apply();
            FileUtils.writeLine(BACKLIGHT_NODE, String.valueOf(BACKLIGHT_MAX));
            Settings.System.putInt(context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, BRIGHTNESS_MAX);
            registerScreenOffReceiver(context);
        } else {
            int saved = clearState(context);
            if (saved >= 0) {
                FileUtils.writeLine(BACKLIGHT_NODE,
                        String.valueOf(saved * BACKLIGHT_MAX / BRIGHTNESS_MAX));
            }
        }
        return true;
    }

    // The panel drops HBM by itself when it turns off, so do not write to it here.
    public static synchronized int clearState(Context context) {
        SharedPreferences prefs = getPrefs(context);
        int saved = prefs.getInt(KEY_SAVED_BRIGHTNESS, -1);
        prefs.edit()
                .putBoolean(KEY_HBM, false)
                .putBoolean(KEY_HBM_ACTIVE, false)
                .remove(KEY_SAVED_BRIGHTNESS)
                .apply();
        if (saved >= 0) {
            Settings.System.putInt(context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, saved);
        }
        return saved;
    }

    private static void registerScreenOffReceiver(Context context) {
        if (sReceiverRegistered) {
            return;
        }
        Context appContext = context.getApplicationContext();
        appContext.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context receiverContext, Intent intent) {
                if (isActive(appContext)) {
                    clearState(appContext);
                }
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
        sReceiverRegistered = true;
    }

    static void onServiceDestroyed() {
        sServiceEnabled = false;
    }

    public static void startService(Context context) {
        if (context == null) return;
        context.startServiceAsUser(new Intent(context, AutoHBMService.class), UserHandle.CURRENT);
        sServiceEnabled = true;
    }

    public static void stopService(Context context) {
        if (context == null) return;
        sServiceEnabled = false;
        context.stopServiceAsUser(new Intent(context, AutoHBMService.class), UserHandle.CURRENT);
    }

    public static boolean isAutoHBMEnabled(Context context) {
        if (context == null) return false;
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(KEY_AUTO_HBM, false);
    }

    public static void enableService(Context context) {
        if (context == null) return;
        boolean enabled = isAutoHBMEnabled(context);
        if (enabled && !sServiceEnabled) {
            startService(context);
        } else if (!enabled && sServiceEnabled) {
            stopService(context);
        }
    }
}
