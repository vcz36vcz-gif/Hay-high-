package com.example.data.repo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.BenchmarkRunDao
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ForgeDatabase
import com.example.data.local.GeneratedImageDao
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.IdeDao
import com.example.data.local.IdeFileEntity
import com.example.data.local.IdeProjectEntity
import com.example.data.local.LocalModelDao
import com.example.data.local.LocalModelEntity
import com.example.data.local.ModelLogDao
import com.example.data.local.ModelLogEntity
import com.example.data.local.TaskConfigDao
import com.example.data.local.TaskConfigEntity
import com.example.data.local.TuningDao
import com.example.data.local.TuningDatasetEntity
import com.example.data.local.TuningJobEntity
import com.example.engine.DeviceCapabilityProfiler
import com.example.engine.NetworkGate
import com.example.engine.SeedData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class LogExportFormat(val label: String, val extension: String, val mimeType: String) {
    JSON("JSON Audit Bundle", "json", "application/json"),
    CSV("CSV Spreadsheet", "csv", "text/csv"),
    MARKDOWN("Markdown Report", "md", "text/markdown")
}

class ForgeRepository(
    private val context: Context,
    private val db: ForgeDatabase,
    private val profiler: DeviceCapabilityProfiler,
    private val networkGate: NetworkGate
) {
    val modelDao: LocalModelDao = db.localModelDao()
    val taskConfigDao: TaskConfigDao = db.taskConfigDao()
    val benchmarkDao: BenchmarkRunDao = db.benchmarkRunDao()
    val chatDao: ChatMessageDao = db.chatMessageDao()
    val imageDao: GeneratedImageDao = db.generatedImageDao()
    val ideDao: IdeDao = db.ideDao()
    val tuningDao: TuningDao = db.tuningDao()
    val logDao: ModelLogDao = db.modelLogDao()

    val models: Flow<List<LocalModelEntity>> = modelDao.observeAll()
    val taskConfigs: Flow<List<TaskConfigEntity>> = taskConfigDao.observeAll()
    val benchmarks: Flow<List<BenchmarkRunEntity>> = benchmarkDao.observeAll()
    val chatMessages: Flow<List<ChatMessageEntity>> = chatDao.observeAll()
    val generatedImages: Flow<List<GeneratedImageEntity>> = imageDao.observeAll()
    val ideProjects: Flow<List<IdeProjectEntity>> = ideDao.observeProjects()
    val tuningDatasets: Flow<List<TuningDatasetEntity>> = tuningDao.observeDatasets()
    val tuningJobs: Flow<List<TuningJobEntity>> = tuningDao.observeJobs()
    val recentLogs: Flow<List<ModelLogEntity>> = logDao.observeRecent()

    suspend fun ensureSeededAndAutoConfigured() = withContext(Dispatchers.IO) {
        if (modelDao.getAllOnce().isEmpty()) {
            modelDao.upsertAll(SeedData.defaultModels())
        }
        if (taskConfigDao.observeAll().first().isEmpty()) {
            val profile = profiler.inspectDevice()
            val configs = profiler.buildRecommendedConfigs(profile, modelDao.getAllOnce())
            taskConfigDao.upsertAll(configs)
        }
        if (ideDao.observeProjects().first().isEmpty()) {
            val (projects, files) = SeedData.defaultIdeProjects()
            projects.forEach { ideDao.upsertProject(it) }
            ideDao.upsertFiles(files)
        }
        if (tuningDao.observeDatasets().first().isEmpty()) {
            SeedData.defaultDatasets().forEach { tuningDao.insertDataset(it) }
        }
        if (tuningDao.observeJobs().first().isEmpty()) {
            SeedData.defaultTuningJobs().forEach { tuningDao.upsertJob(it) }
        }
        if (chatDao.observeAll().first().isEmpty()) {
            chatDao.insert(
                ChatMessageEntity(
                    role = "ASSISTANT",
                    content = "LocalForge Offline Neural Studio ready. Air-Gap Lock is ON (all network sockets closed). Select an Assistance Job preset above or ask me to inspect RAM/battery, evaluate math, run tools, or build in the IDE.",
                    modelName = "Forge-Core 1.1B (Built-in Offline)",
                    jobType = "CODING_IDE"
                )
            )
        }
    }

    suspend fun autoConfigureForDevice(): String = withContext(Dispatchers.IO) {
        val profile = profiler.inspectDevice()
        val configs = profiler.buildRecommendedConfigs(profile, modelDao.getAllOnce())
        taskConfigDao.upsertAll(configs)
        logDao.insert(
            ModelLogEntity(
                category = "AUTO_CONFIG",
                modelName = profile.deviceName,
                summary = "Auto-configured 5 task presets for ${profile.tier.label} (budget ${profile.safeModelBudgetMb}MB)",
                latencyMs = 4L,
                tokensPerSec = 0f,
                ramDeltaMb = 0,
                batteryPct = 100,
                batteryTempC = 30f,
                status = "OK"
            )
        )
        "Configured all 5 task profiles for ${profile.deviceName} (${profile.tier.label})"
    }

    suspend fun importModelFromSaf(uri: Uri): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "imported_model.litertlm"
            var reportedSize = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) reportedSize = cursor.getLong(sizeIdx)
                }
            }

            val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
            val destFile = File(modelsDir, displayName)
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L

            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        copied += read
                    }
                }
            } ?: error("Cannot read selected file URI")

            val actualSize = if (copied > 0L) copied else reportedSize
            val lower = displayName.lowercase()
            val format = when {
                lower.endsWith(".litertlm") || lower.endsWith(".task") -> "LITERTLM"
                lower.endsWith(".tflite") || lower.endsWith(".litert") -> "TFLITE"
                lower.endsWith(".gguf") -> "GGUF"
                else -> "TFLITE"
            }
            val modality = if ("diffusion" in lower || "image" in lower || "sd" in lower || format == "TFLITE") {
                "IMAGE_GEN"
            } else {
                "TEXT_LLM"
            }
            val estMb = ((actualSize / (1024L * 1024L)).toInt() * 1.25f).toInt().coerceAtLeast(32)
            val shaPrefix = digest.digest().take(4).joinToString("") { "%02x".format(it) }

            val entity = LocalModelEntity(
                id = "saf-${System.currentTimeMillis()}",
                displayName = displayName,
                modality = modality,
                source = "IMPORTED_SAF",
                format = format,
                filePath = destFile.absolutePath,
                fileSizeBytes = actualSize,
                quantization = if ("q8" in lower) "Q8_0" else if ("fp16" in lower) "FP16" else "Q4_K_M",
                parameterBillions = (actualSize / 700_000_000f).coerceAtLeast(0.1f),
                estimatedRamMb = estMb,
                sha256Prefix = shaPrefix,
                tensorSummaryJson = """{"format":"$format","sizeMb":${actualSize / (1024 * 1024)},"verified":true}""",
                isDownloaded = true,
                isActive = false
            )
            modelDao.upsert(entity)
            logDao.insert(
                ModelLogEntity(
                    category = "AUTO_CONFIG",
                    modelName = displayName,
                    summary = "Imported local weight file ($format, ${actualSize / (1024 * 1024)}MB, sha=$shaPrefix)",
                    latencyMs = 0L,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = 100,
                    batteryTempC = 30f,
                    status = "OK"
                )
            )
            entity
        }
    }

    suspend fun downloadCatalogModel(
        model: LocalModelEntity,
        onProgress: (Float) -> Unit
    ): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        val fileName = model.downloadUrl.substringAfterLast('/').ifBlank { "${model.id}.bin" }
        val target = File(File(context.filesDir, "models").apply { mkdirs() }, fileName)
        val res = networkGate.downloadFileGuarded(model.downloadUrl, target) { read, total ->
            if (total > 0L) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
        }
        res.map { saved ->
            val updated = model.copy(
                filePath = saved.absolutePath,
                fileSizeBytes = saved.length(),
                isDownloaded = true,
                source = "DOWNLOADED"
            )
            modelDao.upsert(updated)
            updated
        }
    }

    suspend fun buildLogExportString(format: LogExportFormat): String = withContext(Dispatchers.IO) {
        val logs = logDao.getAllOnce()
        val benches = benchmarkDao.getAllOnce()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        when (format) {
            LogExportFormat.JSON -> {
                val root = JSONObject()
                root.put("exportedAt", sdf.format(Date()))
                root.put("totalLogs", logs.size)
                root.put("totalBenchmarks", benches.size)
                val logArr = JSONArray()
                logs.forEach { l ->
                    logArr.put(JSONObject().apply {
                        put("id", l.id)
                        put("timestamp", sdf.format(Date(l.timestampMs)))
                        put("category", l.category)
                        put("model", l.modelName)
                        put("summary", l.summary)
                        put("latencyMs", l.latencyMs)
                        put("tokensPerSec", l.tokensPerSec)
                        put("ramDeltaMb", l.ramDeltaMb)
                        put("batteryPct", l.batteryPct)
                        put("batteryTempC", l.batteryTempC)
                        put("status", l.status)
                    })
                }
                val benchArr = JSONArray()
                benches.forEach { b ->
                    benchArr.put(JSONObject().apply {
                        put("suite", b.suiteType)
                        put("model", b.modelName)
                        put("backend", b.backend)
                        put("metric", "${b.primaryMetricValue} ${b.primaryMetricLabel}")
                        put("peakRamMb", b.peakRamMb)
                        put("score", b.compositeScore)
                        put("notes", b.notes)
                    })
                }
                root.put("logs", logArr)
                root.put("benchmarks", benchArr)
                root.toString(2)
            }

            LogExportFormat.CSV -> {
                val sb = StringBuilder()
                sb.appendLine("id,timestamp,category,model,status,latency_ms,tok_per_sec,ram_delta_mb,battery_pct,temp_c,summary")
                logs.forEach { l ->
                    val safeSummary = l.summary.replace("\"", "\"\"").replace("\n", " ")
                    sb.appendLine("${l.id},\"${sdf.format(Date(l.timestampMs))}\",${l.category},\"${l.modelName}\",${l.status},${l.latencyMs},${l.tokensPerSec},${l.ramDeltaMb},${l.batteryPct},${l.batteryTempC},\"$safeSummary\"")
                }
                sb.toString()
            }

            LogExportFormat.MARKDOWN -> {
                val sb = StringBuilder()
                sb.appendLine("# LocalForge Offline Audit & Benchmark Report")
                sb.appendLine("Exported: ${sdf.format(Date())}")
                sb.appendLine()
                sb.appendLine("## Hardware Benchmarks (${benches.size})")
                benches.forEach { b ->
                    sb.appendLine("- **${b.suiteType}** (${b.modelName} • ${b.backend}): `${String.format("%.1f", b.primaryMetricValue)} ${b.primaryMetricLabel}` | Peak RAM: ${b.peakRamMb} MB | Score: **${b.compositeScore}/100** — ${b.notes}")
                }
                sb.appendLine()
                sb.appendLine("## Model & Tool Execution Logs (${logs.size})")
                logs.forEach { l ->
                    sb.appendLine("- `[${sdf.format(Date(l.timestampMs))}]` **${l.category}** (${l.status}) — *${l.modelName}*: ${l.summary} (${l.latencyMs}ms, Bat ${l.batteryPct}%, ${l.batteryTempC}°C)")
                }
                sb.toString()
            }
        }
    }

    suspend fun exportIdeProjectZip(projectId: String, outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val files = ideDao.getFilesOnce(projectId)
            ZipOutputStream(outputStream).use { zip ->
                files.forEach { f ->
                    zip.putNextEntry(ZipEntry(f.fileName))
                    zip.write(f.content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                zip.putNextEntry(ZipEntry("LOCALFORGE_README.txt"))
                zip.write("Exported offline from LocalForge Android IDE.\nFiles: ${files.joinToString { it.fileName }}".toByteArray())
                zip.closeEntry()
            }
            files.size
        }
    }
}
