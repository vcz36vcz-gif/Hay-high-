package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.IdeFileEntity
import com.example.data.local.IdeProjectEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.ByteArrayInputStream

@Composable
fun IdeScreen(
    projects: List<IdeProjectEntity>,
    selectedProjectId: String,
    files: List<IdeFileEntity>,
    onlineEnabled: Boolean,
    isIdeBusy: Boolean,
    onSelectProject: (String) -> Unit,
    onCreateProject: (String, String) -> Unit,
    onUpdateFileContent: (IdeFileEntity, String) -> Unit,
    onAskAiBuild: (String, IdeFileEntity?) -> Unit,
    onExportZip: (Uri) -> Unit
) {
    val activeProject = projects.find { it.id == selectedProjectId } ?: projects.firstOrNull()
    var selectedFileId by remember(selectedProjectId, files) {
        mutableStateOf(files.firstOrNull()?.id)
    }
    val activeFile = files.find { it.id == selectedFileId } ?: files.firstOrNull()

    var editorText by remember(activeFile?.id, activeFile?.content) {
        mutableStateOf(activeFile?.content ?: "")
    }
    var aiPrompt by remember { mutableStateOf("") }
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Code + AI, 1 = Live Runner / Preview
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var runNonce by remember { mutableIntStateOf(0) }

    val zipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportZip(uri)
    }

    LaunchedEffect(files) {
        if (activeFile == null && files.isNotEmpty()) {
            selectedFileId = files.first().id
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Project switcher + New + ZIP Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                projects.forEach { proj ->
                    FilterChip(
                        selected = proj.id == activeProject?.id,
                        onClick = { onSelectProject(proj.id) },
                        label = { Text(proj.name) },
                        modifier = Modifier.testTag("ide_proj_${proj.id}")
                    )
                }
            }
            IconButton(
                onClick = { showNewProjectDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ide_new_project_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create new IDE project")
            }
            IconButton(
                onClick = {
                    val safeName = (activeProject?.name ?: "localforge_project")
                        .lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    zipLauncher.launch("${safeName}.zip")
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ide_export_zip_btn")
            ) {
                Icon(Icons.Filled.Archive, contentDescription = "Export project ZIP")
            }
        }

        // Mode switcher (Code + AI vs Live Sandbox / Kotlin Preview)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = viewMode == 0,
                    onClick = { viewMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Filled.Code, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("ide_mode_code")
                ) {
                    Text("Code & AI")
                }
                SegmentedButton(
                    selected = viewMode == 1,
                    onClick = {
                        if (activeFile != null && editorText != activeFile.content) {
                            onUpdateFileContent(activeFile, editorText)
                        }
                        runNonce++
                        viewMode = 1
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("ide_mode_run")
                ) {
                    Text(if (activeProject?.targetType == "KOTLIN_COMPOSE") "Preview & Export" else "Play Sandbox")
                }
            }

            if (activeProject != null) {
                Text(
                    text = activeProject.templateTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (isIdeBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (viewMode == 0) {
            // File tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                files.forEach { file ->
                    FilterChip(
                        selected = file.id == activeFile?.id,
                        onClick = {
                            if (activeFile != null && editorText != activeFile.content) {
                                onUpdateFileContent(activeFile, editorText)
                            }
                            selectedFileId = file.id
                        },
                        label = { Text("${file.fileName} (${file.language})") }
                    )
                }
            }

            // Monospace Code Editor
            OutlinedTextField(
                value = editorText,
                onValueChange = { editorText = it },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("ide_code_editor")
            )

            // AI Code Builder Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickBuilds = if (activeProject?.targetType == "KOTLIN_COMPOSE") {
                            listOf("Add offline timer card", "Build habit tracker", "Add settings screen")
                        } else {
                            listOf("Build Snake game", "Build Space Shooter", "Make ball faster")
                        }
                        quickBuilds.forEach { suggestion ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                TextButton(
                                    onClick = { onAskAiBuild(suggestion, activeFile) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text(suggestion, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = aiPrompt,
                            onValueChange = { aiPrompt = it },
                            placeholder = { Text("Ask local AI to build or modify this app/game...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ide_ai_prompt_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (aiPrompt.isNotBlank()) {
                                    onAskAiBuild(aiPrompt, activeFile)
                                    aiPrompt = ""
                                }
                            },
                            enabled = !isIdeBusy && aiPrompt.isNotBlank(),
                            modifier = Modifier.testTag("ide_ai_generate_btn")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Build")
                        }
                    }
                }
            }
        } else {
            // Live Runner / Kotlin Preview
            if (activeProject?.targetType == "KOTLIN_COMPOSE") {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Kotlin & Jetpack Compose Module Ready",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Files (${files.size}): ${files.joinToString { it.fileName }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "LocalForge keeps your device Play-compliant by exporting clean Kotlin Compose source bundles (.zip) rather than side-loading unsigned APKs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val safeName = activeProject.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                    zipLauncher.launch("${safeName}_kotlin.zip")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Archive, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Export Multi-File Kotlin ZIP")
                            }
                        }
                    }

                    // Structural preview of the Compose code
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Source Summary (${activeFile?.fileName ?: ""})", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = activeFile?.content?.take(800) ?: "",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            } else {
                // Offline HTML5 Canvas Sandbox Runner
                val htmlBundle = remember(files, runNonce) { buildOfflineHtmlBundle(files) }
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (onlineEnabled) "Sandbox Running (Network Permitted)" else "Air-Gapped Canvas Sandbox (Zero Network)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        OutlinedButton(
                            onClick = { runNonce++ },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restart", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        OfflineCanvasWebView(
                            htmlContent = htmlBundle,
                            runNonce = runNonce,
                            onlineEnabled = onlineEnabled,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("CANVAS_GAME") }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("New Offline IDE Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project Name") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = target == "CANVAS_GAME",
                            onClick = { target = "CANVAS_GAME" },
                            label = { Text("Canvas Game") }
                        )
                        FilterChip(
                            selected = target == "KOTLIN_COMPOSE",
                            onClick = { target = "KOTLIN_COMPOSE" },
                            label = { Text("Kotlin Compose") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onCreateProject(name, target)
                        showNewProjectDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewProjectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun buildOfflineHtmlBundle(files: List<IdeFileEntity>): String {
    val htmlFile = files.find { it.fileName.endsWith(".html", ignoreCase = true) }?.content
        ?: "<html><body style='background:#070B12;color:#22D3EE;font-family:monospace'><h3>No index.html</h3></body></html>"
    val jsFiles = files.filter { it.fileName.endsWith(".js", ignoreCase = true) }
    var merged = htmlFile
    jsFiles.forEach { js ->
        val scriptTag = "<script src=\"${js.fileName}\"></script>"
        merged = if (merged.contains(scriptTag)) {
            merged.replace(scriptTag, "<script>\n${js.content}\n</script>")
        } else {
            merged.replace("</body>", "<script>\n${js.content}\n</script></body>")
        }
    }
    return merged
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfflineCanvasWebView(
    htmlContent: String,
    runNonce: Int,
    onlineEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = !onlineEnabled
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val url = request?.url?.toString() ?: return null
                        if (!onlineEnabled && !url.startsWith("https://localforge.sandbox") && !url.startsWith("data:")) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                loadDataWithBaseURL("https://localforge.sandbox/", htmlContent, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.settings.blockNetworkLoads = !onlineEnabled
            val tagKey = runNonce to htmlContent.hashCode()
            if (webView.tag != tagKey) {
                webView.tag = tagKey
                webView.loadDataWithBaseURL("https://localforge.sandbox/", htmlContent, "text/html", "UTF-8", null)
            }
        }
    )
}
