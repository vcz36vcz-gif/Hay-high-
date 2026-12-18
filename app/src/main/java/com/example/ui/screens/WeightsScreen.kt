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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import com.example.data.local.LocalModelEntity
import com.example.data.local.TaskConfigEntity
import com.example.data.prefs.AssistanceJobType
import com.example.data.prefs.ForgeSettings
import com.example.engine.DeviceHardwareProfile

@Composable
fun WeightsScreen(
    settings: ForgeSettings,
    deviceProfile: DeviceHardwareProfile,
    models: List<LocalModelEntity>,
    taskConfigs: List<TaskConfigEntity>,
    downloadProgress: Map<String, Float>,
    onImportSafModel: (Uri) -> Unit,
    onDownloadCatalogModel: (LocalModelEntity) -> Unit,
    onActivateModel: (LocalModelEntity) -> Unit,
    onDeleteModel: (LocalModelEntity) -> Unit,
    onAutoConfigureDevice: () -> Unit,
    onSelectJobPreset: (AssistanceJobType) -> Unit
) {
    var inspectedModel by remember { mutableStateOf<LocalModelEntity?>(null) }

    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSafModel(uri)
    }

    val activeTaskConfig = taskConfigs.find { it.jobType == settings.activeJobType.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Device Hardware Profiler & Auto-Configurator Card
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
                            Text("Phone Hardware & Task Auto-Config", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${deviceProfile.deviceName} • ${deviceProfile.tier.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(Icons.Filled.Memory, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Total RAM: ${deviceProfile.totalRamMb} MB • Free: ${deviceProfile.availRamMb} MB • Safe AI Budget: ${deviceProfile.safeModelBudgetMb} MB • ${deviceProfile.cpuCores} Cores (${deviceProfile.socAbi}) • OpenCL GPU: ${if (deviceProfile.hasOpenClGpu) "Detected" else "CPU"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistanceJobType.entries.forEach { job ->
                            FilterChip(
                                selected = settings.activeJobType == job,
                                onClick = { onSelectJobPreset(job) },
                                label = { Text(job.shortLabel) }
                            )
                        }
                    }
                    if (activeTaskConfig != null) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Task Profile: ${settings.activeJobType.displayName}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "Backend: ${activeTaskConfig.backend} • Threads: ${activeTaskConfig.cpuThreads} • Ctx: ${activeTaskConfig.contextLength} • Quant: ${activeTaskConfig.quantizationPreference} • Temp: ${activeTaskConfig.temperature}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activeTaskConfig.autoConfiguredReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAutoConfigureDevice,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weights_auto_configure_btn")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Tune All Tasks")
                        }
                        OutlinedButton(
                            onClick = { safPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weights_import_saf_btn")
                        ) {
                            Icon(Icons.Filled.FileOpen, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Weights")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Local Model Weights Inventory (${models.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(models, key = { it.id }) { model ->
            val fitsRam = model.estimatedRamMb <= deviceProfile.safeModelBudgetMb
            val dlPct = downloadProgress[model.id]
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (model.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                model.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${model.modality} • ${model.format} • ${model.quantization} • ${model.fileSizeBytes / (1024 * 1024)} MB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (model.isActive) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (fitsRam) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (fitsRam) {
                                    "Fits RAM (~${model.estimatedRamMb}MB)"
                                } else {
                                    "High RAM (~${model.estimatedRamMb}MB • Use Low-RAM Mode)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fitsRam) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (model.loraAdapterName.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "LoRA: ${model.loraAdapterName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (dlPct != null) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { dlPct }, modifier = Modifier.fillMaxWidth())
                        Text(
                            "Downloading weights (${(dlPct * 100).toInt()}%)...",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (model.isDownloaded) {
                            Button(
                                onClick = { onActivateModel(model) },
                                enabled = !model.isActive,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (model.isActive) "Active" else "Load & Activate")
                            }
                        } else {
                            Button(
                                onClick = { onDownloadCatalogModel(model) },
                                enabled = settings.onlineEnabled && dlPct == null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (settings.onlineEnabled) Icons.Filled.CloudDownload else Icons.Filled.Lock,
                                    null,
                                    Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (settings.onlineEnabled) "Download Weights" else "Unlock Online to Fetch")
                            }
                        }

                        IconButton(onClick = { inspectedModel = model }) {
                            Icon(Icons.Filled.Info, contentDescription = "Inspect model tensors")
                        }
                        if (model.source != "BUILTIN" && model.isDownloaded) {
                            IconButton(onClick = { onDeleteModel(model) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove local weight file")
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedModel?.let { m ->
        AlertDialog(
            onDismissRequest = { inspectedModel = null },
            title = { Text("Weight & Tensor Inspector") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Model: ${m.displayName}", style = MaterialTheme.typography.titleSmall)
                    Text("Source: ${m.source} • Format: ${m.format}", style = MaterialTheme.typography.bodySmall)
                    Text("Quantization: ${m.quantization} • Params: ${m.parameterBillions}B", style = MaterialTheme.typography.bodySmall)
                    Text("Estimated Peak RAM: ${m.estimatedRamMb} MB (Device Safe Budget: ${deviceProfile.safeModelBudgetMb} MB)", style = MaterialTheme.typography.bodySmall)
                    Text("SHA-256 Prefix: ${m.sha256Prefix}", style = MaterialTheme.typography.labelSmall)
                    if (m.filePath.isNotBlank()) {
                        Text("Path: ${m.filePath}", style = MaterialTheme.typography.labelSmall)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = m.tensorSummaryJson,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedModel = null }) { Text("Close") }
            }
        )
    }
}
