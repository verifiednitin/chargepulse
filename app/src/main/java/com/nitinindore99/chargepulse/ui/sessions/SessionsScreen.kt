package com.nitinindore99.chargepulse.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitinindore99.chargepulse.data.db.ChargePulseDao
import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.HistoryRange
import com.nitinindore99.chargepulse.domain.SessionAnalytics
import com.nitinindore99.chargepulse.domain.SpeedComparisonResult
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.components.MinimalCard
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SessionsScreen(
    dao: ChargePulseDao,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    var selectedRange by rememberSaveable { mutableStateOf(HistoryRange.WEEK) }
    var expandedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val allSessions by dao.observeAllSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val nowMs = System.currentTimeMillis()
    val cutoffMs = nowMs - selectedRange.days * 86_400_000L
    val filteredSessions = allSessions.filter { it.startTimeMs >= cutoffMs }

    val speedComparison by produceState<SpeedComparisonResult?>(
        initialValue = null,
        key1 = allSessions
    ) {
        if (allSessions.isEmpty()) {
            value = null
            return@produceState
        }
        val samplesMap = mutableMapOf<Long, List<ChargeSampleEntity>>()
        allSessions.take(40).forEach { session ->
            samplesMap[session.id] = dao.getSamplesForSessionOnce(session.id)
        }
        value = SessionAnalytics.compareSpeedAcrossSimilarRanges(
            sessions = allSessions,
            samplesBySessionId = samplesMap,
            nowMs = System.currentTimeMillis()
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Charging Sessions",
                    style = InstrumentTypography.metricValue.copy(fontSize = 20.sp),
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                HistoryRange.entries.forEach { range ->
                    InstrumentToggleChip(
                        label = range.label,
                        selected = selectedRange == range,
                        onClick = { selectedRange = range }
                    )
                }
            }
        }

        // Speed Comparison Card
        item {
            MinimalCard {
                InstrumentSectionHeader(
                    title = "Speed comparison (matching range)",
                    rightTag = speedComparison?.rangeLabel ?: "WAITING"
                )
                Spacer(modifier = Modifier.height(8.dp))

                val cmp = speedComparison
                if (cmp == null) {
                    Text(
                        text = "No sessions >= 1 minute recorded yet. Plug in your charger to record your first session.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary
                    )
                } else {
                    val r1 = cmp.recent1MinGainPct?.let { String.format(Locale.UK, "+%.1f%%", it) } ?: "—"
                    val p1 = cmp.past1MinGainPct?.let { String.format(Locale.UK, "+%.1f%%", it) } ?: "—"
                    val r10 = cmp.recent10MinGainPct?.let { String.format(Locale.UK, "+%.1f%%", it) } ?: "—"
                    val p10 = cmp.past10MinGainPct?.let { String.format(Locale.UK, "+%.1f%%", it) } ?: "—"

                    Text(
                        text = "1 min gain:  $r1 now  vs  $p1 (${cmp.pastPeriodLabel})",
                        style = InstrumentTypography.metricSubValue,
                        color = palette.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "10 min gain: $r10 now  vs  $p10 (${cmp.pastPeriodLabel})",
                        style = InstrumentTypography.metricSubValue,
                        color = palette.inkPrimary
                    )
                    if (cmp.past1MinGainPct == null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Comparisons are shown only against historical sessions in the same starting % window (${cmp.rangeLabel}).",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }

        item {
            val count = filteredSessions.size
            val totalWh = filteredSessions.sumOf { it.whAdded }
            InstrumentSectionHeader(
                title = "${selectedRange.label} history ($count sessions)",
                rightTag = String.format(Locale.UK, "+%.1f Wh", totalWh)
            )
        }

        if (filteredSessions.isEmpty()) {
            item {
                MinimalCard(subtle = true) {
                    Text(
                        text = "No charging sessions recorded in the last ${selectedRange.days} days.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary
                    )
                }
            }
        } else {
            items(filteredSessions, key = { it.id }) { session ->
                val isExpanded = expandedSessionId == session.id
                SessionRowItem(
                    session = session,
                    isExpanded = isExpanded,
                    dao = dao,
                    onClick = {
                        expandedSessionId = if (isExpanded) null else session.id
                    }
                )
            }
        }
    }
}

@Composable
private fun SessionRowItem(
    session: ChargeSessionEntity,
    isExpanded: Boolean,
    dao: ChargePulseDao,
    onClick: () -> Unit
) {
    val palette = LocalInstrumentPalette.current
    val dateFmt = SimpleDateFormat("dd MMM HH:mm", Locale.UK)
    val startStr = dateFmt.format(Date(session.startTimeMs))
    val endMs = session.endTimeMs ?: System.currentTimeMillis()
    val actualMin = ((endMs - session.startTimeMs) / 60_000L).coerceAtLeast(0L)
    val estStr = session.estimatedMinutesAtStart?.let { "${it}m est" } ?: "— est"

    MinimalCard(
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${session.startPct}% -> ${session.endPct}%  ·  ${session.chargerType}",
                style = InstrumentTypography.metricSubValue.copy(fontWeight = FontWeight.Bold),
                color = if (session.isActive) palette.accent else palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(AppShapes.pill)
                    .background(palette.accentSoft)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (session.isActive) "LIVE" else if (isExpanded) "HIDE" else "GRAPH",
                    style = InstrumentTypography.labelCaps,
                    color = palette.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "$startStr  ·  ${actualMin}m actual vs $estStr",
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Avg ${BatteryMath.formatWatts(session.avgWatts)}W  ·  Peak ${BatteryMath.formatWatts(session.peakWatts)}W",
                style = InstrumentTypography.metricSubValue,
                color = palette.inkPrimary
            )
            Text(
                text = "Max ${BatteryMath.formatTemp(session.maxTempCelsius)}",
                style = InstrumentTypography.metricSubValue,
                color = if (session.maxTempCelsius >= 42.0) palette.danger else palette.inkSecondary
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = String.format(
                Locale.UK,
                "+%.0f mAh  ·  +%.2f Wh (estimated)",
                session.mahAdded,
                session.whAdded
            ),
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary
        )

        if (isExpanded) {
            val samples by dao.observeSamplesForSession(session.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val profiles by dao.observeProfiles()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()

            if (profiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ASSIGN CHARGER PROFILE",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profiles.forEach { profile ->
                        InstrumentToggleChip(
                            label = profile.name,
                            selected = session.profileId == profile.id,
                            onClick = {
                                val nextId = if (session.profileId == profile.id) null else profile.id
                                scope.launch { dao.assignProfileToSession(session.id, nextId) }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SessionChartCanvas(samples = samples)
        }
    }
}
