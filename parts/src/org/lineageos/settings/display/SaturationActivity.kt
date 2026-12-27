/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.BaseHyperActivity
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperCardRadius
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSliderPreference

class SaturationActivity : BaseHyperActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val previews = listOf(R.drawable.kcal_image_one, R.drawable.kcal_image_two)
                var previewIndex by remember { mutableIntStateOf(0) }
                var saturation by remember { mutableIntStateOf(SaturationUtils.get(context)) }

                fun update(value: Int) {
                    saturation = value
                    SaturationUtils.set(context, value)
                }

                HyperScaffold(
                    title = stringResource(R.string.saturation_title),
                    onBack = { finish() },
                ) {
                    item(key = "saturation_preview") {
                        Image(
                            painter = painterResource(previews[previewIndex]),
                            contentDescription = stringResource(R.string.saturation_preview),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding)
                                .height(190.dp)
                                .clip(RoundedCornerShape(HyperCardRadius))
                                .clickable { previewIndex = (previewIndex + 1) % previews.size },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "saturation_controls") {
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.saturation_title),
                                value = saturation,
                                min = SaturationUtils.MIN,
                                max = SaturationUtils.MAX,
                                valueLabel = "$saturation%",
                                onValueChange = { update(it) },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.saturation_reset),
                                enabled = saturation != SaturationUtils.DEFAULT,
                                onClick = { update(SaturationUtils.DEFAULT) },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "saturation_info") {
                        HyperInfoCard(summary = stringResource(R.string.saturation_footer_summary))
                    }
                }
            }
        }
    }
}
