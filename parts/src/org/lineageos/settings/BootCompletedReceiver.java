/*
 * Copyright (C) 2015 The CyanogenMod Project
 *               2017-2019 The LineageOS Project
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

package org.lineageos.settings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.util.Log;
import android.view.Display;
import android.view.Display.HdrCapabilities;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.R;
import org.lineageos.settings.charging.ChargingModeUtils;
import org.lineageos.settings.charging.ChargingUtils;
import org.lineageos.settings.dirac.DiracUtils;
import org.lineageos.settings.display.DcDimmingUtils;
import org.lineageos.settings.display.DisplayColorUtils;
import org.lineageos.settings.display.SaturationUtils;
import org.lineageos.settings.fps.FPSInfoService;
import org.lineageos.settings.hbm.HBMUtils;
import org.lineageos.settings.kcal.KcalController;
import org.lineageos.settings.kcal.KcalService;
import org.lineageos.settings.kernelmanager.KernelTuningUtils;
import org.lineageos.settings.poweroffalarm.PowerOffAlarmUtils;
import org.lineageos.settings.preferences.DT2WSwitchPreference;
import org.lineageos.settings.refreshrate.RefreshUtils;
import org.lineageos.settings.resolution.ResolutionUtils;
import org.lineageos.settings.thermal.ThermalUtils;
import org.lineageos.settings.touch.TouchEdgeModeService;
import org.lineageos.settings.touch.TouchFeatureUtils;
import org.lineageos.settings.utils.FeatureAvailability;
import org.lineageos.settings.utils.FileUtils;
import org.lineageos.settings.utils.OldSettings;
import org.lineageos.settings.utils.RomUtils;
import org.lineageos.settings.vpp.VppUtils;

public class BootCompletedReceiver extends BroadcastReceiver {
    private static final boolean DEBUG = false;
    private static final String TAG = "XiaomiParts";

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        if (DEBUG)
            Log.d(TAG, "Received boot completed intent");

        OldSettings.migrate(context);

        KcalController.restore(context);

        // KCAL watchdog — restores KCAL on display mode switch (resolution change, etc.)
        // Screen on/off restore handled by kernel
        if (FileUtils.fileExists(context.getString(R.string.config_kcalRedSysNode))) {
            KcalService.startService(context);
        }

        try {
            DiracUtils.getInstance(context).restoreOnBoot(context);
        } catch (Exception e) {
            Log.d(TAG, "Dirac is not present in system");
        }

        if (FeatureAvailability.INSTANCE.isAvailable(context, FeatureAvailability.Feature.THERMAL)) {
            ThermalUtils.startService(context);
        }
        PowerOffAlarmUtils.restore(context);
        RefreshUtils.startService(context);
        ResolutionUtils.startService(context);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);

        if (FileUtils.fileExists(DcDimmingUtils.DC_DIMMING_NODE)) {
            boolean dcDimmingEnabled = prefs.getBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, false);
            FileUtils.writeLine(DcDimmingUtils.DC_DIMMING_NODE, dcDimmingEnabled ? "1" : "0");
        }

        HBMUtils.clearState(context);

        HBMUtils.enableService(context);

        if (prefs.getBoolean("fps_info", false)) {
            context.startService(new Intent(context, FPSInfoService.class));
        }

        ChargingUtils.checkService(context);
        if (ChargingModeUtils.isSupported()) {
            new ChargingModeUtils(context).restore();
        }

        String touchPollingNode = context.getString(R.string.config_touchPollingSysNode);
        if (FileUtils.isFileWritable(touchPollingNode)) {
            boolean htsrEnabled = prefs.getBoolean("high_touch_polling", false);
            FileUtils.writeLine(touchPollingNode, htsrEnabled ? "1" : "0");
        }

        int dt2w = DT2WSwitchPreference.readSetting(context, -1);
        if (dt2w != -1) {
            DT2WSwitchPreference.writeToSysfs(context, dt2w == 1);
        }
        DT2WSwitchPreference.registerObserver(context);

        TouchFeatureUtils.restoreOnBoot(context);
        TouchEdgeModeService.startService(context);
        DisplayColorUtils.restoreOnBoot(context);
        SaturationUtils.restoreOnBoot(context);
        VppUtils.restoreOnBoot(context);
        KernelTuningUtils.restoreOnBoot(context);

        if (RomUtils.isAospRom()) {
            overrideHdrTypes(context);
        }
    }

    private static void overrideHdrTypes(Context context) {
        context.getSystemService(DisplayManager.class).overrideHdrTypes(
                Display.DEFAULT_DISPLAY,
                new int[] {
                        HdrCapabilities.HDR_TYPE_DOLBY_VISION,
                        HdrCapabilities.HDR_TYPE_HDR10,
                        HdrCapabilities.HDR_TYPE_HLG,
                        HdrCapabilities.HDR_TYPE_HDR10_PLUS,
                });
    }
}
