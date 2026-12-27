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

package org.lineageos.settings.kcal;

import android.app.ActivityTaskManager;
import android.app.IActivityTaskManager;
import android.app.Service;
import android.app.TaskStackListener;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.RemoteException;


import java.util.concurrent.atomic.AtomicBoolean;

public class KcalService extends Service {

    private static final String TAG = "KcalService";
    private static final long RESTORE_DELAY_MS = 800;

    private IActivityTaskManager mActivityTaskManager;
    private Handler mHandler;
    private PowerManager mPowerManager;
    private final AtomicBoolean mRestoreScheduled = new AtomicBoolean(false);

    @Override
    public void onCreate() {
        super.onCreate();
        mHandler = new Handler(Looper.getMainLooper());
        mPowerManager = getSystemService(PowerManager.class);
        try {
            mActivityTaskManager = ActivityTaskManager.getService();
            if (mActivityTaskManager != null) {
                mActivityTaskManager.registerTaskStackListener(mTaskListener);
            }
        } catch (RemoteException ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        try {
            if (mActivityTaskManager != null) {
                mActivityTaskManager.unregisterTaskStackListener(mTaskListener);
            }
        } catch (RemoteException ignored) {
        }
        if (mHandler != null) {
            mHandler.removeCallbacksAndMessages(null);
        }
        mRestoreScheduled.set(false);
        super.onDestroy();
    }

    public static void startService(Context context) {
        context.startService(new Intent(context, KcalService.class));
    }

    private void scheduleRestore() {
        if (!mRestoreScheduled.compareAndSet(false, true)) {
            return;
        }
        mHandler.postDelayed(() -> {
            mRestoreScheduled.set(false);
            restoreKcal();
        }, RESTORE_DELAY_MS);
    }

    private void restoreKcal() {
        if (mPowerManager != null && mPowerManager.isInteractive()) {
            KcalController.restore(this);
        }
    }

    private final TaskStackListener mTaskListener = new TaskStackListener() {
        @Override
        public void onTaskStackChanged() {
            scheduleRestore();
        }
    };
}
