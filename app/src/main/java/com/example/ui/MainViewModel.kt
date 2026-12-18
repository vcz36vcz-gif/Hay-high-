package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LocalForgeApp
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.IdeFileEntity
import com.example.data.local.IdeProjectEntity
import com.example.data.local.LocalModelEntity
import com.example.data.local.ModelLogEntity
import com.example.data.local.TaskConfigEntity
import com.example.data.local.TuningDatasetEntity
import com.example.data.local.TuningJobEntity
import com.example.data.prefs.AssistanceJobType
import com.example.data.prefs.ForgeSettings
import com.example.data.prefs.LowRamImageMode
import com.example.data.repo.LogExportFormat
import com.example.engine.BenchmarkProgressState
import com.example.engine.BenchmarkSuiteType
import com.example.engine.DeviceHardwareProfile
import com.example.engine.DeviceHardwareTier
import com.example.engine.EngineRuntimeStatus
import com.example.engine.ImageSynthesisRequest
import com.example.engine.TelemetrySnapshot
import com.example.ui.theme.ForgeThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ImageProgressUi(
    val isGenerating: Boolean = false,
    val stage: String = "",
    val progress: Float = 0f
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as LocalForgeApp).container
    private val repo = container.repository
    private val prefs = container.preferences
    private val networkGate = container.networkGate
    private val telemetry = container.telemetry
    private val profiler = container.profiler
    private val router = container.inferenceRouter
    private val imagePipeline = container.imagePipeline
    private val benchmarkRunner = container.benchmarkRunner
    private val fineTuneScheduler = container.fineTuneScheduler

    val settings: StateFlow<ForgeSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ForgeSettings()
    )

    val telemetrySnapshot: StateFlow<TelemetrySnapshot> = telemetry.snapshot
    val runtimeStatus: StateFlow<EngineRuntimeStatus> = router.runtimeStatus
    val benchmarkProgress: StateFlow<BenchmarkProgressState> = benchmarkRunner.progress

    private val _deviceProfile = MutableStateFlow(profiler.inspectDevice())
    val deviceProfile: StateFlow<DeviceHardwareProfile> = _deviceProfile.asStateFlow()

    val models: StateFlow<List<LocalModelEntity>> = repo.models.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val taskConfigs: StateFlow<List<TaskConfigEntity>> = repo.taskConfigs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val benchmarks: StateFlow<List<BenchmarkRunEntity>> = repo.benchmarks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val chatMessages: StateFlow<List<ChatMessageEntity>> = repo.chatMessages.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val generatedImages: StateFlow<List<GeneratedImageEntity>> = repo.generatedImages.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val ideProjects: StateFlow<List<IdeProjectEntity>> = repo.ideProjects.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val tuningDatasets: StateFlow<List<TuningDatasetEntity>> = repo.tuningDatasets.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val tuningJobs: StateFlow<List<TuningJobEntity>> = repo.tuningJobs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val recentLogs: StateFlow<List<ModelLogEntity>> = repo.recentLogs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _selectedProjectId = MutableStateFlow("proj-neon-breaker")
    val selectedProjectId: StateFlow<String> = _selectedProjectId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeProjectFiles: StateFlow<List<IdeFileEntity>> = _selectedProjectId.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else repo.ideDao.observeFiles(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _imageProgress = MutableStateFlow(ImageProgressUi())
    val imageProgress: StateFlow<ImageProgressUi> = _imageProgress.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _ideBusy = MutableStateFlow(false)
    val ideBusy: StateFlow<Boolean> = _ideBusy.asStateFlow()

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun toggleOnlineMode(enabled: Boolean) {
        viewModelScope.launch {
            networkGate.setOnlineEnabled(enabled)
            _statusBanner.value = if (enabled) {
                "Online Mode UNLOCKED: Optional downloads & web tool enabled"
            } else {
                "Air-Gapped Offline Mode LOCKED: All network I/O disabled"
            }
        }
    }

    fun setThemeMode(mode: ForgeThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun selectJobType(jobType: AssistanceJobType) {
        viewModelScope.launch {
            prefs.setActiveJobType(jobType)
            val cfg = taskConfigs.value.find { it.jobType == jobType.name }
            val model = models.value.find { it.id == cfg?.boundModelId && it.isDownloaded }
                ?: activeTextModel()
            if (jobType != AssistanceJobType.IMAGE_SYNTHESIS && model != null) {
                router.ensureModelLoaded(model, cfg)
            }
        }
    }

    fun autoConfigureForDevice() {
        viewModelScope.launch {
            _deviceProfile.value = profiler.inspectDevice()
            val msg = repo.autoConfigureForDevice()
            _statusBanner.value = msg
        }
    }

    fun sendChatPrompt(prompt: String, attachedImageUri: Uri? = null) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            val currentSettings = settings.value
            val jobType = currentSettings.activeJobType
            val cfg = taskConfigs.value.find { it.jobType == jobType.name }
            val model = activeTextModel() ?: return@launch

            repo.chatDao.insert(
                ChatMessageEntity(
                    role = "USER",
                    content = prompt.trim(),
                    modelName = model.displayName,
                    jobType = jobType.name,
                    attachedImageUri = attachedImageUri?.toString()
                )
            )
            _streamingReply.value = ""
            router.ensureModelLoaded(model, cfg)

            val response = router.generateChatReply(
                prompt = prompt.trim(),
                model = model,
                taskConfig = cfg,
                onTokenChunk = { chunk ->
                    _streamingReply.value += chunk
                }
            )
            _streamingReply.value = ""

            response.toolTraces.forEach { trace ->
                repo.chatDao.insert(
                    ChatMessageEntity(
                        role = "TOOL",
                        content = trace.resultSummary,
                        modelName = model.displayName,
                        jobType = jobType.name,
                        toolName = trace.toolName,
                        toolPayload = "${trace.status} • ${trace.latencyMs}ms",
                        latencyMs = trace.latencyMs
                    )
                )
            }

            repo.chatDao.insert(
                ChatMessageEntity(
                    role = "ASSISTANT",
                    content = response.text,
                    modelName = model.displayName,
                    jobType = jobType.name,
                    tokensPerSec = response.tokensPerSec,
                    tokenCount = response.tokenCount,
                    latencyMs = response.latencyMs
                )
            )
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repo.chatDao.clearAll()
            _statusBanner.value = "Cleared local conversation history"
        }
    }

    fun setLowRamImageMode(mode: LowRamImageMode) {
        viewModelScope.launch { prefs.setLowRamImageMode(mode) }
    }

    fun setLowRamTileSize(sizePx: Int) {
        viewModelScope.launch { prefs.setLowRamTileSize(sizePx) }
    }

    fun setLowRamSequentialOffload(enabled: Boolean) {
        viewModelScope.launch { prefs.setLowRamSequentialOffload(enabled) }
    }

    fun setLowRamCompactBuffers(enabled: Boolean) {
        viewModelScope.launch { prefs.setLowRamCompactBuffers(enabled) }
    }

    fun generateLocalImage(
        prompt: String,
        stylePreset: String,
        targetSizePx: Int,
        steps: Int,
        seed: Long,
        referenceUri: Uri?
    ) {
        if (prompt.isBlank() || _imageProgress.value.isGenerating) return
        viewModelScope.launch {
            val s = settings.value
            val profile = profiler.inspectDevice()
            val imgModel = activeImageModel() ?: return@launch

            val useLowRamTiled = when (s.lowRamImageMode) {
                LowRamImageMode.AUTO -> profile.tier == DeviceHardwareTier.LOW_RAM_EDGE || profile.availRamMb < 2400
                LowRamImageMode.FORCE_LOW_RAM -> true
                LowRamImageMode.STANDARD -> false
            }

            _imageProgress.value = ImageProgressUi(true, "Preparing local pipeline...", 0.05f)
            val result = imagePipeline.synthesize(
                request = ImageSynthesisRequest(
                    prompt = prompt.trim(),
                    stylePreset = stylePreset,
                    model = imgModel,
                    targetSizePx = targetSizePx,
                    steps = steps,
                    seed = seed,
                    useLowRamTiled = useLowRamTiled,
                    tileSizePx = s.lowRamTileSizePx,
                    sequentialOffloadLlm = s.lowRamSequentialOffload && (useLowRamTiled || s.lowRamImageMode == LowRamImageMode.FORCE_LOW_RAM),
                    useCompactRgb565 = s.lowRamCompactBuffers && (useLowRamTiled || s.lowRamImageMode == LowRamImageMode.FORCE_LOW_RAM),
                    referenceImageUri = referenceUri
                ),
                onProgress = { stage, pct ->
                    _imageProgress.value = ImageProgressUi(true, stage, pct)
                },
                onOffloadTextModel = {
                    router.offloadForLowRam()
                }
            )
            _imageProgress.value = ImageProgressUi(false, "", 0f)

            repo.imageDao.insert(
                GeneratedImageEntity(
                    prompt = prompt.trim(),
                    stylePreset = stylePreset,
                    modelName = imgModel.displayName,
                    filePath = result.outputFile.absolutePath,
                    widthPx = result.widthPx,
                    heightPx = result.heightPx,
                    steps = steps,
                    seed = seed,
                    lowRamTiled = useLowRamTiled,
                    tileSizePx = if (useLowRamTiled) s.lowRamTileSizePx else result.widthPx,
                    peakRamMb = result.peakRamMb,
                    generationMs = result.generationMs
                )
            )
            val snap = telemetry.readNow()
            repo.logDao.insert(
                ModelLogEntity(
                    category = "IMAGE",
                    modelName = imgModel.displayName,
                    summary = "${result.widthPx}px ${result.pipelineNotes} — \"${prompt.take(40)}\"",
                    latencyMs = result.generationMs,
                    tokensPerSec = 0f,
                    ramDeltaMb = result.peakRamMb,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = "OK"
                )
            )
            _statusBanner.value = "Generated ${result.widthPx}px image (${result.pipelineNotes})"
        }
    }

    fun deleteGeneratedImage(img: GeneratedImageEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            File(img.filePath).delete()
            repo.imageDao.deleteById(img.id)
        }
    }

    fun selectIdeProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun createIdeProject(name: String, targetType: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = "proj-${System.currentTimeMillis()}"
            val proj = IdeProjectEntity(
                id = id,
                name = name.trim(),
                targetType = targetType,
                templateTag = if (targetType == "KOTLIN_COMPOSE") "Kotlin / Jetpack Compose" else "Canvas Sandbox",
                description = "Created in LocalForge Offline IDE",
                lastBuildStatus = "READY"
            )
            val starterFile = if (targetType == "KOTLIN_COMPOSE") {
                IdeFileEntity(
                    projectId = id,
                    fileName = "MainScreen.kt",
                    language = "KOTLIN",
                    content = """package com.localforge.generated

import androidx.compose.material3.*
import androidx.compose.runtime.*

@Composable
fun MainScreen() {
    Text("Hello from ${name.trim()}!")
}"""
                )
            } else {
                IdeFileEntity(
                    projectId = id,
                    fileName = "index.html",
                    language = "HTML",
                    content = """<!DOCTYPE html>
<html><body style="margin:0;background:#080D16;color:#22D3EE;font-family:monospace;display:grid;place-items:center;height:100vh;">
<div><h2>${name.trim()}</h2><p>Ask the AI IDE below to build your game or app!</p></div>
</body></html>"""
                )
            }
            repo.ideDao.upsertProject(proj)
            repo.ideDao.upsertFiles(listOf(starterFile))
            _selectedProjectId.value = id
        }
    }

    fun updateIdeFileContent(file: IdeFileEntity, newContent: String) {
        viewModelScope.launch {
            repo.ideDao.updateFile(file.copy(content = newContent, updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun askAiToBuildInIde(instruction: String, currentFile: IdeFileEntity?) {
        if (instruction.isBlank() || currentFile == null) return
        viewModelScope.launch {
            _ideBusy.value = true
            try {
                val proj = ideProjects.value.find { it.id == currentFile.projectId }
                val cfg = taskConfigs.value.find { it.jobType == AssistanceJobType.CODING_IDE.name }
                val model = activeTextModel() ?: return@launch
                router.ensureModelLoaded(model, cfg)
                val updated = router.generateIdeCode(
                    instruction = instruction.trim(),
                    targetType = proj?.targetType ?: "CANVAS_GAME",
                    currentFileName = currentFile.fileName,
                    currentCode = currentFile.content,
                    model = model,
                    taskConfig = cfg
                )
                repo.ideDao.updateFile(currentFile.copy(content = updated, updatedAtMs = System.currentTimeMillis()))
                _statusBanner.value = "AI updated ${currentFile.fileName} offline"
            } finally {
                _ideBusy.value = false
            }
        }
    }

    fun exportIdeZipToUri(uri: Uri) {
        viewModelScope.launch {
            val projId = _selectedProjectId.value
            val count = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    repo.exportIdeProjectZip(projId, out).getOrDefault(0)
                } ?: 0
            }
            _statusBanner.value = "Exported $count IDE source files to ZIP bundle"
        }
    }

    fun importWeightsFromSaf(uri: Uri) {
        viewModelScope.launch {
            val res = repo.importModelFromSaf(uri)
            _statusBanner.value = res.fold(
                onSuccess = { "Imported ${it.displayName} (${it.format}, ${it.fileSizeBytes / (1024 * 1024)} MB)" },
                onFailure = { "Import failed: ${it.message}" }
            )
        }
    }

    fun downloadCatalogModel(model: LocalModelEntity) {
        viewModelScope.launch {
            _downloadProgress.value = _downloadProgress.value + (model.id to 0.01f)
            val res = repo.downloadCatalogModel(model) { pct ->
                _downloadProgress.value = _downloadProgress.value + (model.id to pct)
            }
            _downloadProgress.value = _downloadProgress.value - model.id
            _statusBanner.value = res.fold(
                onSuccess = { "Downloaded ${it.displayName} locally" },
                onFailure = { it.message ?: "Download blocked" }
            )
        }
    }

    fun activateModel(model: LocalModelEntity) {
        viewModelScope.launch {
            repo.modelDao.setActiveForModality(model.modality, model.id)
            if (model.modality == "IMAGE_GEN") {
                prefs.setActiveImageModelId(model.id)
            } else {
                prefs.setActiveTextModelId(model.id)
                val cfg = taskConfigs.value.find { it.jobType == settings.value.activeJobType.name }
                router.ensureModelLoaded(model, cfg)
            }
            _statusBanner.value = "Activated ${model.displayName}"
        }
    }

    fun deleteImportedModel(model: LocalModelEntity) {
        if (model.source == "BUILTIN") return
        viewModelScope.launch(Dispatchers.IO) {
            if (model.filePath.isNotEmpty()) File(model.filePath).delete()
            if (model.source == "CATALOG") {
                repo.modelDao.upsert(model.copy(isDownloaded = false, isActive = false, filePath = ""))
            } else {
                repo.modelDao.deleteById(model.id)
            }
        }
    }

    fun updateTaskConfig(config: TaskConfigEntity) {
        viewModelScope.launch {
            repo.taskConfigDao.upsert(config.copy(updatedAtMs = System.currentTimeMillis()))
            _statusBanner.value = "Updated ${config.jobType} runtime profile"
        }
    }

    fun createDataset(name: String, domain: String, sampleLines: String) {
        if (name.isBlank() || sampleLines.isBlank()) return
        viewModelScope.launch {
            val count = sampleLines.lines().count { it.isNotBlank() }
            repo.tuningDao.insertDataset(
                TuningDatasetEntity(
                    name = name.trim(),
                    taskDomain = domain,
                    sampleCount = count,
                    jsonlPreview = sampleLines.trim()
                )
            )
            _statusBanner.value = "Saved dataset '$name' ($count samples)"
        }
    }

    fun launchTuningJob(
        jobName: String,
        tuningMode: String,
        datasetName: String,
        loraRank: Int,
        learningRate: Float,
        epochs: Int,
        quantProfile: String
    ) {
        val model = activeTextModel() ?: return
        fineTuneScheduler.startTrainingJob(
            TuningJobEntity(
                jobName = jobName.ifBlank { "Forge-${tuningMode.take(4)}-${System.currentTimeMillis() % 1000}" },
                baseModelId = model.id,
                tuningMode = tuningMode,
                datasetName = datasetName,
                loraRank = loraRank,
                loraAlpha = loraRank * 2,
                learningRate = learningRate,
                epochs = epochs,
                quantProfile = quantProfile,
                progressPct = 0,
                currentLoss = 1.95f,
                lossHistoryCsv = "1.95",
                status = "QUEUED",
                checkpointPath = ""
            )
        )
        _statusBanner.value = "Started thermal-guarded $tuningMode job"
    }

    fun deployTuningJob(job: TuningJobEntity, customSystemPrompt: String? = null) {
        viewModelScope.launch {
            fineTuneScheduler.deployJobToModel(job, customSystemPrompt)
            _statusBanner.value = "Deployed ${job.jobName} (${job.quantProfile})"
        }
    }

    fun runBenchmarkSuite(suite: BenchmarkSuiteType) {
        viewModelScope.launch {
            val textM = activeTextModel() ?: return@launch
            val imgM = activeImageModel() ?: textM
            val cfg = taskConfigs.value.find { it.jobType == settings.value.activeJobType.name }
            val run = benchmarkRunner.runSuite(suite, textM, imgM, cfg)
            _statusBanner.value = "${suite.title}: ${String.format("%.1f", run.primaryMetricValue)} ${run.primaryMetricLabel} (Score ${run.compositeScore}/100)"
        }
    }

    fun runAllBenchmarks() {
        viewModelScope.launch {
            val textM = activeTextModel() ?: return@launch
            val imgM = activeImageModel() ?: textM
            val cfg = taskConfigs.value.find { it.jobType == settings.value.activeJobType.name }
            BenchmarkSuiteType.entries.forEach { suite ->
                benchmarkRunner.runSuite(suite, textM, imgM, cfg)
            }
            _statusBanner.value = "Completed all 5 device & AI benchmark suites"
        }
    }

    fun exportLogsToUri(uri: Uri, format: LogExportFormat) {
        viewModelScope.launch {
            val content = repo.buildLogExportString(format)
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }
            _statusBanner.value = "Exported logs as ${format.label}"
        }
    }

    fun shareLogsViaIntent(format: LogExportFormat) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val content = repo.buildLogExportString(format)
            val file = withContext(Dispatchers.IO) {
                val dir = File(app.filesDir, "exports").apply { mkdirs() }
                val f = File(dir, "localforge_audit_${System.currentTimeMillis()}.${format.extension}")
                f.writeText(content)
                f
            }
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "LocalForge Offline Audit & Benchmark Logs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, "Share LocalForge Logs").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repo.logDao.clearAll()
            _statusBanner.value = "Cleared model execution logs"
        }
    }

    private fun activeTextModel(): LocalModelEntity? {
        val list = models.value
        return list.find { it.id == settings.value.activeTextModelId && it.isDownloaded }
            ?: list.find { it.isActive && it.modality != "IMAGE_GEN" && it.isDownloaded }
            ?: list.firstOrNull { it.isDownloaded }
    }

    private fun activeImageModel(): LocalModelEntity? {
        val list = models.value
        return list.find { it.id == settings.value.activeImageModelId && it.isDownloaded }
            ?: list.find { it.isActive && it.modality == "IMAGE_GEN" && it.isDownloaded }
            ?: list.firstOrNull { it.modality == "IMAGE_GEN" && it.isDownloaded }
            ?: list.firstOrNull { it.isDownloaded }
    }
}
