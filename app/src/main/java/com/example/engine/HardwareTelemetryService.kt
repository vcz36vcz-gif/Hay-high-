package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TelemetrySnapshot(
    val totalRamMb: Int = 4096,
    val availRamMb: Int = 2048,
    val usedRamMb: Int = 2048,
    val ramUsedPct: Float = 0.5f,
    val appHeapUsedMb: Int = 42,
    val appHeapMaxMb: Int = 512,
    val nativeHeapMb: Int = 18,
    val isLowMemory: Boolean = false,
    val batteryPct: Int = 100,
    val batteryTempC: Float = 30.0f,
    val batteryVoltageMv: Int = 4100,
    val isCharging: Boolean = false,
    val batteryStatusLabel: String = "Discharging",
    val activeBackend: String = "CPU",
    val lastTokensPerSec: Float = 0f,
    val ramHistoryPct: List<Float> = listOf(0.5f),
    val batteryHistoryTempC: List<Float> = listOf(30.0f),
    val tpsHistory: List<Float> = listOf(0f),
    val sampledAtMs: Long = System.currentTimeMillis()
)

class HardwareTelemetryService(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    private val ramSeries = ArrayDeque<Float>(40)
    private val tempSeries = ArrayDeque<Float>(40)
    private val tpsSeries = ArrayDeque<Float>(40)

    @Volatile
    private var currentBackendLabel: String = "CPU"

    @Volatile
    private var latestTps: Float = 0f

    private val _snapshot = MutableStateFlow(readNow())
    val snapshot: StateFlow<TelemetrySnapshot> = _snapshot.asStateFlow()

    init {
        ramSeries.addLast(_snapshot.value.ramUsedPct)
        tempSeries.addLast(_snapshot.value.batteryTempC)
        tpsSeries.addLast(0f)

        scope.launch {
            while (true) {
                delay(1200L)
                val next = readNow()
                pushSample(ramSeries, next.ramUsedPct)
                pushSample(tempSeries, next.batteryTempC)
                pushSample(tpsSeries, latestTps)
                _snapshot.value = next.copy(
                    activeBackend = currentBackendLabel,
                    lastTokensPerSec = latestTps,
                    ramHistoryPct = ramSeries.toList(),
                    batteryHistoryTempC = tempSeries.toList(),
                    tpsHistory = tpsSeries.toList()
                )
            }
        }
    }

    fun recordInferenceMetric(backend: String, tokensPerSec: Float) {
        currentBackendLabel = backend
        latestTps = tokensPerSec
        pushSample(tpsSeries, tokensPerSec)
        _snapshot.value = _snapshot.value.copy(
            activeBackend = backend,
            lastTokensPerSec = tokensPerSec,
            tpsHistory = tpsSeries.toList()
        )
    }

    fun readNow(): TelemetrySnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(512)
        val availMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceIn(0, totalMb)
        val usedMb = (totalMb - availMb).coerceAtLeast(0)
        val ramPct = (usedMb.toFloat() / totalMb.toFloat()).coerceIn(0f, 1f)

        val runtime = Runtime.getRuntime()
        val appUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
        val appMaxMb = (runtime.maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(64)
        val nativeMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            (batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100).coerceIn(0, 100)
        }

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310
        val tempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4050) ?: 4050
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Idle"
            else -> "Battery"
        }

        return TelemetrySnapshot(
            totalRamMb = totalMb,
            availRamMb = availMb,
            usedRamMb = usedMb,
            ramUsedPct = ramPct,
            appHeapUsedMb = appUsedMb,
            appHeapMaxMb = appMaxMb,
            nativeHeapMb = nativeMb,
            isLowMemory = memInfo.lowMemory,
            batteryPct = batteryPct,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            isCharging = isCharging,
            batteryStatusLabel = statusLabel,
            activeBackend = currentBackendLabel,
            lastTokensPerSec = latestTps,
            sampledAtMs = System.currentTimeMillis()
        )
    }

    private fun <T> pushSample(queue: ArrayDeque<T>, value: T) {
        if (queue.size >= 36) queue.removeFirst()
        queue.addLast(value)
    }
}
