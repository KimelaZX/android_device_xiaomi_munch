/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.touch

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.ui.BaseHyperActivity
import org.lineageos.settings.ui.HyperAppEntry
import org.lineageos.settings.ui.HyperBottomDialog
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperPerAppListScreen
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSwitchPreference

class AppTouchActivity : BaseHyperActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                var refreshKey by remember { mutableIntStateOf(0) }
                var selectedApp by remember { mutableStateOf<HyperAppEntry?>(null) }

                HyperPerAppListScreen(
                    title = stringResource(R.string.app_touch_title),
                    subtitle = stringResource(R.string.app_touch_subtitle),
                    modeLabels = listOf(
                        stringResource(R.string.app_touch_global),
                        stringResource(R.string.app_touch_custom),
                    ),
                    getStateForPackage = { if (AppTouchUtils.isEnabled(context, it)) 1 else 0 },
                    onSelectState = { _, _ -> },
                    onBack = { finish() },
                    refreshKey = refreshKey,
                    onAppClick = { selectedApp = it },
                )

                selectedApp?.let { app ->
                    var enabled by remember(app) {
                        mutableStateOf(AppTouchUtils.isEnabled(context, app.packageName))
                    }
                    var tuning by remember(app) {
                        mutableStateOf(AppTouchUtils.getTuning(context, app.packageName))
                    }

                    fun save(newEnabled: Boolean, newTuning: TouchTuning) {
                        enabled = newEnabled
                        tuning = newTuning
                        AppTouchUtils.setTuning(context, app.packageName, newEnabled, newTuning)
                        refreshKey++
                    }

                    HyperBottomDialog(title = app.label, onDismiss = { selectedApp = null }) {
                        HyperSwitchPreference(
                            title = stringResource(R.string.app_touch_enable_title),
                            summary = stringResource(R.string.app_touch_enable_summary),
                            checked = enabled,
                            onCheckedChange = { save(it, tuning) },
                        )
                        HyperDivider()
                        HyperSliderPreference(
                            title = stringResource(R.string.touch_feature_sensitivity_title),
                            value = tuning.sensitivity,
                            min = TouchFeatureClient.SENSITIVITY_MIN,
                            max = TouchFeatureClient.SENSITIVITY_MAX,
                            enabled = enabled,
                            onValueChange = { save(enabled, tuning.copy(sensitivity = it)) },
                        )
                        HyperDivider()
                        HyperSliderPreference(
                            title = stringResource(R.string.touch_feature_tolerance_title),
                            value = tuning.tolerance,
                            min = TouchFeatureClient.TOLERANCE_MIN,
                            max = TouchFeatureClient.TOLERANCE_MAX,
                            enabled = enabled,
                            onValueChange = { save(enabled, tuning.copy(tolerance = it)) },
                        )
                        HyperDivider()
                        HyperSliderPreference(
                            title = stringResource(R.string.touch_feature_edge_filter_title),
                            value = tuning.edgeFilter,
                            min = TouchFeatureClient.EDGE_FILTER_MIN,
                            max = TouchFeatureClient.EDGE_FILTER_MAX,
                            enabled = enabled,
                            onValueChange = { save(enabled, tuning.copy(edgeFilter = it)) },
                        )
                    }
                }
            }
        }
    }
}
