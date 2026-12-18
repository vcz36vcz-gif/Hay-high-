package com.example.engine

import com.example.data.local.IdeDao
import com.example.data.local.ModelLogDao
import kotlinx.coroutines.flow.first
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class ToolCallTrace(
    val toolName: String,
    val arguments: String,
    val resultSummary: String,
    val latencyMs: Long,
    val status: String // OK, BLOCKED_AIRGAP, ERROR
)

class OfflineToolEngine(
    private val telemetry: HardwareTelemetryService,
    private val profiler: DeviceCapabilityProfiler,
    private val networkGate: NetworkGate,
    private val ideDao: IdeDao,
    private val logDao: ModelLogDao
) {

    suspend fun executeTool(
        toolName: String,
        args: String
    ): ToolCallTrace {
        val start = System.currentTimeMillis()
        return when (toolName) {
            "device_telemetry" -> {
                val s = telemetry.readNow()
                val p = profiler.inspectDevice()
                val summary = buildString {
                    append("Device: ${p.deviceName} (${p.tier.label})\n")
                    append("RAM: ${s.usedRamMb}/${s.totalRamMb} MB used (${s.availRamMb} MB free, ${(s.ramUsedPct * 100).toInt()}%)\n")
                    append("App Heap: ${s.appHeapUsedMb}/${s.appHeapMaxMb} MB • Native Heap: ${s.nativeHeapMb} MB\n")
                    append("Battery: ${s.batteryPct}% (${s.batteryStatusLabel}) • ${s.batteryTempC}°C • ${s.batteryVoltageMv} mV\n")
                    append("CPU Cores: ${p.cpuCores} • OpenCL GPU: ${if (p.hasOpenClGpu) "Available" else "CPU fallback"}")
                }
                ToolCallTrace(toolName, args, summary, System.currentTimeMillis() - start, "OK")
            }

            "math_eval_engine" -> {
                val expr = args.trim().ifEmpty { "2 + 2" }
                val res = runCatching { evaluateMath(expr) }
                if (res.isSuccess) {
                    val value = res.getOrThrow()
                    val formatted = if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.4f", value)
                    ToolCallTrace(toolName, expr, "$expr = $formatted", System.currentTimeMillis() - start, "OK")
                } else {
                    ToolCallTrace(toolName, expr, "Parse error: ${res.exceptionOrNull()?.message}", System.currentTimeMillis() - start, "ERROR")
                }
            }

            "local_file_sandbox" -> {
                val projects = ideDao.observeProjects().first()
                val firstProj = projects.firstOrNull()
                val files = if (firstProj != null) ideDao.getFilesOnce(firstProj.id) else emptyList()
                val summary = buildString {
                    append("IDE Projects (${projects.size}): ${projects.joinToString { "${it.name} [${it.targetType}]" }}\n")
                    if (firstProj != null) {
                        append("Active Workspace '${firstProj.name}' files: ${files.joinToString { "${it.fileName} (${it.content.length} chars)" }}")
                    }
                }
                ToolCallTrace(toolName, args, summary, System.currentTimeMillis() - start, "OK")
            }

            "sqlite_log_query" -> {
                val logs = logDao.getAllOnce().take(5)
                val summary = if (logs.isEmpty()) {
                    "No model execution logs recorded yet."
                } else {
                    logs.joinToString("\n") {
                        "[${it.category}/${it.status}] ${it.modelName}: ${it.summary.take(70)} (${it.latencyMs}ms)"
                    }
                }
                ToolCallTrace(toolName, args, summary, System.currentTimeMillis() - start, "OK")
            }

            "device_auto_tune" -> {
                val p = profiler.inspectDevice()
                val summary = "Hardware Tier: ${p.tier.label}\nSafe Model RAM Budget: ${p.safeModelBudgetMb} MB\nRecommended Strategy: ${p.tier.description}"
                ToolCallTrace(toolName, args, summary, System.currentTimeMillis() - start, "OK")
            }

            "web_fetch_tool" -> {
                val targetUrl = args.trim().ifEmpty { "https://example.com" }
                val result = networkGate.fetchUrlGuarded(targetUrl)
                val latency = System.currentTimeMillis() - start
                if (result.isSuccess) {
                    ToolCallTrace(toolName, targetUrl, result.getOrThrow().take(500), latency, "OK")
                } else {
                    val err = result.exceptionOrNull()
                    val status = if (err is AirGapBlockedException) "BLOCKED_AIRGAP" else "ERROR"
                    ToolCallTrace(toolName, targetUrl, err?.message ?: "Blocked", latency, status)
                }
            }

            else -> ToolCallTrace(toolName, args, "Unknown tool '$toolName'", System.currentTimeMillis() - start, "ERROR")
        }
    }

    private fun evaluateMath(expression: String): Double {
        val clean = expression.replace(" ", "")
        var pos = -1
        var ch = 0

        fun nextChar() {
            ch = if (++pos < clean.length) clean[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        lateinit var parseExpression: () -> Double

        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                eat(')'.code)
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = clean.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code) {
                while (ch in 'a'.code..'z'.code) nextChar()
                val func = clean.substring(startPos, pos)
                x = parseFactor()
                x = when (func) {
                    "sqrt" -> sqrt(x)
                    "sin" -> sin(Math.toRadians(x))
                    "cos" -> cos(Math.toRadians(x))
                    "ln" -> ln(x)
                    else -> throw IllegalArgumentException("Unknown function: $func")
                }
            } else {
                throw IllegalArgumentException("Unexpected character: ${ch.toChar()}")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }

        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> x /= parseFactor()
                    else -> return x
                }
            }
        }

        parseExpression = {
            var x = parseTerm()
            var parsing = true
            while (parsing) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> parsing = false
                }
            }
            x
        }

        nextChar()
        val result = parseExpression()
        if (pos < clean.length) throw IllegalArgumentException("Unexpected trailing input")
        return result
    }
}
