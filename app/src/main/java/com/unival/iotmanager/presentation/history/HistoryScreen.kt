package com.unival.iotmanager.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unival.iotmanager.data.model.HistoryRange
import com.unival.iotmanager.data.model.PumpEvent
import com.unival.iotmanager.data.model.PumpEventType
import com.unival.iotmanager.ui.components.EmptyState
import com.unival.iotmanager.ui.components.ErrorBanner
import com.unival.iotmanager.ui.components.MoistureLineChart
import com.unival.iotmanager.ui.components.StatusPill
import com.unival.iotmanager.ui.theme.DangerRed
import com.unival.iotmanager.ui.theme.SuccessGreen
import com.unival.iotmanager.ui.theme.indicatorColor
import com.unival.iotmanager.util.formatDateTime
import com.unival.iotmanager.util.formatDurationSeconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dryThreshold = 30
    val wetThreshold = 60
    val timePattern = if (state.range == HistoryRange.TODAY) "HH:mm" else "dd MMM HH:mm"

    Scaffold(
        topBar = { TopAppBar(title = { Text("Riwayat") }) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryRange.entries.forEach { range ->
                        FilterChip(
                            selected = state.range == range,
                            onClick = { viewModel.selectRange(range) },
                            label = { Text(range.label) },
                        )
                    }
                }
            }

            state.error?.let { error ->
                item {
                    ErrorBanner(message = error)
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Grafik Kelembapan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = state.range.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoistureLineChart(
                            readings = state.data.sensorReadings,
                            dryThreshold = dryThreshold,
                            wetThreshold = wetThreshold,
                            timePattern = timePattern,
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Riwayat Aktivitas Pompa",
                    count = state.data.pumpEvents.size,
                )
            }

            if (state.data.pumpEvents.isEmpty()) {
                item {
                    EmptyState(
                        title = "Belum ada aktivitas pompa",
                        message = "Aktivitas penyalaan dan pematian pompa akan muncul di sini.",
                    )
                }
            } else {
                itemsIndexed(
                    items = state.data.pumpEvents.take(60),
                    key = { index, event -> "pump-$index-${event.timestamp}" },
                ) { _, event ->
                    PumpEventRow(event)
                }
            }

            item {
                SectionHeader(
                    title = "Pembacaan Sensor",
                    count = state.data.sensorReadings.size,
                )
            }

            if (state.data.sensorReadings.isEmpty()) {
                item {
                    EmptyState(
                        title = "Belum ada data sensor",
                        message = "ESP8266 belum menyimpan pembacaan pada periode ini.",
                    )
                }
            } else {
                itemsIndexed(
                    items = state.data.sensorReadings.asReversed().take(100),
                    key = { index, reading -> "sensor-$index-${reading.timestamp}" },
                ) { index, reading ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatDateTime(reading.timestamp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${reading.soilMoisture.toInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (reading.soilMoisture < dryThreshold.toDouble()) {
                                        DangerRed
                                    } else if (reading.soilMoisture > wetThreshold.toDouble()) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        SuccessGreen
                                    },
                                )
                            }
                            Text(
                                text = "ADC mentah: ${reading.rawSensor ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (index < state.data.sensorReadings.size - 1) {
                        HorizontalDivider()
                    }
                }
            }

            item {
                Text(
                    text = "Data dibatasi maksimal 300 pembacaan per periode agar aplikasi tetap ringan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "$count data",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PumpEventRow(event: PumpEvent) {
    val color = if (event.event == PumpEventType.ON) SuccessGreen else MaterialTheme.colorScheme.secondary
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(text = event.event.label, color = color)
                Text(
                    text = formatDateTime(event.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Mode: ${event.mode.label}",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (event.durationSeconds != null && event.durationSeconds > 0) {
                Text(
                    text = "Durasi penyiraman: ${formatDurationSeconds(event.durationSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!event.reason.isNullOrBlank()) {
                Text(
                    text = "Keterangan: ${event.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
