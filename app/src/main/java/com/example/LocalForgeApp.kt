package com.example

import android.app.Application
import com.example.data.local.ForgeDatabase
import com.example.data.prefs.ForgePreferences
import com.example.data.repo.ForgeRepository
import com.example.engine.BenchmarkRunner
import com.example.engine.DeviceCapabilityProfiler
import com.example.engine.FineTuneScheduler
import com.example.engine.HardwareTelemetryService
import com.example.engine.LocalInferenceRouter
import com.example.engine.LowRamImagePipeline
import com.example.engine.NetworkGate
import com.example.engine.OfflineToolEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val preferences = ForgePreferences(app)
    val database = ForgeDatabase.getInstance(app)
    val telemetry = HardwareTelemetryService(app)
    val profiler = DeviceCapabilityProfiler(telemetry)
    val networkGate = NetworkGate(preferences, database.modelLogDao(), telemetry)
    val toolEngine = OfflineToolEngine(
        telemetry = telemetry,
        profiler = profiler,
        networkGate = networkGate,
        ideDao = database.ideDao(),
        logDao = database.modelLogDao()
    )
    val inferenceRouter = LocalInferenceRouter(
        context = app,
        toolEngine = toolEngine,
        telemetry = telemetry,
        logDao = database.modelLogDao()
    )
    val imagePipeline = LowRamImagePipeline(app, telemetry)
    val benchmarkRunner = BenchmarkRunner(
        telemetry = telemetry,
        profiler = profiler,
        inferenceRouter = inferenceRouter,
        toolEngine = toolEngine,
        imagePipeline = imagePipeline,
        benchmarkDao = database.benchmarkRunDao(),
        logDao = database.modelLogDao()
    )
    val fineTuneScheduler = FineTuneScheduler(
        context = app,
        tuningDao = database.tuningDao(),
        modelDao = database.localModelDao(),
        taskConfigDao = database.taskConfigDao(),
        logDao = database.modelLogDao(),
        telemetry = telemetry
    )
    val repository = ForgeRepository(
        context = app,
        db = database,
        profiler = profiler,
        networkGate = networkGate
    )
}

class LocalForgeApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureSeededAndAutoConfigured()
        }
    }
}
