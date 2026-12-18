package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskConfigEntity
import com.example.data.local.TuningDatasetEntity
import com.example.data.local.TuningJobEntity
import com.example.data.prefs.AssistanceJobType
import com.example.engine.TelemetrySnapshot
import com.example.ui.components.SparklineChart

@Composable
fun TuneScreen(
    activeJobType: AssistanceJobType,
    taskConfigs: List<TaskConfigEntity>,
    datasets: List<TuningDatasetEntity>,
    jobs: List<TuningJobEntity>,
    telemetry: TelemetrySnapshot,
    onCreateDataset: (String, String, String) -> Unit,
    onLaunchJob: (String, String, String, Int, Float, Int, String) -> Unit,
    onDeployJob: (TuningJobEntity, String?) -> Unit,
    onUpdateTaskConfig: (TaskConfigEntity) -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = LoRA & Dataset, 1 = Prompt & Quant, 2 = Jobs & Checkpoints

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf("LoRA & Data", "Prompt & Quant", "Jobs & Ckpts").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = modeTab == idx,
                    onClick = { modeTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 3),
                    modifier = Modifier.testTag("tune_tab_$idx")
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        when (modeTab) {
            0 -> LoraAndDatasetPane(
                datasets = datasets,
                telemetry = telemetry,
                onCreateDataset = onCreateDataset,
                onLaunchJob = { name, ds, rank, epochs, quant ->
                    onLaunchJob(name, "LORA_ADAPTER", ds, rank, 0.0002f, epochs, quant)
                    modeTab = 2
                }
            )

            1 -> PromptAndQuantPane(
                activeJobType = activeJobType,
                taskConfig = taskConfigs.find { it.jobType == activeJobType.name },
                onSaveConfig = onUpdateTaskConfig
            )

            else -> JobsAndCheckpointsPane(
                jobs = jobs,
                onLaunchCheckpointJob = {
                    onLaunchJob(
                        "Checkpoint-Snapshot-${System.currentTimeMillis() % 1000}",
                        "CHECKPOINT_JOB",
                        datasets.firstOrNull()?.name ?: "local.jsonl",
                        8,
                        0.00015f,
                        2,
                        "Q4_K_M"
                    )
                },
                onDeployJob = onDeployJob
            )
        }
    }
}

@Composable
private fun LoraAndDatasetPane(
    datasets: List<TuningDatasetEntity>,
    telemetry: TelemetrySnapshot,
    onCreateDataset: (String, String, String) -> Unit,
    onLaunchJob: (String, String, Int, Int, String) -> Unit
) {
    var jobName by remember { mutableStateOf("LocalForge-LoRA-Adapter") }
    var selectedDataset by remember(datasets) { mutableStateOf(datasets.firstOrNull()?.name ?: "kotlin-compose-offline-patterns.jsonl") }
    var loraRank by remember { mutableIntStateOf(8) }
    var epochs by remember { mutableIntStateOf(3) }
    var quantProfile by remember { mutableStateOf("Q4_K_M") }

    var newDsName by remember { mutableStateOf("") }
    var newDsSamples by remember { mutableStateOf("{\"instruction\":\"Build offline canvas HUD\",\"output\":\"ctx.fillText(...)\"}") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("On-Device LoRA Fine-Tuning", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Thermal Guardrail Active: Auto-pauses if battery >= 43°C (Current: ${telemetry.batteryTempC}°C, ${telemetry.batteryPct}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = jobName,
                        onValueChange = { jobName = it },
                        label = { Text("Adapter Job Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Dataset:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        datasets.forEach { ds ->
                            FilterChip(
                                selected = selectedDataset == ds.name,
                                onClick = { selectedDataset = ds.name },
                                label = { Text("${ds.name} (${ds.sampleCount})") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("LoRA Rank:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(4, 8, 16).forEach { r ->
                                FilterChip(selected = loraRank == r, onClick = { loraRank = r }, label = { Text("r=$r") })
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quantization:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("INT4", "Q4_K_M", "Q8_0").forEach { q ->
                                FilterChip(selected = quantProfile == q, onClick = { quantProfile = q }, label = { Text(q) })
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Epochs:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2, 3, 5).forEach { e ->
                                FilterChip(selected = epochs == e, onClick = { epochs = e }, label = { Text("${e}ep") })
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onLaunchJob(jobName, selectedDataset, loraRank, epochs, quantProfile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tune_start_lora_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Local LoRA Training Job")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Dataset Builder (JSONL Offline)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newDsName,
                        onValueChange = { newDsName = it },
                        label = { Text("New Dataset Name (.jsonl)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newDsSamples,
                        onValueChange = { newDsSamples = it },
                        label = { Text("Instruction / Output Lines") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (newDsName.isNotBlank()) {
                                onCreateDataset(newDsName, "Custom", newDsSamples)
                                selectedDataset = newDsName
                                newDsName = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Local Dataset")
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptAndQuantPane(
    activeJobType: AssistanceJobType,
    taskConfig: TaskConfigEntity?,
    onSaveConfig: (TaskConfigEntity) -> Unit
) {
    val cfg = taskConfig ?: return
    var systemPrompt by remember(cfg.jobType, cfg.systemPrompt) { mutableStateOf(cfg.systemPrompt) }
    var temperature by remember(cfg.jobType, cfg.temperature) { mutableFloatStateOf(cfg.temperature) }
    var topK by remember(cfg.jobType, cfg.topK) { mutableFloatStateOf(cfg.topK.toFloat()) }
    var quant by remember(cfg.jobType, cfg.quantizationPreference) { mutableStateOf(cfg.quantizationPreference) }
    var backend by remember(cfg.jobType, cfg.backend) { mutableStateOf(cfg.backend) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Prompt & Quantization Tuner (${activeJobType.displayName})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text("System Instruction") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Temperature: ${String.format("%.2f", temperature)}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0.05f..1.2f)
                    Text("Top-K: ${topK.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = topK, onValueChange = { topK = it }, valueRange = 4f..64f)

                    Text("Weight Quantization Profile:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("INT4", "Q4_K_M", "Q8_0", "FP16").forEach { q ->
                            FilterChip(selected = quant == q, onClick = { quant = q }, label = { Text(q) })
                        }
                    }

                    Text("Compute Delegate:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CPU", "GPU").forEach { b ->
                            FilterChip(selected = backend == b, onClick = { backend = b }, label = { Text(b) })
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveConfig(
                                cfg.copy(
                                    systemPrompt = systemPrompt,
                                    temperature = temperature,
                                    topK = topK.toInt(),
                                    quantizationPreference = quant,
                                    backend = backend
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply Prompt & Quantization Profile")
                    }
                }
            }
        }
    }
}

@Composable
private fun JobsAndCheckpointsPane(
    jobs: List<TuningJobEntity>,
    onLaunchCheckpointJob: () -> Unit,
    onDeployJob: (TuningJobEntity, String?) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onLaunchCheckpointJob,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Run New Checkpoint Verification Job")
            }
        }
        items(jobs, key = { it.id }) { job ->
            val lossValues = remember(job.lossHistoryCsv) {
                job.lossHistoryCsv.split(",").mapNotNull { it.toFloatOrNull() }
            }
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(job.jobName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${job.tuningMode} • r=${job.loraRank} • ${job.quantProfile} • Loss: ${String.format("%.3f", job.currentLoss)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = job.status,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { job.progressPct / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (lossValues.size >= 2) {
                        Spacer(Modifier.height(8.dp))
                        SparklineChart(
                            values = lossValues,
                            lineColor = MaterialTheme.colorScheme.secondary,
                            minRange = 0f,
                            maxRange = (lossValues.maxOrNull() ?: 2f) * 1.1f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }
                    if (job.checkpointPath.isNotBlank()) {
                        Text(
                            "Checkpoint: ${job.checkpointPath}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onDeployJob(job, null) },
                        enabled = job.status == "COMPLETED" || job.status == "DEPLOYED",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.RocketLaunch, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (job.status == "DEPLOYED") "Active in Runtime (Re-Deploy)" else "Deploy Checkpoint to Runtime")
                    }
                }
            }
        }
    }
}
