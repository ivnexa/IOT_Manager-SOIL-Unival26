package com.unival.iotmanager.presentation.control

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.ui.components.InfoRow
import com.unival.iotmanager.ui.components.StatusPill
import com.unival.iotmanager.ui.theme.DangerRed
import com.unival.iotmanager.ui.theme.SuccessGreen
import com.unival.iotmanager.ui.theme.WarningAmber
import com.unival.iotmanager.ui.theme.indicatorColor
import com.unival.iotmanager.util.formatDateTime
import com.unival.iotmanager.util.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlScreen(
    viewModel: ControlViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingPumpOn by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(state.feedback) {
        val feedback = state.feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(feedback.message)
        viewModel.consumeFeedback()
    }

    val telemetry = state.snapshot?.telemetry
    val control = state.snapshot?.control
    val settings = state.snapshot?.settings
    val pumpOn = telemetry?.pumpStatus == true
    val online = state.connection == ConnectionStatus.ONLINE
    val canControl = online && !state.protection.active && !state.isCommandInProgress

    Scaffold(
        topBar = { TopAppBar(title = { Text("Kontrol Pompa") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Status Pompa Aktual",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            StatusPill(
                                text = state.connection.label,
                                color = state.connection.indicatorColor(),
                            )
                        }
                        Text(
                            text = if (pumpOn) "ON" else "OFF",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (pumpOn) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Status ini berasal dari relay/ESP8266, bukan dari perintah aplikasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HorizontalDivider()
                        InfoRow(
                            label = "Update terakhir",
                            value = formatRelativeTime(telemetry?.lastUpdate, state.now),
                        )
                        val sensorMoisture = telemetry?.soilMoisture
                        InfoRow(
                            label = "Sensor",
                            value = when {
                                telemetry?.sensorValid == false -> "Tidak valid"
                                sensorMoisture != null ->
                                    "${sensorMoisture.toInt()}% (ADC ${telemetry.rawSensor ?: "-"})"
                                else -> "Belum ada data"
                            },
                            valueColor = if (telemetry?.sensorValid == false) WarningAmber else SuccessGreen,
                        )
                    }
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
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Proteksi Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = state.protection.reason
                                    ?: "Pompa tidak dapat diaktifkan sampai kondisi aman.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            state.error?.let { errorMsg ->
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Gagal Memuat Data",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Mode Operasi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PumpMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = control?.mode == mode,
                                    onClick = { viewModel.setMode(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                        Text(
                            text = if (control?.mode == PumpMode.MANUAL) {
                                "Mode manual: pompa mengikuti perintah pengguna, kecuali proteksi " +
                                    "keamanan di ESP8266 aktif."
                            } else {
                                "Mode otomatis: ESP8266 menyalakan pompa saat kelembapan ≤ " +
                                    "${settings?.dryThreshold ?: 30}% dan mematikannya saat ≥ " +
                                    "${settings?.wetThreshold ?: 60}% (hysteresis)."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Kontrol Manual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Perintah akan dikirim sebagai mode MANUAL dan menunggu " +
                                "konfirmasi (acknowledgement) dari ESP8266.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { pendingPumpOn = true },
                            enabled = canControl && !pumpOn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SuccessGreen,
                            ),
                        ) {
                            if (state.isCommandInProgress) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text("Nyalakan Pompa", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { pendingPumpOn = false },
                            enabled = canControl && pumpOn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = DangerRed,
                            ),
                        ) {
                            Text("Matikan Pompa", fontWeight = FontWeight.SemiBold)
                        }
                        if (!online) {
                            Text(
                                text = "Perangkat offline. Perintah tidak dapat dikirim.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else if (state.protection.active) {
                            Text(
                                text = "Kontrol manual dinonaktifkan selama proteksi aktif.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Perintah Terakhir",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val command = control?.command
                        if (command == null) {
                            Text(
                                text = "Belum ada perintah manual yang dikirim.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            InfoRow(
                                label = "Aksi",
                                value = if (command.pumpOn) "NYALAKAN" else "MATIKAN",
                            )
                            InfoRow(label = "Status perintah", value = command.status)
                            InfoRow(
                                label = "Dikirim",
                                value = formatDateTime(command.issuedAt),
                            )
                            val ack = control.commandAck
                            InfoRow(
                                label = "Konfirmasi ESP8266",
                                value = when {
                                    ack == null -> "Menunggu konfirmasi"
                                    ack.id != command.id -> "Belum ada untuk perintah ini"
                                    ack.success -> "Berhasil dijalankan"
                                    else -> "Ditolak"
                                },
                                valueColor = when {
                                    ack == null -> WarningAmber
                                    ack.id != command.id -> WarningAmber
                                    ack.success -> SuccessGreen
                                    else -> DangerRed
                                },
                            )
                            if (ack != null && ack.id == command.id && !ack.message.isNullOrBlank()) {
                                InfoRow(label = "Pesan perangkat", value = ack.message.orEmpty())
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Batas & Proteksi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        InfoRow(
                            label = "Pompa menyala saat ≤",
                            value = "${settings?.dryThreshold ?: 30}%",
                        )
                        InfoRow(
                            label = "Pompa mati saat ≥",
                            value = "${settings?.wetThreshold ?: 60}%",
                        )
                        InfoRow(
                            label = "Durasi maksimum",
                            value = "${settings?.maxPumpDuration ?: 30} menit",
                        )
                        Text(
                            text = "Semua aturan proteksi dijalankan di ESP8266, termasuk saat " +
                                "aplikasi Android ditutup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    pendingPumpOn?.let { turnOn ->
        AlertDialog(
            onDismissRequest = { pendingPumpOn = null },
            title = {
                Text(if (turnOn) "Nyalakan pompa?" else "Matikan pompa?")
            },
            text = {
                Text(
                    if (turnOn) {
                        "Pompa akan menyala sampai dimatikan, mencapai batas kelembapan, " +
                            "atau durasi maksimum tercapai."
                    } else {
                        "Pompa akan dimatikan melalui perintah manual ke ESP8266."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setPump(turnOn)
                        pendingPumpOn = null
                    },
                ) {
                    Text(if (turnOn) "Ya, nyalakan" else "Ya, matikan")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPumpOn = null }) {
                    Text("Batal")
                }
            },
        )
    }
}
