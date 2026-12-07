package com.unival.iotmanager.presentation.settings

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.util.AppConstants

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Pengaturan") }) },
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
                SettingsCard(title = "Batas Kelembapan") {
                    Text(
                        text = "Batas bawah menyalakan pompa, batas atas mematikannya. " +
                            "Nilai batas atas harus lebih besar daripada batas bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NumberField(
                        value = state.dryThreshold,
                        onValueChange = viewModel::updateDryThreshold,
                        label = "Batas kering (%)",
                        error = state.errors["dryThreshold"],
                        enabled = !state.isLoading && !state.isSaving,
                    )
                    NumberField(
                        value = state.wetThreshold,
                        onValueChange = viewModel::updateWetThreshold,
                        label = "Batas basah (%)",
                        error = state.errors["wetThreshold"],
                        enabled = !state.isLoading && !state.isSaving,
                    )
                }
            }

            item {
                SettingsCard(title = "Pompa & Sensor") {
                    NumberField(
                        value = state.maxPumpDuration,
                        onValueChange = viewModel::updateMaxPumpDuration,
                        label = "Durasi maksimum pompa (menit)",
                        error = state.errors["maxPumpDuration"],
                        enabled = !state.isLoading && !state.isSaving,
                    )
                    NumberField(
                        value = state.sensorInterval,
                        onValueChange = viewModel::updateSensorInterval,
                        label = "Interval pembacaan sensor (detik)",
                        error = state.errors["sensorInterval"],
                        enabled = !state.isLoading && !state.isSaving,
                    )
                    Text(
                        text = "Pompa otomatis berhenti ketika durasi maksimum tercapai, " +
                            "meskipun kelembapan belum mencapai batas atas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SettingsCard(title = "Mode Operasi") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PumpMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.mode == mode,
                                onClick = { viewModel.updateMode(mode) },
                                label = { Text(mode.label) },
                                enabled = !state.isLoading && !state.isSaving,
                            )
                        }
                    }
                    Text(
                        text = if (state.mode == PumpMode.AUTO) {
                            "ESP8266 mengendalikan pompa berdasarkan ambang kelembapan (hysteresis)."
                        } else {
                            "ESP8266 mengikuti perintah manual pengguna, dengan proteksi tetap aktif."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Button(
                    onClick = viewModel::save,
                    enabled = !state.isLoading && !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Simpan Pengaturan", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Sinkronisasi Firebase",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Pengaturan disimpan pada node /devices/${AppConstants.DEVICE_ID}/settings " +
                                "dan mode pada /devices/${AppConstants.DEVICE_ID}/control. ESP8266 membaca node " +
                                "tersebut secara berkala, sehingga perubahan berlaku tanpa " +
                                "memperbarui firmware.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.isEmpty() || input.all { it.isDigit() }) {
                onValueChange(input)
            }
        },
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        isError = error != null,
        supportingText = if (error != null) {
            { Text(error) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
