package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.ModelLogEntity
import com.example.data.repo.LogExportFormat
import com.example.engine.BenchmarkProgressState
import com.example.engine.BenchmarkSuiteType
import com.example.engine.TelemetrySnapshot
import com.example.ui.components.RadialTelemetryGauge
import com.example.ui.components.SparklineChart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonitorScreen(
    telemetry: TelemetrySnapshot,
    benchmarks: List<BenchmarkRunEntity>,
    benchmarkProgress: BenchmarkProgressState,
    logs: List<ModelLogEntity>,
    onRunBenchmark: (BenchmarkSuiteType) -> Unit,
    onRunAllBenchmarks: () -> Unit,
    onExportLogsToUri: (Uri, LogExportFormat) -> Unit,
    onShareLogs: (LogExportFormat) -> Unit,
    onClearLogs: () -> Unit
) {
    var selectedLogFilter by remember { mutableStateOf("ALL") }
    var exportFormat by remember { mutableStateOf(LogExportFormat.JSON) }
    val sdf = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) onExportLogsToUri(uri, exportFormat)
    }

    val filteredLogs = remember(logs, selectedLogFilter) {
        if (selectedLogFilter == "ALL") logs else logs.filter { it.category == selectedLogFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Battery & RAM Gauges + Sparklines
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Live Phone Telemetry", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RadialTelemetryGauge(
                            valueFraction = telemetry.ramUsedPct,
                            centerLabel = "${(telemetry.ramUsedPct * 100).toInt()}%",
                            caption = "RAM ${telemetry.usedRamMb}/${telemetry.totalRamMb}MB",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        RadialTelemetryGauge(
                            valueFraction = telemetry.batteryPct / 100f,
                            centerLabel = "${telemetry.batteryPct}%",
                            caption = "${telemetry.batteryTempC}°C • ${telemetry.batteryStatusLabel}",
                            accentColor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "App Heap: ${telemetry.appHeapUsedMb}/${telemetry.appHeapMaxMb} MB • Native Heap: ${telemetry.nativeHeapMb} MB • Voltage: ${telemetry.batteryVoltageMv} mV • Active: ${telemetry.activeBackend}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("RAM Utilization History", style = MaterialTheme.typography.labelMedium)
                    SparklineChart(
                        values = telemetry.ramHistoryPct,
                        lineColor = MaterialTheme.colorScheme.primary,
                        minRange = 0f,
                        maxRange = 1f
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Battery Thermal Trend (°C)", style = MaterialTheme.typography.labelMedium)
                    SparklineChart(
                        values = telemetry.batteryHistoryTempC,
                        lineColor = MaterialTheme.colorScheme.secondary,
                        minRange = 20f,
                        maxRange = 50f
                    )
                }
            }
        }

        // Diverse Benchmark Suite Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Diverse On-Device Benchmarks", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Test LLM tok/s, 4K KV context, Low-RAM tiled image, tool latency, and thermal stability",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.Speed, null, tint = MaterialTheme.colorScheme.primary)
                    }

                    if (benchmarkProgress.isRunning) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { benchmarkProgress.progressPct },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            benchmarkProgress.statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRunAllBenchmarks,
                        enabled = !benchmarkProgress.isRunning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_all_benchmarks_btn")
                    ) {
                        Text("Run All 5 Benchmark Suites")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BenchmarkSuiteType.entries.forEach { suite ->
                            OutlinedButton(
                                onClick = { onRunBenchmark(suite) },
                                enabled = !benchmarkProgress.isRunning,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("bench_btn_${suite.name.lowercase()}")
                            ) {
                                Text(suite.title, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (benchmarks.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        benchmarks.take(5).forEach { run ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${run.suiteType} (${run.backend})",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            "${String.format("%.1f", run.primaryMetricValue)} ${run.primaryMetricLabel} • Peak ${run.peakRamMb}MB • ${run.notes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = "${run.compositeScore}/100",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Export Model & Benchmark Logs Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Model Audit Logs & Export (${logs.size})", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = onClearLogs) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear logs")
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LogExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = exportFormat == fmt,
                                onClick = { exportFormat = fmt },
                                label = { Text(fmt.extension.uppercase()) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                saveFileLauncher.launch("localforge_logs_${System.currentTimeMillis()}.${exportFormat.extension}")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_logs_file_btn")
                        ) {
                            Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save ${exportFormat.extension.uppercase()}")
                        }
                        OutlinedButton(
                            onClick = { onShareLogs(exportFormat) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_logs_btn")
                        ) {
                            Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", "INFERENCE", "IMAGE", "BENCHMARK", "NETWORK_GATE", "FINE_TUNE", "AUTO_CONFIG").forEach { cat ->
                            FilterChip(
                                selected = selectedLogFilter == cat,
                                onClick = { selectedLogFilter = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            }
        }

        items(filteredLogs.take(50), key = { it.id }) { log ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${log.category} • ${log.modelName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${sdf.format(Date(log.timestampMs))} • ${log.status}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (log.status == "BLOCKED_AIRGAP" || log.status == "ERROR") {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${log.latencyMs}ms • Bat ${log.batteryPct}% (${log.batteryTempC}°C)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
