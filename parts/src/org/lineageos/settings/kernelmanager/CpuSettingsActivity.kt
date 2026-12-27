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

package org.lineageos.settings.kernelmanager

import android.os.Bundle
import android.widget.Toast
import androidx.annotation.StringRes
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperButton
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference

private data class CpuCluster(
    val policy: Int,
    @StringRes val titleRes: Int,
    @StringRes val minTitleRes: Int,
    @StringRes val maxTitleRes: Int,
)

private val CPU_CLUSTERS = listOf(
    CpuCluster(
        policy = KernelManagerUtils.EFFICIENCY_CLUSTER,
        titleRes = R.string.efficiency_cluster_title,
        minTitleRes = R.string.sysmon_eff_min_freq,
        maxTitleRes = R.string.sysmon_eff_max_freq,
    ),
    CpuCluster(
        policy = KernelManagerUtils.PERFORMANCE_CLUSTER,
        titleRes = R.string.performance_cluster_title,
        minTitleRes = R.string.sysmon_perf_min_freq,
        maxTitleRes = R.string.sysmon_perf_max_freq,
    ),
    CpuCluster(
        policy = KernelManagerUtils.PRIME_CLUSTER,
        titleRes = R.string.prime_cluster_title,
        minTitleRes = R.string.sysmon_prime_min_freq,
        maxTitleRes = R.string.sysmon_prime_max_freq,
    ),
)

private data class CpuClusterState(
    val governors: List<String> = emptyList(),
    val frequencies: List<String> = emptyList(),
    val governor: String = "",
    val minFreq: String = "",
    val maxFreq: String = "",
)

private enum class CpuDialog { GOVERNOR, MIN_FREQ, MAX_FREQ }

class CpuSettingsActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    private fun formatMhz(khz: String?): String {
        val value = khz?.trim()?.toIntOrNull() ?: 0
        return "${value / 1000} MHz"
    }

    private fun readCluster(utils: KernelManagerUtils, policy: Int) = CpuClusterState(
        governors = utils.getAvailableGovernors(policy)?.toList().orEmpty(),
        frequencies = utils.getAvailableFrequencies(policy)?.toList().orEmpty(),
        governor = utils.getCurrentGovernor(policy),
        minFreq = utils.getCurrentMinFrequency(policy),
        maxFreq = utils.getCurrentMaxFrequency(policy),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val utils = remember { KernelManagerUtils() }
                val scope = rememberCoroutineScope()
                val na = stringResource(R.string.sysmon_na)

                var states by remember { mutableStateOf<Map<Int, CpuClusterState>>(emptyMap()) }
                var applyOnBoot by remember { mutableStateOf(KernelTuningUtils.isCpuApplyOnBoot(context)) }
                var activeDialog by remember { mutableStateOf<Pair<CpuCluster, CpuDialog>?>(null) }

                suspend fun reloadFromSysfs() {
                    states = withContext(Dispatchers.IO) {
                        CPU_CLUSTERS.associate { it.policy to readCluster(utils, it.policy) }
                    }
                    applyOnBoot = KernelTuningUtils.isCpuApplyOnBoot(context)
                }

                fun applyChange(cluster: CpuCluster, changed: CpuClusterState) {
                    var minFreq = changed.minFreq
                    var maxFreq = changed.maxFreq
                    if ((minFreq.toIntOrNull() ?: 0) > (maxFreq.toIntOrNull() ?: 0)) {
                        minFreq = maxFreq.also { maxFreq = minFreq }
                    }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            utils.setGovernor(cluster.policy, changed.governor)
                            if (changed.frequencies.isNotEmpty()) {
                                utils.setFrequencyRange(cluster.policy, minFreq, maxFreq)
                            }
                            KernelTuningUtils.saveCpuSettings(
                                context,
                                cluster.policy,
                                changed.governor,
                                minFreq,
                                maxFreq,
                            )
                        }
                        reloadFromSysfs()
                    }
                }

                LaunchedEffect(resumeTick) {
                    reloadFromSysfs()
                }

                HyperScaffold(
                    title = stringResource(R.string.sysmon_section_cpu_settings),
                    onBack = { finish() },
                ) {
                    CPU_CLUSTERS.forEach { cluster ->
                        item(key = "cpu_${cluster.policy}") {
                            val state = states[cluster.policy] ?: CpuClusterState()
                            HyperSmallTitle(stringResource(cluster.titleRes))
                            HyperCard {
                                HyperArrowPreference(
                                    title = stringResource(R.string.cpu_governor_title),
                                    endText = state.governor.ifEmpty { na },
                                    enabled = state.governors.isNotEmpty(),
                                    onClick = { activeDialog = cluster to CpuDialog.GOVERNOR },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.cpu_min_freq_title),
                                    endText = formatMhz(state.minFreq),
                                    enabled = state.frequencies.isNotEmpty(),
                                    onClick = { activeDialog = cluster to CpuDialog.MIN_FREQ },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.cpu_max_freq_title),
                                    endText = formatMhz(state.maxFreq),
                                    enabled = state.frequencies.isNotEmpty(),
                                    onClick = { activeDialog = cluster to CpuDialog.MAX_FREQ },
                                )
                            }
                        }
                    }

                    item(key = "cpu_boot") {
                        Spacer(modifier = Modifier.height(12.dp))
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.sysmon_apply_on_boot),
                                summary = stringResource(R.string.sysmon_cpu_apply_on_boot_summary),
                                checked = applyOnBoot,
                                onCheckedChange = { enabled ->
                                    applyOnBoot = enabled
                                    KernelTuningUtils.setCpuApplyOnBoot(context, enabled)
                                },
                            )
                        }
                    }

                    item(key = "cpu_actions") {
                        Spacer(modifier = Modifier.height(16.dp))
                        HyperButton(
                            text = stringResource(R.string.action_reset),
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        utils.resetToDefaults()
                                        KernelTuningUtils.clearCpuSettings(context)
                                    }
                                    reloadFromSysfs()
                                    Toast.makeText(context, R.string.settings_reset, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding),
                        )
                    }
                }

                activeDialog?.let { (cluster, dialog) ->
                    val state = states[cluster.policy] ?: return@let
                    when (dialog) {
                        CpuDialog.GOVERNOR -> HyperSingleChoiceDialog(
                            title = stringResource(cluster.titleRes),
                            options = state.governors,
                            selectedIndex = state.governors.indexOf(state.governor).coerceAtLeast(0),
                            onSelect = { applyChange(cluster, state.copy(governor = state.governors[it])) },
                            onDismiss = { activeDialog = null },
                        )

                        CpuDialog.MIN_FREQ -> HyperSingleChoiceDialog(
                            title = stringResource(cluster.minTitleRes),
                            options = state.frequencies.map { formatMhz(it) },
                            selectedIndex = state.frequencies.indexOf(state.minFreq).coerceAtLeast(0),
                            onSelect = { applyChange(cluster, state.copy(minFreq = state.frequencies[it])) },
                            onDismiss = { activeDialog = null },
                        )

                        CpuDialog.MAX_FREQ -> HyperSingleChoiceDialog(
                            title = stringResource(cluster.maxTitleRes),
                            options = state.frequencies.map { formatMhz(it) },
                            selectedIndex = state.frequencies.indexOf(state.maxFreq).coerceAtLeast(0),
                            onSelect = { applyChange(cluster, state.copy(maxFreq = state.frequencies[it])) },
                            onDismiss = { activeDialog = null },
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
