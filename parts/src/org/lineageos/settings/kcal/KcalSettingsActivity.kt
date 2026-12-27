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

package org.lineageos.settings.kcal

import android.os.Bundle
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperButton
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperCardRadius
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference

class KcalSettingsActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current

                val presetEntries = stringArrayResource(R.array.preset_enteries).toList()
                val presetValues = stringArrayResource(R.array.preset_values).toList()

                var setOnBoot by remember { mutableStateOf(false) }
                val values = remember {
                    mutableStateMapOf<KcalChannel, Int>().apply {
                        KcalChannel.entries.forEach { put(it, it.default) }
                    }
                }

                var previewIndex by remember { mutableIntStateOf(0) }
                var showPresets by remember { mutableStateOf(false) }

                fun applyValues(newValues: Map<KcalChannel, Int>) {
                    values.putAll(newValues)
                    KcalController.apply(context, newValues)
                }

                fun applyPresetString(preset: String) {
                    val numbers = preset.split(" ").mapNotNull { it.toIntOrNull() }
                    if (numbers.size == KcalChannel.entries.size) {
                        applyValues(KcalChannel.entries.zip(numbers).toMap())
                    }
                }

                LaunchedEffect(resumeTick) {
                    setOnBoot = KcalController.isSetOnBoot(context)
                    values.putAll(
                        withContext(Dispatchers.IO) {
                            KcalChannel.entries.associateWith { KcalController.read(context, it) }
                        },
                    )
                }

                HyperScaffold(
                    title = stringResource(R.string.advanced_settings_kcal),
                    onBack = { finish() },
                ) {
                    item(key = "kcal_preview") {
                        val imgRes = if (previewIndex == 0) R.drawable.kcal_image_one else R.drawable.kcal_image_two
                        Image(
                            painter = painterResource(imgRes),
                            contentDescription = "KCAL Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding)
                                .height(190.dp)
                                .clip(RoundedCornerShape(HyperCardRadius))
                                .clickable { previewIndex = (previewIndex + 1) % 2 },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "kcal_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HyperButton(
                                text = stringResource(R.string.kcal_presets),
                                primary = true,
                                onClick = { showPresets = true },
                                modifier = Modifier.weight(1f),
                            )
                            HyperButton(
                                text = stringResource(R.string.kcal_reset),
                                onClick = {
                                    setOnBoot = false
                                    KcalController.setSetOnBoot(context, false)
                                    applyValues(KcalChannel.entries.associateWith { it.default })
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "kcal_toggles") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.set_on_boot),
                                checked = setOnBoot,
                                onCheckedChange = { checked ->
                                    setOnBoot = checked
                                    KcalController.setSetOnBoot(context, checked)
                                },
                            )
                        }
                    }

                    channelCard("kcal_rgb", R.string.cat_colormanagement, KcalChannel.COLOR, values, ::applyValues)
                    channelCard("kcal_calibration", R.string.cat_calibration, KcalChannel.CALIBRATION, values, ::applyValues)
                }

                if (showPresets) {
                    HyperSingleChoiceDialog(
                        title = stringResource(R.string.presets_dialog_title),
                        options = presetEntries,
                        selectedIndex = -1,
                        onSelect = { idx ->
                            presetValues.getOrNull(idx)?.let { applyPresetString(it) }
                        },
                        onDismiss = { showPresets = false },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

private fun LazyListScope.channelCard(
    key: String,
    @StringRes titleRes: Int,
    channels: List<KcalChannel>,
    values: Map<KcalChannel, Int>,
    onChange: (Map<KcalChannel, Int>) -> Unit,
) {
    item(key = key) {
        HyperSmallTitle(stringResource(titleRes))
        HyperCard {
            channels.forEachIndexed { index, channel ->
                if (index > 0) HyperDivider()
                HyperSliderPreference(
                    title = stringResource(channel.titleRes),
                    value = values[channel] ?: channel.default,
                    min = channel.min,
                    max = channel.max,
                    onValueChange = { onChange(mapOf(channel to it)) },
                )
            }
        }
    }
}
