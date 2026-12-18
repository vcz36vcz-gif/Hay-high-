package com.example.engine

import com.example.data.local.ModelLogDao
import com.example.data.local.ModelLogEntity
import com.example.data.prefs.ForgePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class AirGapBlockedException(message: String) : IOException(message)

class NetworkGate(
    private val prefs: ForgePreferences,
    private val logDao: ModelLogDao,
    private val telemetry: HardwareTelemetryService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _onlineEnabled = MutableStateFlow(false)
    val onlineEnabled: StateFlow<Boolean> = _onlineEnabled.asStateFlow()

    init {
        scope.launch {
            prefs.settingsFlow.collect { settings ->
                _onlineEnabled.value = settings.onlineEnabled
            }
        }
    }

    private val airGapInterceptor = Interceptor { chain ->
        if (!_onlineEnabled.value) {
            throw AirGapBlockedException("Air-Gapped Offline Mode is active. All outbound sockets are locked.")
        }
        chain.proceed(chain.request())
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(airGapInterceptor)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun setOnlineEnabled(enabled: Boolean) {
        prefs.setOnlineEnabled(enabled)
        _onlineEnabled.value = enabled
        val snap = telemetry.snapshot.value
        logDao.insert(
            ModelLogEntity(
                category = "NETWORK_GATE",
                modelName = "NetworkGate",
                summary = if (enabled) "Online Kill-Switch UNLOCKED by user" else "Air-Gapped Offline Mode LOCKED (all network I/O disabled)",
                latencyMs = 0L,
                tokensPerSec = 0f,
                ramDeltaMb = 0,
                batteryPct = snap.batteryPct,
                batteryTempC = snap.batteryTempC,
                status = "OK"
            )
        )
    }

    suspend fun fetchUrlGuarded(url: String): Result<String> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val snap = telemetry.snapshot.value
        if (!_onlineEnabled.value) {
            logDao.insert(
                ModelLogEntity(
                    category = "NETWORK_GATE",
                    modelName = "web_fetch_tool",
                    summary = "Blocked outbound fetch to $url (Air-Gap active)",
                    latencyMs = System.currentTimeMillis() - start,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = "BLOCKED_AIRGAP"
                )
            )
            return@withContext Result.failure(
                AirGapBlockedException("BLOCKED_AIRGAP_MODE: Online switch is OFF. Flip the top bar switch to enable internet tools.")
            )
        }

        return@withContext runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "LocalForge-Android/1.0")
                .build()
            val response: Response = httpClient.newCall(req).execute()
            response.use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                val bodyText = resp.body?.string()?.take(3500) ?: ""
                logDao.insert(
                    ModelLogEntity(
                        category = "NETWORK_GATE",
                        modelName = "web_fetch_tool",
                        summary = "Fetched ${bodyText.length} chars from $url",
                        latencyMs = System.currentTimeMillis() - start,
                        tokensPerSec = 0f,
                        ramDeltaMb = 0,
                        batteryPct = snap.batteryPct,
                        batteryTempC = snap.batteryTempC,
                        status = "OK"
                    )
                )
                bodyText
            }
        }.onFailure { err ->
            logDao.insert(
                ModelLogEntity(
                    category = "NETWORK_GATE",
                    modelName = "web_fetch_tool",
                    summary = "Fetch failed for $url: ${err.message}",
                    latencyMs = System.currentTimeMillis() - start,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = if (err is AirGapBlockedException) "BLOCKED_AIRGAP" else "ERROR"
                )
            )
        }
    }

    suspend fun downloadFileGuarded(
        url: String,
        targetFile: File,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val snap = telemetry.snapshot.value
        if (!_onlineEnabled.value) {
            logDao.insert(
                ModelLogEntity(
                    category = "NETWORK_GATE",
                    modelName = "ModelDownloader",
                    summary = "Blocked weight download from $url (Air-Gap active)",
                    latencyMs = 0L,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = "BLOCKED_AIRGAP"
                )
            )
            return@withContext Result.failure(
                AirGapBlockedException("Air-Gapped Offline Mode is ON. Enable Online Mode to download external weights.")
            )
        }

        val start = System.currentTimeMillis()
        return@withContext runCatching {
            targetFile.parentFile?.mkdirs()
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                val body = resp.body ?: error("Empty response body")
                val total = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        while (true) {
                            if (!_onlineEnabled.value) {
                                throw AirGapBlockedException("Download aborted: Online Kill-Switch turned OFF mid-transfer.")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            logDao.insert(
                ModelLogEntity(
                    category = "NETWORK_GATE",
                    modelName = "ModelDownloader",
                    summary = "Downloaded weight file ${targetFile.name} (${targetFile.length() / (1024 * 1024)} MB)",
                    latencyMs = System.currentTimeMillis() - start,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = "OK"
                )
            )
            targetFile
        }.onFailure { err ->
            if (targetFile.exists()) targetFile.delete()
            logDao.insert(
                ModelLogEntity(
                    category = "NETWORK_GATE",
                    modelName = "ModelDownloader",
                    summary = "Download failed (${targetFile.name}): ${err.message}",
                    latencyMs = System.currentTimeMillis() - start,
                    tokensPerSec = 0f,
                    ramDeltaMb = 0,
                    batteryPct = snap.batteryPct,
                    batteryTempC = snap.batteryTempC,
                    status = if (err is AirGapBlockedException) "BLOCKED_AIRGAP" else "ERROR"
                )
            )
        }
    }
}
