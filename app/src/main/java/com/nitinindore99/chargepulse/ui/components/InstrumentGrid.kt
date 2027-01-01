package com.nitinindore99.chargepulse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette

@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalInstrumentPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.card)
            .background(if (subtle) palette.surfaceSubtle else palette.surface)
            .border(1.dp, palette.gridLine, AppShapes.card)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GridHairline() {
    val palette = LocalInstrumentPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.gridLine)
    )
}

@Composable
fun RowScope.InstrumentCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subValue: String? = null,
    valueColor: Color? = null
) {
    val palette = LocalInstrumentPalette.current
    Column(
        modifier = modifier
            .weight(1f)
            .clip(AppShapes.tile)
            .background(palette.surfaceSubtle)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = InstrumentTypography.labelCaps,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = InstrumentTypography.metricValue,
            color = valueColor ?: palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (subValue != null) {
            Text(
                text = subValue,
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun InstrumentSectionHeader(
    title: String,
    rightTag: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = InstrumentTypography.labelCaps,
            color = palette.inkSecondary,
            modifier = Modifier.weight(1f)
        )
        if (rightTag != null) {
            Box(
                modifier = Modifier
                    .clip(AppShapes.pill)
                    .background(palette.accentSoft)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = rightTag.uppercase(),
                    style = InstrumentTypography.labelCaps,
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
fun InstrumentToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    Box(
        modifier = modifier
            .clip(AppShapes.pill)
            .border(1.dp, if (selected) palette.accent else palette.gridLine, AppShapes.pill)
            .background(if (selected) palette.accent else palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = InstrumentTypography.labelCaps.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (selected) palette.onAccent else palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
