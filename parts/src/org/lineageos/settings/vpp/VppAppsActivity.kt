/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.vpp

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.ui.BaseHyperActivity
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperPerAppListScreen

class VppAppsActivity : BaseHyperActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                var refreshKey by remember { mutableIntStateOf(0) }

                HyperPerAppListScreen(
                    title = stringResource(R.string.vpp_select_apps_title),
                    modeLabels = listOf(
                        stringResource(R.string.vpp_app_off),
                        stringResource(R.string.vpp_app_on),
                    ),
                    getStateForPackage = { if (it in VppUtils.getVideoApps(context)) 1 else 0 },
                    onSelectState = { _, _ -> },
                    onBack = { finish() },
                    refreshKey = refreshKey,
                    onAppClick = { app ->
                        val selected = app.packageName in VppUtils.getVideoApps(context)
                        VppUtils.setVideoApp(context, app.packageName, !selected)
                        refreshKey++
                    },
                )
            }
        }
    }
}
