package com.unival.iotmanager.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unival.iotmanager.data.model.PumpEventType
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.ui.components.ErrorBanner
import com.unival.iotmanager.ui.components.InfoRow
import com.unival.iotmanager.ui.components.MoistureGauge
import com.unival.iotmanager.ui.components.MoistureLineChart
import com.unival.iotmanager.ui.components.StatusPill
import com.unival.iotmanager.ui.theme.SuccessGreen
import com.unival.iotmanager.ui.theme.WarningAmber
import com.unival.iotmanager.ui.theme.indicatorColor
import com.unival.iotmanager.util.formatDateTime
import com.unival.iotmanager.util.formatDurationSeconds
import com.unival.iotmanager.util.formatRelativeTime
import com.unival.iotmanager.util.formatTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onLogout: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val telemetry = state.snapshot?.telemetry
    val settings = state.snapshot?.settings
    val control = state.snapshot?.control
    val condition = state.condition
    val moistureColor = condition.indicatorColor()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard") },
                actions = {
                    TextButton(onClick = onLogout) {
                        Text("Keluar")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.isLoading && state.snapshot == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text(
                                text = "Menghubungkan ke Firebase...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                }
            }

            state.error?.let { error ->
                item {
                    ErrorBanner(message = error, onRetry = viewModel::refresh)
                }
            }

            if (state.protection.active) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Proteksi Pompa Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = state.protection.reason ?: "Pompa dihentikan oleh perangkat.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            item {
                DashboardCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Kelembapan Tanah",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        StatusPill(
                            text = state.connection.label,
                            color = state.connection.indicatorColor(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MoistureGauge(
                            value = telemetry?.soilMoisture,
                            condition = condition,
                        )
                    }
                    Text(
                        text = condition?.description
                            ?: "Menunggu pembacaan sensor dari ESP8266.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (condition != null) moistureColor
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    InfoRow(
                        label = "Nilai ADC mentah",
                        value = telemetry?.rawSensor?.toString() ?: "-",
                    )
                    InfoRow(
                        label = "Validitas sensor",
                        value = if (telemetry?.sensorValid != false) "Valid" else "Tidak valid",
                        valueColor = if (telemetry?.sensorValid != false) SuccessGreen else WarningAmber,
                    )
                    InfoRow(
                        label = "Update terakhir",
                        value = formatRelativeTime(telemetry?.lastUpdate, state.now) +
                            "  •  " + formatTime(telemetry?.lastUpdate),
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MetricCard(
                        title = "Status Pompa",
                        value = if (telemetry?.pumpStatus == true) "ON" else "OFF",
                        subtitle = "Status aktual perangkat",
                        valueColor = if (telemetry?.pumpStatus == true) SuccessGreen
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        title = "Mode",
                        value = control?.mode?.label ?: "Otomatis",
                        subtitle = if (state.connection == ConnectionStatus.ONLINE) {
                            "Mode aktif perangkat"
                        } else {
                            "Perangkat offline"
                        },
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                DashboardCard {
                    Text(
                        text = "Grafik Kelembapan Hari Ini",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    MoistureLineChart(
                        readings = state.history.sensorReadings,
                        dryThreshold = settings?.dryThreshold ?: 30,
                        wetThreshold = settings?.wetThreshold ?: 60,
                    )
                    Text(
                        text = "Garis putus-putus merah = batas kering (${settings?.dryThreshold ?: 30}%), " +
                            "hijau = batas basah (${settings?.wetThreshold ?: 60}%).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                DashboardCard {
                    Text(
                        text = "Aktivitas Penyiraman Terakhir",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val event = state.lastPumpEvent
                    if (event == null) {
                        Text(
                            text = "Belum ada aktivitas penyiraman yang tercatat hari ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = event.event.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (event.event == PumpEventType.ON) {
                                    SuccessGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = formatDateTime(event.timestamp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InfoRow(label = "Mode saat itu", value = event.mode.label)
                        if (event.durationSeconds != null && event.durationSeconds > 0) {
                            InfoRow(
                                label = "Durasi penyiraman",
                                value = formatDurationSeconds(event.durationSeconds),
                            )
                        }
                        if (!event.reason.isNullOrBlank()) {
                            InfoRow(label = "Keterangan", value = event.reason.orEmpty())
                        }
                    }
                }
            }

            item {
                DashboardCard {
                    Text(
                        text = "Informasi Perangkat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    InfoRow(label = "ID Perangkat", value = state.snapshot?.deviceId ?: "-")
                    InfoRow(
                        label = "Koneksi",
                        value = state.connection.label,
                        valueColor = state.connection.indicatorColor(),
                    )
                    InfoRow(
                        label = "Interval sensor",
                        value = "${settings?.sensorInterval ?: 5} detik",
                    )
                    InfoRow(
                        label = "Durasi maks. pompa",
                        value = "${settings?.maxPumpDuration ?: 30} menit",
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
