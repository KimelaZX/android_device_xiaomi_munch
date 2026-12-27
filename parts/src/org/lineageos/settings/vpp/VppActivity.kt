/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.vpp

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.BaseHyperActivity
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSwitchPreference

class VppActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                var s2h by remember { mutableStateOf(VppUtils.isS2hEnabled(context)) }
                var memc by remember { mutableStateOf(VppUtils.isMemcEnabled(context)) }
                var appCount by remember { mutableIntStateOf(0) }

                LaunchedEffect(resumeTick) {
                    appCount = VppUtils.getVideoApps(context).size
                }

                HyperScaffold(
                    title = stringResource(R.string.screen_enhance_engine_title),
                    onBack = { finish() },
                ) {
                    item(key = "vpp_features") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.screen_enhance_engine_s2h_title),
                                summary = stringResource(R.string.screen_enhance_engine_s2h_summary),
                                checked = s2h,
                                onCheckedChange = {
                                    s2h = it
                                    VppUtils.setS2hEnabled(context, it)
                                },
                            )
                            HyperDivider()
                            HyperSwitchPreference(
                                title = stringResource(R.string.screen_enhance_engine_memc_title),
                                summary = stringResource(R.string.screen_enhance_engine_memc_summary),
                                checked = memc,
                                onCheckedChange = {
                                    memc = it
                                    VppUtils.setMemcEnabled(context, it)
                                },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.vpp_select_apps_title),
                                summary = if (appCount == 0) {
                                    stringResource(R.string.vpp_select_apps_summary_none)
                                } else {
                                    stringResource(R.string.vpp_select_apps_summary_count, appCount)
                                },
                                onClick = {
                                    context.startActivity(Intent(context, VppAppsActivity::class.java))
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "vpp_info") {
                        HyperInfoCard(
                            summary = stringResource(R.string.screen_enhance_engine_omx_hint),
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
