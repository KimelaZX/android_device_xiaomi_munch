/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.utils;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;

public final class SurfaceFlingerUtils {

    private static final String TAG = "SurfaceFlingerUtils";
    private static final String INTERFACE = "android.ui.ISurfaceComposer";

    // Debug codes from SurfaceFlinger::onTransact, which accepts them from the system uid.
    private static final int FORCE_COMPOSITE = 1004;
    private static final int SET_SATURATION = 1022;

    private SurfaceFlingerUtils() {
    }

    // KCAL changes only show with the next frame, so force one.
    public static void forceComposite() {
        transact(FORCE_COMPOSITE, null);
    }

    public static void setSaturation(float saturation) {
        transact(SET_SATURATION, saturation);
    }

    private static void transact(int code, Float argument) {
        IBinder flinger = ServiceManager.checkService("SurfaceFlinger");
        if (flinger == null) {
            return;
        }
        Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken(INTERFACE);
            if (argument != null) {
                data.writeFloat(argument);
            }
            if (!flinger.transact(code, data, null, 0)) {
                Log.w(TAG, "Transaction " + code + " is not supported");
            }
        } catch (RemoteException | SecurityException e) {
            Log.w(TAG, "Transaction " + code + " failed", e);
        } finally {
            data.recycle();
        }
    }
}
