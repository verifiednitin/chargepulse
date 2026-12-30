package com.nitinindore99.chargepulse.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.data.TopAppsSnapshot
import com.nitinindore99.chargepulse.data.UsageStatsRepository
import com.nitinindore99.chargepulse.domain.AppPowerEstimator
import com.nitinindore99.chargepulse.domain.AppUsageWindow
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.meter.RuledLinearInkGauge
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.draftingPaperGrid
import java.util.Locale
import kotlin.math.abs

@Composable
fun TopAppsScreen(
    usageStatsRepository: UsageStatsRepository,
    metrics: NormalizedBatteryMetrics,
    settings: CalibrationSettings,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var window by rememberSaveable { mutableStateOf(AppUsageWindow.DAY) }
    var refreshKey by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val observedDrainMa = if (!metrics.isCharging && abs(metrics.currentMaEstimate) >= 150.0) {
        abs(metrics.currentMaEstimate)
    } else {
        AppPowerEstimator.DEFAULT_ACTIVE_DRAIN_MA
    }

    val snapshot by produceState(
        initialValue = TopAppsSnapshot(
            hasUsagePermission = usageStatsRepository.hasUsageAccessPermission(),
            estimates = emptyList(),
            iconsByPackage = emptyMap()
        ),
        key1 = window,
        key2 = refreshKey
    ) {
        value = usageStatsRepository.loadTopApps(
            window = window,
            observedDrainMa = observedDrainMa,
            designCapacityMah = settings.designCapacityMah
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .draftingPaperGrid(palette.paperGridMinor)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "TOP CONSUMING APPS",
                    style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                AppUsageWindow.entries.forEach { option ->
                    InstrumentToggleChip(
                        label = option.label,
                        selected = window == option,
                        onClick = { window = option }
                    )
                }
            }
            GridHairline()
        }

        item {
            InstrumentSectionHeader(
                title = "ESTIMATE FROM USAGE ACCESS",
                rightTag = "${observedDrainMa.toInt()} mA BASE"
            )
            GridHairline()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle)
                    .padding(14.dp)
            ) {
                Text(
                    text = "Android restricts hardware per-app battery counters to system apps. ChargePulse ranks apps by foreground screen time multiplied by your observed active drain (${observedDrainMa.toInt()} mA est.).",
                    style = InstrumentTypography.bodyText,
                    color = palette.inkSecondary
                )
            }
            GridHairline()
        }

        if (!snapshot.hasUsagePermission) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "USAGE ACCESS REQUIRED",
                        style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    Text(
                        text = "Grant Usage Access in Android Settings so ChargePulse can read foreground app durations offline.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InstrumentToggleChip(
                            label = "GRANT USAGE ACCESS",
                            selected = true,
                            onClick = { usageStatsRepository.openUsageAccessSettings() },
                            modifier = Modifier.weight(1f)
                        )
                        InstrumentToggleChip(
                            label = "REFRESH",
                            selected = false,
                            onClick = { refreshKey++ }
                        )
                    }
                }
                GridHairline()
            }
        } else if (snapshot.estimates.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "No apps with >= 1 minute of foreground activity found in this window.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary
                    )
                }
                GridHairline()
            }
        } else {
            itemsIndexed(snapshot.estimates, key = { _, item -> item.packageName }) { index, item ->
                val iconBmp = snapshot.iconsByPackage[item.packageName]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(Locale.UK, "#%02d", index + 1),
                            style = InstrumentTypography.metricSubValue.copy(fontWeight = FontWeight.Bold),
                            color = if (index < 3) palette.accent else palette.inkSecondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .border(1.dp, palette.gridLine)
                                .background(palette.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp.asImageBitmap(),
                                    contentDescription = item.appLabel,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.appLabel,
                                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${AppPowerEstimator.formatDuration(item.foregroundTimeMs)} active  |  ${String.format(Locale.UK, "%.1f%% share", item.sharePct)}",
                                style = InstrumentTypography.bodyText,
                                color = palette.inkSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.UK, "~%.0f mAh", item.estimatedMah),
                                style = InstrumentTypography.metricSubValue.copy(fontWeight = FontWeight.Bold),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = String.format(Locale.UK, "~%.1f%% bat", item.estimatedBatteryPct),
                                style = InstrumentTypography.labelCaps,
                                color = palette.accent
                            )
                        }
                    }

                    RuledLinearInkGauge(
                        fraction = (item.sharePct / 100.0).toFloat(),
                        markerFraction = null,
                        fillColor = if (index < 3) palette.accent else palette.inkPrimary
                    )
                }
                GridHairline()
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
