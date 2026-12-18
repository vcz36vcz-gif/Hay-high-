package com.example.engine

import android.os.Build
import com.example.data.local.LocalModelEntity
import com.example.data.local.TaskConfigEntity
import com.example.data.prefs.AssistanceJobType
import java.io.File

enum class DeviceHardwareTier(
    val label: String,
    val description: String
) {
    LOW_RAM_EDGE("Low-RAM Edge (<= 4.5 GB)", "Uses INT4 quantization, 1024-2048 ctx, sequential LLM offload & tiled 256px image synthesis"),
    BALANCED_MID("Balanced Mid-Tier (5-9 GB)", "Uses Q4_K_M quantization, 4096 ctx, hybrid CPU/GPU dispatch & adaptive tiling"),
    FLAGSHIP_GPU("Flagship High-RAM (> 9 GB)", "Uses Q8_0 / FP16 profiles, 8192 ctx, GPU acceleration & full-frame image rendering")
}

data class DeviceHardwareProfile(
    val deviceName: String,
    val socAbi: String,
    val is64Bit: Boolean,
    val cpuCores: Int,
    val totalRamMb: Int,
    val availRamMb: Int,
    val safeModelBudgetMb: Int,
    val hasOpenClGpu: Boolean,
    val tier: DeviceHardwareTier
)

class DeviceCapabilityProfiler(
    private val telemetry: HardwareTelemetryService
) {

    fun inspectDevice(): DeviceHardwareProfile {
        val snap = telemetry.readNow()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val hasOpenCl = listOf(
            "/system/vendor/lib64/libOpenCL.so",
            "/vendor/lib64/libOpenCL.so",
            "/system/lib64/libOpenCL.so",
            "/vendor/lib/libOpenCL.so"
        ).any { File(it).exists() }

        val tier = when {
            snap.totalRamMb <= 4608 -> DeviceHardwareTier.LOW_RAM_EDGE
            snap.totalRamMb <= 9216 -> DeviceHardwareTier.BALANCED_MID
            else -> DeviceHardwareTier.FLAGSHIP_GPU
        }

        // Reserve ~1.4 GB for Android OS & compositor
        val safeBudget = (snap.availRamMb * 0.65f).toInt().coerceAtLeast(350)
        val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        return DeviceHardwareProfile(
            deviceName = deviceName,
            socAbi = abi,
            is64Bit = is64Bit,
            cpuCores = cores,
            totalRamMb = snap.totalRamMb,
            availRamMb = snap.availRamMb,
            safeModelBudgetMb = safeBudget,
            hasOpenClGpu = hasOpenCl,
            tier = tier
        )
    }

    fun buildRecommendedConfigs(
        profile: DeviceHardwareProfile,
        availableModels: List<LocalModelEntity>
    ): List<TaskConfigEntity> {
        val downloadedText = availableModels.filter {
            it.isDownloaded && it.modality in listOf("TEXT_LLM", "CODE")
        }
        val bestTextForBudget = downloadedText
            .filter { it.estimatedRamMb <= profile.safeModelBudgetMb }
            .maxByOrNull { it.parameterBillions }
            ?: downloadedText.minByOrNull { it.estimatedRamMb }
            ?: availableModels.first()

        val downloadedImg = availableModels.filter {
            it.isDownloaded && it.modality == "IMAGE_GEN"
        }
        val bestImage = downloadedImg
            .filter { it.estimatedRamMb <= profile.safeModelBudgetMb }
            .maxByOrNull { it.parameterBillions }
            ?: downloadedImg.firstOrNull()
            ?: bestTextForBudget

        val optimalThreads = when (profile.tier) {
            DeviceHardwareTier.LOW_RAM_EDGE -> (profile.cpuCores / 2).coerceIn(2, 4)
            DeviceHardwareTier.BALANCED_MID -> (profile.cpuCores - 2).coerceIn(4, 6)
            DeviceHardwareTier.FLAGSHIP_GPU -> (profile.cpuCores - 1).coerceIn(4, 8)
        }
        val preferredBackend = if (profile.hasOpenClGpu && profile.tier != DeviceHardwareTier.LOW_RAM_EDGE) {
            "GPU"
        } else {
            "CPU"
        }
        val quant = when (profile.tier) {
            DeviceHardwareTier.LOW_RAM_EDGE -> "INT4"
            DeviceHardwareTier.BALANCED_MID -> "Q4_K_M"
            DeviceHardwareTier.FLAGSHIP_GPU -> "Q8_0"
        }
        val lowRamDefault = profile.tier == DeviceHardwareTier.LOW_RAM_EDGE || profile.availRamMb < 2200

        return AssistanceJobType.entries.map { job ->
            when (job) {
                AssistanceJobType.CODING_IDE -> TaskConfigEntity(
                    jobType = job.name,
                    boundModelId = bestTextForBudget.id,
                    backend = preferredBackend,
                    cpuThreads = optimalThreads,
                    contextLength = when (profile.tier) {
                        DeviceHardwareTier.LOW_RAM_EDGE -> 2048
                        DeviceHardwareTier.BALANCED_MID -> 4096
                        DeviceHardwareTier.FLAGSHIP_GPU -> 8192
                    },
                    temperature = 0.25f,
                    topK = 24,
                    topP = 0.90f,
                    quantizationPreference = quant,
                    systemPrompt = "You are LocalForge IDE Architect. Write clean, complete, offline-ready HTML5 Canvas games and Kotlin Jetpack Compose modules with zero external network dependencies.",
                    lowRamSequentialOffload = lowRamDefault,
                    lowRamTiledRendering = lowRamDefault,
                    lowRamTileSizePx = 256,
                    targetUpscalePx = 512,
                    useCompactRgb565 = lowRamDefault,
                    autoConfiguredReason = "${profile.tier.label}: Low temp (0.25) for deterministic syntax, $optimalThreads threads on $preferredBackend ($quant)"
                )

                AssistanceJobType.TOOL_AGENT -> TaskConfigEntity(
                    jobType = job.name,
                    boundModelId = bestTextForBudget.id,
                    backend = "CPU",
                    cpuThreads = optimalThreads,
                    contextLength = if (profile.tier == DeviceHardwareTier.LOW_RAM_EDGE) 1536 else 3072,
                    temperature = 0.15f,
                    topK = 12,
                    topP = 0.85f,
                    quantizationPreference = quant,
                    systemPrompt = "You are LocalForge Offline Tool Agent. Inspect phone telemetry, sandbox files, SQLite logs, and math expressions accurately using local tools only.",
                    lowRamSequentialOffload = lowRamDefault,
                    lowRamTiledRendering = lowRamDefault,
                    lowRamTileSizePx = 256,
                    targetUpscalePx = 512,
                    useCompactRgb565 = lowRamDefault,
                    autoConfiguredReason = "${profile.tier.label}: Ultra-low temp (0.15) & CPU-pinned for deterministic JSON tool dispatch"
                )

                AssistanceJobType.FAST_QA -> TaskConfigEntity(
                    jobType = job.name,
                    boundModelId = downloadedText.minByOrNull { it.estimatedRamMb }?.id ?: bestTextForBudget.id,
                    backend = preferredBackend,
                    cpuThreads = optimalThreads,
                    contextLength = 1024,
                    temperature = 0.55f,
                    topK = 32,
                    topP = 0.92f,
                    quantizationPreference = "INT4",
                    systemPrompt = "You are LocalForge Fast Assistant. Answer concisely and accurately while minimizing token generation overhead.",
                    lowRamSequentialOffload = lowRamDefault,
                    lowRamTiledRendering = lowRamDefault,
                    lowRamTileSizePx = 256,
                    targetUpscalePx = 512,
                    useCompactRgb565 = lowRamDefault,
                    autoConfiguredReason = "${profile.tier.label}: Compact 1024 context & INT4 footprint for instant TTFT"
                )

                AssistanceJobType.CREATIVE_REASONING -> TaskConfigEntity(
                    jobType = job.name,
                    boundModelId = bestTextForBudget.id,
                    backend = preferredBackend,
                    cpuThreads = optimalThreads,
                    contextLength = when (profile.tier) {
                        DeviceHardwareTier.LOW_RAM_EDGE -> 2048
                        DeviceHardwareTier.BALANCED_MID -> 4096
                        DeviceHardwareTier.FLAGSHIP_GPU -> 6144
                    },
                    temperature = 0.82f,
                    topK = 48,
                    topP = 0.95f,
                    quantizationPreference = quant,
                    systemPrompt = "You are LocalForge Deep Reasoner. Think step-by-step offline and explore rich architectural, narrative, and game-design ideas.",
                    lowRamSequentialOffload = lowRamDefault,
                    lowRamTiledRendering = lowRamDefault,
                    lowRamTileSizePx = 256,
                    targetUpscalePx = 512,
                    useCompactRgb565 = lowRamDefault,
                    autoConfiguredReason = "${profile.tier.label}: Balanced temp (0.82), topK 48, extended context for reasoning"
                )

                AssistanceJobType.IMAGE_SYNTHESIS -> TaskConfigEntity(
                    jobType = job.name,
                    boundModelId = bestImage.id,
                    backend = preferredBackend,
                    cpuThreads = optimalThreads,
                    contextLength = 512,
                    temperature = 0.70f,
                    topK = 40,
                    topP = 0.95f,
                    quantizationPreference = if (lowRamDefault) "INT4" else "FP16",
                    systemPrompt = "LocalForge Imagine Engine: synthesize crisp visual compositions with memory-safe tiled passes.",
                    lowRamSequentialOffload = true,
                    lowRamTiledRendering = lowRamDefault,
                    lowRamTileSizePx = if (profile.totalRamMb <= 4608) 128 else 256,
                    targetUpscalePx = if (profile.totalRamMb <= 4608) 512 else 768,
                    useCompactRgb565 = lowRamDefault,
                    autoConfiguredReason = if (lowRamDefault) {
                        "Low-RAM Protected: Sequential LLM offload + ${if (profile.totalRamMb <= 4608) 128 else 256}px tiled synthesis + RGB_565 buffers"
                    } else {
                        "${profile.tier.label}: Direct GPU/CPU image pipeline with optional tiled high-res upscale"
                    }
                )
            }
        }
    }
}
