package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.TaskConfigEntity
import com.example.data.prefs.AssistanceJobType
import com.example.data.prefs.ForgeSettings
import com.example.data.prefs.LowRamImageMode
import com.example.engine.DeviceHardwareProfile
import com.example.engine.DeviceHardwareTier
import com.example.engine.EngineRuntimeStatus
import com.example.engine.TelemetrySnapshot
import com.example.ui.ImageProgressUi
import com.example.ui.components.AirGapNoticePill
import java.io.File

@Composable
fun StudioScreen(
    settings: ForgeSettings,
    telemetry: TelemetrySnapshot,
    deviceProfile: DeviceHardwareProfile,
    runtimeStatus: EngineRuntimeStatus,
    taskConfigs: List<TaskConfigEntity>,
    messages: List<ChatMessageEntity>,
    streamingReply: String,
    generatedImages: List<GeneratedImageEntity>,
    imageProgress: ImageProgressUi,
    onSelectJobType: (AssistanceJobType) -> Unit,
    onAutoConfigure: () -> Unit,
    onSendPrompt: (String, Uri?) -> Unit,
    onClearChat: () -> Unit,
    onSetLowRamMode: (LowRamImageMode) -> Unit,
    onSetLowRamTileSize: (Int) -> Unit,
    onSetLowRamOffload: (Boolean) -> Unit,
    onSetCompactBuffers: (Boolean) -> Unit,
    onGenerateImage: (String, String, Int, Int, Long, Uri?) -> Unit,
    onDeleteImage: (GeneratedImageEntity) -> Unit
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Chat & Tools, 1 = Imagine Studio

    LaunchedEffect(settings.activeJobType) {
        if (settings.activeJobType == AssistanceJobType.IMAGE_SYNTHESIS) {
            modeIndex = 1
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-mode switcher + Job preset strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Filled.Chat, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_chat")
                ) {
                    Text("Local Chat")
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Filled.Image, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_imagine")
                ) {
                    Text("Imagine")
                }
            }

            OutlinedButton(
                onClick = onAutoConfigure,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("studio_auto_config_btn")
            ) {
                Icon(Icons.Filled.Tune, null, Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Auto-Tune", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Assistance Job Presets row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistanceJobType.entries.forEach { job ->
                val selected = settings.activeJobType == job
                FilterChip(
                    selected = selected,
                    onClick = {
                        onSelectJobType(job)
                        if (job == AssistanceJobType.IMAGE_SYNTHESIS) modeIndex = 1
                    },
                    label = { Text(job.shortLabel) },
                    modifier = Modifier.testTag("job_chip_${job.name.lowercase()}")
                )
            }
        }

        if (modeIndex == 0) {
            ChatAndToolsPane(
                settings = settings,
                runtimeStatus = runtimeStatus,
                activeConfig = taskConfigs.find { it.jobType == settings.activeJobType.name },
                messages = messages,
                streamingReply = streamingReply,
                onSendPrompt = onSendPrompt,
                onClearChat = onClearChat,
                modifier = Modifier.weight(1f)
            )
        } else {
            ImagineLowRamPane(
                settings = settings,
                telemetry = telemetry,
                deviceProfile = deviceProfile,
                generatedImages = generatedImages,
                imageProgress = imageProgress,
                onSetLowRamMode = onSetLowRamMode,
                onSetLowRamTileSize = onSetLowRamTileSize,
                onSetLowRamOffload = onSetLowRamOffload,
                onSetCompactBuffers = onSetCompactBuffers,
                onGenerateImage = onGenerateImage,
                onDeleteImage = onDeleteImage,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChatAndToolsPane(
    settings: ForgeSettings,
    runtimeStatus: EngineRuntimeStatus,
    activeConfig: TaskConfigEntity?,
    messages: List<ChatMessageEntity>,
    streamingReply: String,
    onSendPrompt: (String, Uri?) -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedUri = uri
    }

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Active task profile summary strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = activeConfig?.autoConfiguredReason ?: "${settings.activeJobType.displayName} • Offline Ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onClearChat,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Offline tool quick-test chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickTools = listOf(
                "RAM & Battery" to "Inspect phone battery, temperature, and RAM telemetry",
                "Math Tool" to "calc sqrt(144) * 32 + 64",
                "IDE Files" to "List active IDE workspace project files",
                "Audit Logs" to "Query recent local SQLite model logs",
                "Test Air-Gap Web" to "Fetch https://example.com online"
            )
            quickTools.forEach { (label, prompt) ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable { onSendPrompt(prompt, null) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Build,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(messages, key = { it.id }) { msg ->
                when (msg.role) {
                    "USER" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(0.86f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                                    if (msg.attachedImageUri != null) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "[Attached local image via Photo Picker]",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "TOOL" -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (msg.toolPayload?.contains("BLOCKED") == true) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                                }
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "TOOL • ${msg.toolName} (${msg.toolPayload ?: "OK"})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (msg.toolPayload?.contains("BLOCKED") == true) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    }
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    else -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = msg.modelName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (msg.tokensPerSec > 0f) {
                                        Text(
                                            text = "${String.format("%.1f", msg.tokensPerSec)} tok/s • ${msg.latencyMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            if (streamingReply.isNotEmpty() || runtimeStatus.isBusy) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = streamingReply.ifEmpty { "Running local inference on ${runtimeStatus.backend}..." },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        // Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (attachedUri != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            "Image attached for local vision/palette context",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { attachedUri = null }) { Text("Remove") }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_attach_image_btn")
                    ) {
                        Icon(
                            Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Attach image via Photo Picker",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Prompt local model or run offline tools...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_prompt_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() && !runtimeStatus.isBusy) {
                                onSendPrompt(inputText, attachedUri)
                                inputText = ""
                                attachedUri = null
                            }
                        },
                        enabled = inputText.isNotBlank() && !runtimeStatus.isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send prompt to local model",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagineLowRamPane(
    settings: ForgeSettings,
    telemetry: TelemetrySnapshot,
    deviceProfile: DeviceHardwareProfile,
    generatedImages: List<GeneratedImageEntity>,
    imageProgress: ImageProgressUi,
    onSetLowRamMode: (LowRamImageMode) -> Unit,
    onSetLowRamTileSize: (Int) -> Unit,
    onSetLowRamOffload: (Boolean) -> Unit,
    onSetCompactBuffers: (Boolean) -> Unit,
    onGenerateImage: (String, String, Int, Int, Long, Uri?) -> Unit,
    onDeleteImage: (GeneratedImageEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var prompt by remember { mutableStateOf("Cybernetic neural foundry core glowing in obsidian darkroom") }
    var stylePreset by remember { mutableStateOf("Cyber Blueprint") }
    var targetSize by remember { mutableIntStateOf(512) }
    var stepsSlider by remember { mutableFloatStateOf(12f) }
    var seed by remember { mutableStateOf("1337") }
    var refImageUri by remember { mutableStateOf<Uri?>(null) }
    var showLowRamControls by remember { mutableStateOf(true) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) refImageUri = uri
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                        Text("Imagine Local Image Creator", style = MaterialTheme.typography.titleMedium)
                        AirGapNoticePill(settings.onlineEnabled)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Image Prompt") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imagine_prompt_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Cyber Blueprint", "Neon Arcade", "Pixel Sprite", "Organic Shader").forEach { style ->
                            FilterChip(
                                selected = stylePreset == style,
                                onClick = { stylePreset = style },
                                label = { Text(style) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(512, 768, 1024).forEach { res ->
                                FilterChip(
                                    selected = targetSize == res,
                                    onClick = { targetSize = res },
                                    label = { Text("${res}px") }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (refImageUri != null) "Ref Set" else "Ref Photo")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Denoise Steps: ${stepsSlider.toInt()} • Seed: $seed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = stepsSlider,
                        onValueChange = { stepsSlider = it },
                        valueRange = 4f..24f,
                        steps = 19
                    )

                    // Low-RAM Configuration Card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLowRamControls = !showLowRamControls }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.Memory,
                                        null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Low-RAM Image Engine (${telemetry.availRamMb} MB free)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    if (showLowRamControls) "Hide" else "Configure",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            AnimatedVisibility(visible = showLowRamControls) {
                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        LowRamImageMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = settings.lowRamImageMode == mode,
                                                onClick = { onSetLowRamMode(mode) },
                                                label = { Text(mode.label.substringBefore(" (")) },
                                                modifier = Modifier.testTag("lowram_mode_${mode.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (deviceProfile.tier == DeviceHardwareTier.LOW_RAM_EDGE) {
                                            "Recommended for your ${deviceProfile.totalRamMb}MB phone: Tiled + LLM offload prevents OOM on 768px/1024px."
                                        } else {
                                            settings.lowRamImageMode.subtitle
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Tile Size:", style = MaterialTheme.typography.labelMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(128, 256, 384).forEach { tile ->
                                                FilterChip(
                                                    selected = settings.lowRamTileSizePx == tile,
                                                    onClick = { onSetLowRamTileSize(tile) },
                                                    label = { Text("${tile}px") }
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Offload LLM before image", style = MaterialTheme.typography.bodySmall)
                                        Switch(
                                            checked = settings.lowRamSequentialOffload,
                                            onCheckedChange = onSetLowRamOffload
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Compact RGB_565 buffers (50% RAM)", style = MaterialTheme.typography.bodySmall)
                                        Switch(
                                            checked = settings.lowRamCompactBuffers,
                                            onCheckedChange = onSetCompactBuffers
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    if (imageProgress.isGenerating) {
                        LinearProgressIndicator(
                            progress = { imageProgress.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            imageProgress.stage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    Button(
                        onClick = {
                            onGenerateImage(
                                prompt,
                                stylePreset,
                                targetSize,
                                stepsSlider.toInt(),
                                seed.toLongOrNull() ?: 1337L,
                                refImageUri
                            )
                        },
                        enabled = !imageProgress.isGenerating && prompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imagine_generate_btn")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Synthesize Offline Image")
                    }
                }
            }
        }

        if (generatedImages.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_studio_core_1796899408366),
                            contentDescription = "LocalForge Neural Studio core artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Local Imagine Gallery Ready", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Images synthesize locally on-device. Use Low-RAM Tiled mode to render up to 1024px safely on memory-constrained phones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(generatedImages, key = { it.id }) { img ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column {
                        val file = remember(img.filePath) { File(img.filePath) }
                        if (file.exists()) {
                            Image(
                                painter = rememberAsyncImagePainter(model = file),
                                contentDescription = img.prompt,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Image file missing", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(img.prompt, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${img.widthPx}x${img.heightPx} • ${if (img.lowRamTiled) "Tiled ${img.tileSizePx}px" else "Full"} • Peak ${img.peakRamMb}MB • ${img.generationMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onDeleteImage(img) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete image")
                            }
                        }
                    }
                }
            }
        }
    }
}
