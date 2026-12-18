package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_models")
data class LocalModelEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val modality: String,       // TEXT_LLM, IMAGE_GEN, VISION, CODE
    val source: String,         // BUILTIN, IMPORTED_SAF, DOWNLOADED
    val format: String,         // LITERTLM, TFLITE, GGUF, BUILTIN
    val filePath: String,       // Empty for builtin; absolute path inside filesDir for imported/downloaded
    val fileSizeBytes: Long,
    val quantization: String,   // INT4, Q4_K_M, Q8_0, FP16
    val parameterBillions: Float,
    val estimatedRamMb: Int,
    val sha256Prefix: String,
    val tensorSummaryJson: String,
    val downloadUrl: String = "",
    val isDownloaded: Boolean = true,
    val isActive: Boolean = false,
    val loraAdapterName: String = "",
    val systemPromptOverride: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_configs")
data class TaskConfigEntity(
    @PrimaryKey val jobType: String, // CODING_IDE, TOOL_AGENT, FAST_QA, CREATIVE_REASONING, IMAGE_SYNTHESIS
    val boundModelId: String,
    val backend: String,             // CPU, GPU, AUTO
    val cpuThreads: Int,
    val contextLength: Int,
    val temperature: Float,
    val topK: Int,
    val topP: Float,
    val quantizationPreference: String,
    val systemPrompt: String,
    val lowRamSequentialOffload: Boolean,
    val lowRamTiledRendering: Boolean,
    val lowRamTileSizePx: Int,
    val targetUpscalePx: Int,
    val useCompactRgb565: Boolean,
    val autoConfiguredReason: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "benchmark_runs")
data class BenchmarkRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val suiteType: String,     // LLM_SPEED, LONG_CONTEXT, IMAGE_TILED_LOW_RAM, TOOL_LATENCY, THERMAL_SUSTAINED
    val modelId: String,
    val modelName: String,
    val backend: String,
    val deviceTier: String,
    val primaryMetricLabel: String,
    val primaryMetricValue: Float,
    val ttftMs: Long,
    val peakRamMb: Int,
    val tempDeltaC: Float,
    val batteryDeltaPct: Int,
    val compositeScore: Int,
    val notes: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // USER, ASSISTANT, TOOL
    val content: String,
    val modelName: String,
    val jobType: String,
    val toolName: String? = null,
    val toolPayload: String? = null,
    val attachedImageUri: String? = null,
    val tokensPerSec: Float = 0f,
    val tokenCount: Int = 0,
    val latencyMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "generated_images")
data class GeneratedImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val stylePreset: String,
    val modelName: String,
    val filePath: String,
    val widthPx: Int,
    val heightPx: Int,
    val steps: Int,
    val seed: Long,
    val lowRamTiled: Boolean,
    val tileSizePx: Int,
    val peakRamMb: Int,
    val generationMs: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "ide_projects")
data class IdeProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetType: String, // CANVAS_GAME, KOTLIN_COMPOSE
    val templateTag: String,
    val description: String,
    val lastBuildStatus: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "ide_files")
data class IdeFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val fileName: String,
    val language: String, // HTML, JS, CSS, KOTLIN
    val content: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tuning_datasets")
data class TuningDatasetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val taskDomain: String,
    val sampleCount: Int,
    val jsonlPreview: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tuning_jobs")
data class TuningJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobName: String,
    val baseModelId: String,
    val tuningMode: String, // LORA_ADAPTER, PROMPT_QUANTIZATION, CHECKPOINT_JOB
    val datasetName: String,
    val loraRank: Int,
    val loraAlpha: Int,
    val learningRate: Float,
    val epochs: Int,
    val quantProfile: String,
    val progressPct: Int,
    val currentLoss: Float,
    val lossHistoryCsv: String,
    val status: String, // QUEUED, RUNNING, THERMAL_PAUSED, COMPLETED, DEPLOYED
    val checkpointPath: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "model_logs")
data class ModelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // INFERENCE, IMAGE, TOOL_CALL, IDE_GEN, FINE_TUNE, BENCHMARK, AUTO_CONFIG, NETWORK_GATE
    val modelName: String,
    val summary: String,
    val latencyMs: Long,
    val tokensPerSec: Float,
    val ramDeltaMb: Int,
    val batteryPct: Int,
    val batteryTempC: Float,
    val status: String, // OK, BLOCKED_AIRGAP, THERMAL_PAUSED, ERROR
    val timestampMs: Long = System.currentTimeMillis()
)
