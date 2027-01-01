package com.nitinindore99.chargepulse.ui.chargers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitinindore99.chargepulse.data.db.ChargePulseDao
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.HealthAndProfileAnalytics
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.components.MinimalCard
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.liquidGlass
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChargersHealthScreen(
    dao: ChargePulseDao,
    settings: CalibrationSettings,
    onSelectActiveProfile: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val scope = rememberCoroutineScope()

    val profiles by dao.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by dao.observeAllSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val idleEntries by dao.observeRecentIdleDrains().collectAsStateWithLifecycle(initialValue = emptyList())

    val rankedProfiles = HealthAndProfileAnalytics.rankChargerProfiles(profiles, sessions)
    val healthReport = HealthAndProfileAnalytics.computeCapacityHealthReport(
        sessions = sessions,
        designCapacityMah = settings.designCapacityMah
    )
    val idleSummary = HealthAndProfileAnalytics.summarizeIdleDrain(idleEntries)

    var showAddForm by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newRatedW by rememberSaveable { mutableStateOf("33") }
    var newCableNote by rememberSaveable { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chargers & Battery Trend",
                        style = InstrumentTypography.metricValue.copy(fontSize = 20.sp),
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (showAddForm) {
                item {
                    MinimalCard {
                        Text(
                            text = "ADD CHARGER / CABLE PROFILE",
                            style = InstrumentTypography.labelCaps,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        RoundedInputField(
                            label = "CHARGER / CABLE NAME",
                            value = newName,
                            placeholder = "e.g. 33W GaN + OEM USB-C",
                            onValueChange = { newName = it }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoundedInputField(
                                label = "RATED WATTS",
                                value = newRatedW,
                                placeholder = "33",
                                keyboardType = KeyboardType.Number,
                                onValueChange = { newRatedW = it },
                                modifier = Modifier.weight(1f)
                            )
                            RoundedInputField(
                                label = "CABLE NOTE",
                                value = newCableNote,
                                placeholder = "e.g. 1m braided 5A",
                                onValueChange = { newCableNote = it },
                                modifier = Modifier.weight(1.5f)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            InstrumentToggleChip(
                                label = "SAVE PROFILE",
                                selected = true,
                                onClick = {
                                    val trimmed = newName.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val watts = newRatedW.toDoubleOrNull() ?: 0.0
                                        scope.launch {
                                            val id = dao.insertProfile(
                                                ChargerProfileEntity(
                                                    name = trimmed,
                                                    ratedWatts = watts,
                                                    cableNote = newCableNote.trim(),
                                                    createdAtMs = System.currentTimeMillis()
                                                )
                                            )
                                            onSelectActiveProfile(id)
                                            newName = ""
                                            newCableNote = ""
                                            showAddForm = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item {
                InstrumentSectionHeader(
                    title = "Ranked charger profiles",
                    rightTag = "${rankedProfiles.size} SAVED"
                )
            }

            if (rankedProfiles.isEmpty()) {
                item {
                    MinimalCard(subtle = true) {
                        Text(
                            text = "No charger/cable profiles saved yet. Tap '+ ADD PROFILE' to compare real-world charging speed and temperature.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                }
            } else {
                itemsIndexed(rankedProfiles, key = { _, item -> item.profile.id }) { index, ranked ->
                    val isSelected = settings.activeProfileId == ranked.profile.id
                    MinimalCard(
                        modifier = Modifier.clickable {
                            onSelectActiveProfile(if (isSelected) null else ranked.profile.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${index + 1}  ${ranked.profile.name}",
                                style = InstrumentTypography.metricSubValue.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) palette.accent else palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(AppShapes.pill)
                                    .background(if (isSelected) palette.accent else palette.surfaceSubtle)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isSelected) "ACTIVE" else "USE",
                                    style = InstrumentTypography.labelCaps,
                                    color = if (isSelected) palette.onAccent else palette.inkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "DEL",
                                style = InstrumentTypography.labelCaps,
                                color = palette.danger,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        if (isSelected) onSelectActiveProfile(null)
                                        dao.deleteProfile(ranked.profile.id)
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val ratedStr = if (ranked.profile.ratedWatts > 0) {
                            "${ranked.profile.ratedWatts.toInt()}W rated"
                        } else {
                            "Unrated"
                        }
                        val cableStr = if (ranked.profile.cableNote.isNotBlank()) " · ${ranked.profile.cableNote}" else ""
                        Text(
                            text = "$ratedStr$cableStr · ${ranked.sessionCount} sessions",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                        if (ranked.sessionCount > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Avg ${BatteryMath.formatWatts(ranked.avgWatts)}W  ·  Peak ${BatteryMath.formatWatts(ranked.peakWatts)}W  ·  Avg Max ${BatteryMath.formatTemp(ranked.avgMaxTempCelsius)}",
                                style = InstrumentTypography.metricSubValue,
                                color = palette.inkPrimary
                            )
                        }
                    }
                }
            }

            // Capacity & Health Trend Card
            item {
                MinimalCard {
                    InstrumentSectionHeader(
                        title = "Capacity & health trend",
                        rightTag = if (healthReport.isUnlocked) "UNLOCKED" else "${healthReport.qualifyingSessionsCount}/${healthReport.requiredSessionsCount}"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!healthReport.isUnlocked) {
                        Text(
                            text = "Locked until ${healthReport.requiredSessionsCount} qualifying sessions are recorded (${healthReport.qualifyingSessionsCount} of ${healthReport.requiredSessionsCount} complete).",
                            style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "A qualifying session must complete cleanly with at least a ${HealthAndProfileAnalytics.MIN_QUALIFYING_SOC_SPAN_PCT}% battery gain so capacity estimation stays accurate.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    } else {
                        val avgMah = healthReport.averageEstimatedMah ?: 0.0
                        val healthPct = healthReport.estimatedHealthPct ?: 0.0
                        val delta = healthReport.trendDeltaMah ?: 0.0
                        val deltaSign = if (delta >= 0) "+" else ""

                        Text(
                            text = String.format(
                                Locale.UK,
                                "%.0f mAh  (%.1f%% of %.0f mAh design)",
                                avgMah,
                                healthPct,
                                healthReport.designCapacityMah
                            ),
                            style = InstrumentTypography.metricValue,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.UK,
                                "Latest session: %.0f mAh  ·  Trend: %s%.0f mAh",
                                healthReport.latestEstimatedMah ?: 0.0,
                                deltaSign,
                                delta
                            ),
                            style = InstrumentTypography.bodyText,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Based on ${healthReport.qualifyingSessionsCount} wide-span sessions (estimate only).",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            // Idle Drain Card
            item {
                MinimalCard {
                    InstrumentSectionHeader(
                        title = "Idle drain report (unplugged)",
                        rightTag = "${idleSummary.entryCount} LOGS"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (idleSummary.entryCount == 0) {
                        Text(
                            text = "No unplugged intervals >= 30 minutes recorded yet.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    } else {
                        Text(
                            text = String.format(
                                Locale.UK,
                                "Latest: -%.2f%%/hr  ·  Avg: -%.2f%%/hr (~%.0f mA est.)",
                                idleSummary.latestDropPerHourPct ?: 0.0,
                                idleSummary.averageDropPerHourPct ?: 0.0,
                                idleSummary.averageEstimatedMa ?: 0.0
                            ),
                            style = InstrumentTypography.metricSubValue,
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.UK)
                        idleSummary.recentEntries.take(5).forEach { entry ->
                            Text(
                                text = String.format(
                                    Locale.UK,
                                    "%s · %d%% -> %d%% (%dm) · -%.2f%%/hr",
                                    fmt.format(Date(entry.endTimeMs)),
                                    entry.startPct,
                                    entry.endPct,
                                    entry.durationMinutes,
                                    entry.pctDropPerHour
                                ),
                                style = InstrumentTypography.bodyText,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass + Add Profile Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 92.dp)
                .liquidGlass(palette = palette, shape = AppShapes.pill)
                .clickable { showAddForm = !showAddForm }
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(
                text = if (showAddForm) "CLOSE FORM" else "+ ADD PROFILE",
                style = InstrumentTypography.labelCaps,
                color = palette.accent
            )
        }
    }
}

@Composable
private fun RoundedInputField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val palette = LocalInstrumentPalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = InstrumentTypography.labelCaps,
            color = palette.inkSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.input)
                .background(palette.surfaceSubtle)
                .border(1.dp, palette.gridLine, AppShapes.input)
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = InstrumentTypography.bodyText,
                    color = palette.inkSecondary
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = InstrumentTypography.bodyText.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
