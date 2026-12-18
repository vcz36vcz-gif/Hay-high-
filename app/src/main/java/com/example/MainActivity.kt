package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.components.GlobalHardwareBar
import com.example.ui.components.ThemePickerSheet
import com.example.ui.screens.IdeScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.TuneScreen
import com.example.ui.screens.WeightsScreen
import com.example.ui.theme.LocalForgeTheme

const val ROUTE_STUDIO = "studio"
const val ROUTE_IDE = "ide"
const val ROUTE_WEIGHTS = "weights"
const val ROUTE_TUNE = "tune"
const val ROUTE_MONITOR = "monitor"

private data class ForgeDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val forgeDestinations = listOf(
    ForgeDestination(ROUTE_STUDIO, "Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    ForgeDestination(ROUTE_IDE, "IDE", Icons.Filled.Code, Icons.Outlined.Code),
    ForgeDestination(ROUTE_WEIGHTS, "Weights", Icons.Filled.Memory, Icons.Outlined.Memory),
    ForgeDestination(ROUTE_TUNE, "Tune", Icons.Filled.Tune, Icons.Outlined.Tune),
    ForgeDestination(ROUTE_MONITOR, "Monitor", Icons.Filled.Speed, Icons.Outlined.Speed)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LocalForgeRoot()
        }
    }
}

@Composable
fun LocalForgeRoot(viewModel: MainViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetrySnapshot.collectAsStateWithLifecycle()
    val deviceProfile by viewModel.deviceProfile.collectAsStateWithLifecycle()
    val runtimeStatus by viewModel.runtimeStatus.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val taskConfigs by viewModel.taskConfigs.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val benchmarkProgress by viewModel.benchmarkProgress.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()
    val imageProgress by viewModel.imageProgress.collectAsStateWithLifecycle()
    val ideProjects by viewModel.ideProjects.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val activeProjectFiles by viewModel.activeProjectFiles.collectAsStateWithLifecycle()
    val isIdeBusy by viewModel.ideBusy.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val tuningDatasets by viewModel.tuningDatasets.collectAsStateWithLifecycle()
    val tuningJobs by viewModel.tuningJobs.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_STUDIO
    val snackbarHostState = remember { SnackbarHostState() }
    var showThemePicker by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val activeModelName = remember(models, settings.activeTextModelId, runtimeStatus.loadedModelName) {
        models.find { it.id == settings.activeTextModelId }?.displayName ?: runtimeStatus.loadedModelName
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LocalForgeTheme(themeMode = settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 640.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                topBar = {
                    GlobalHardwareBar(
                        settings = settings,
                        telemetry = telemetry,
                        activeModelName = activeModelName,
                        onToggleOnline = viewModel::toggleOnlineMode,
                        onOpenThemePicker = { showThemePicker = true },
                        onOpenWeightsTab = { navigateTo(ROUTE_WEIGHTS) }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            forgeDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            forgeDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_STUDIO
                        ) {
                            composable(ROUTE_STUDIO) {
                                StudioScreen(
                                    settings = settings,
                                    telemetry = telemetry,
                                    deviceProfile = deviceProfile,
                                    runtimeStatus = runtimeStatus,
                                    taskConfigs = taskConfigs,
                                    messages = messages,
                                    streamingReply = streamingReply,
                                    generatedImages = generatedImages,
                                    imageProgress = imageProgress,
                                    onSelectJobType = viewModel::selectJobType,
                                    onAutoConfigure = viewModel::autoConfigureForDevice,
                                    onSendPrompt = viewModel::sendChatPrompt,
                                    onClearChat = viewModel::clearChatHistory,
                                    onSetLowRamMode = viewModel::setLowRamImageMode,
                                    onSetLowRamTileSize = viewModel::setLowRamTileSize,
                                    onSetLowRamOffload = viewModel::setLowRamSequentialOffload,
                                    onSetCompactBuffers = viewModel::setLowRamCompactBuffers,
                                    onGenerateImage = viewModel::generateLocalImage,
                                    onDeleteImage = viewModel::deleteGeneratedImage
                                )
                            }
                            composable(ROUTE_IDE) {
                                IdeScreen(
                                    projects = ideProjects,
                                    selectedProjectId = selectedProjectId,
                                    files = activeProjectFiles,
                                    onlineEnabled = settings.onlineEnabled,
                                    isIdeBusy = isIdeBusy,
                                    onSelectProject = viewModel::selectIdeProject,
                                    onCreateProject = viewModel::createIdeProject,
                                    onUpdateFileContent = viewModel::updateIdeFileContent,
                                    onAskAiBuild = viewModel::askAiToBuildInIde,
                                    onExportZip = viewModel::exportIdeZipToUri
                                )
                            }
                            composable(ROUTE_WEIGHTS) {
                                WeightsScreen(
                                    settings = settings,
                                    deviceProfile = deviceProfile,
                                    models = models,
                                    taskConfigs = taskConfigs,
                                    downloadProgress = downloadProgress,
                                    onImportSafModel = viewModel::importWeightsFromSaf,
                                    onDownloadCatalogModel = viewModel::downloadCatalogModel,
                                    onActivateModel = viewModel::activateModel,
                                    onDeleteModel = viewModel::deleteImportedModel,
                                    onAutoConfigureDevice = viewModel::autoConfigureForDevice,
                                    onSelectJobPreset = viewModel::selectJobType
                                )
                            }
                            composable(ROUTE_TUNE) {
                                TuneScreen(
                                    activeJobType = settings.activeJobType,
                                    taskConfigs = taskConfigs,
                                    datasets = tuningDatasets,
                                    jobs = tuningJobs,
                                    telemetry = telemetry,
                                    onCreateDataset = viewModel::createDataset,
                                    onLaunchJob = viewModel::launchTuningJob,
                                    onDeployJob = viewModel::deployTuningJob,
                                    onUpdateTaskConfig = viewModel::updateTaskConfig
                                )
                            }
                            composable(ROUTE_MONITOR) {
                                MonitorScreen(
                                    telemetry = telemetry,
                                    benchmarks = benchmarks,
                                    benchmarkProgress = benchmarkProgress,
                                    logs = recentLogs,
                                    onRunBenchmark = viewModel::runBenchmarkSuite,
                                    onRunAllBenchmarks = viewModel::runAllBenchmarks,
                                    onExportLogsToUri = viewModel::exportLogsToUri,
                                    onShareLogs = viewModel::shareLogsViaIntent,
                                    onClearLogs = viewModel::clearLogs
                                )
                            }
                        }
                    }
                }
            }

            if (showThemePicker) {
                ThemePickerSheet(
                    currentTheme = settings.themeMode,
                    onSelectTheme = viewModel::setThemeMode,
                    onDismiss = { showThemePicker = false }
                )
            }
        }
    }
}
