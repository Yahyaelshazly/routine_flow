package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CompletionRecord
import com.example.ui.HeatmapDay
import com.example.ui.MainUiState
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.RoutineFlowThemeTokens

@Composable
fun StatsScreen(
    uiState: MainUiState,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val extra = RoutineFlowThemeTokens.extraColors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("stats_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 4 KPI Cards in 2x2 Grid
        item(key = "kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = strings.kpiStreak,
                        value = "${uiState.streakCount} 🔥",
                        valueColor = extra.streakText,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_streak")
                    )
                    KpiCard(
                        label = strings.kpiCompleted,
                        value = uiState.totalCompletedCount.toString(),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_completed")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = strings.kpiMinutes,
                        value = uiState.totalFocusMinutes.toString(),
                        valueColor = extra.accentText,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_minutes")
                    )
                    KpiCard(
                        label = strings.kpiToday,
                        value = uiState.doneTodayCount.toString(),
                        valueColor = extra.success,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_today")
                    )
                }
            }
        }

        // 28-Day Activity Heatmap Panel
        item(key = "heatmap_panel") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heatmap_panel"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.heatmapTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val weeks = uiState.heatmapDays.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                week.forEach { day ->
                                    HeatmapCell(
                                        day = day,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Completion Log Panel
        item(key = "history_panel") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_panel"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.historyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (uiState.history.isEmpty()) {
                        Text(
                            text = strings.noHistory,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    } else {
                        val recent = uiState.history.take(20)
                        recent.forEachIndexed { index, record ->
                            CompletionLogRow(record = record, strings = strings)
                            if (index < recent.lastIndex) {
                                HorizontalDivider(color = extra.border)
                            }
                        }
                    }
                }
            }
        }

        item(key = "stats_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val extra = RoutineFlowThemeTokens.extraColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extra.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            )
        }
    }
}

@Composable
private fun HeatmapCell(
    day: HeatmapDay,
    modifier: Modifier = Modifier
) {
    val extra = RoutineFlowThemeTokens.extraColors
    val bgColor = when (day.level) {
        3 -> extra.heatLevel3
        2 -> extra.heatLevel2
        1 -> extra.heatLevel1
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (day.level > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.dayNumber,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CompletionLogRow(
    record: CompletionRecord,
    strings: AppStrings
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${record.emoji} ${record.routineName}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = record.dateKey,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = strings.plannedVsActualFormatter(record.plannedMinutes, record.actualMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
