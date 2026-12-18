package com.example.engine

import com.example.data.local.IdeFileEntity
import com.example.data.local.IdeProjectEntity
import com.example.data.local.LocalModelEntity
import com.example.data.local.TuningDatasetEntity
import com.example.data.local.TuningJobEntity

object SeedData {

    fun defaultModels(): List<LocalModelEntity> = listOf(
        LocalModelEntity(
            id = "builtin-forge-coder-q4",
            displayName = "Forge-Core 1.1B (Built-in Offline)",
            modality = "TEXT_LLM",
            source = "BUILTIN",
            format = "BUILTIN",
            filePath = "",
            fileSizeBytes = 14_800_000L,
            quantization = "Q4_K_M",
            parameterBillions = 1.1f,
            estimatedRamMb = 180,
            sha256Prefix = "builtin-9a4e1c",
            tensorSummaryJson = """{"layers":16,"hiddenDim":1024,"heads":16,"vocab":32000,"kvCacheMb":48}""",
            isDownloaded = true,
            isActive = true,
            systemPromptOverride = "LocalForge Offline Neural Core with structured tool calling and IDE code generation."
        ),
        LocalModelEntity(
            id = "builtin-forge-imagine-v1",
            displayName = "Forge-Imagine Pixel & Shader Diffusion",
            modality = "IMAGE_GEN",
            source = "BUILTIN",
            format = "BUILTIN",
            filePath = "",
            fileSizeBytes = 12_200_000L,
            quantization = "INT8",
            parameterBillions = 0.45f,
            estimatedRamMb = 140,
            sha256Prefix = "builtin-6d20f8",
            tensorSummaryJson = """{"unetBlocks":8,"latentChannels":4,"tileCapable":true,"rgb565Ready":true}""",
            isDownloaded = true,
            isActive = true
        ),
        LocalModelEntity(
            id = "catalog-qwen3-0.6b-litertlm",
            displayName = "Qwen3 0.6B (LiteRT-LM)",
            modality = "TEXT_LLM",
            source = "CATALOG",
            format = "LITERTLM",
            filePath = "",
            fileSizeBytes = 610_000_000L,
            quantization = "INT4",
            parameterBillions = 0.6f,
            estimatedRamMb = 720,
            sha256Prefix = "qwen3-06b-int4",
            tensorSummaryJson = """{"layers":28,"hiddenDim":1024,"heads":16,"vocab":151936,"kvCacheMb":128}""",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
            isDownloaded = false,
            isActive = false
        ),
        LocalModelEntity(
            id = "catalog-gemma4-e2b-litertlm",
            displayName = "Gemma 4 E2B IT (LiteRT-LM)",
            modality = "TEXT_LLM",
            source = "CATALOG",
            format = "LITERTLM",
            filePath = "",
            fileSizeBytes = 2_600_000_000L,
            quantization = "INT4",
            parameterBillions = 2.6f,
            estimatedRamMb = 2900,
            sha256Prefix = "gemma4-e2b-int4",
            tensorSummaryJson = """{"layers":26,"hiddenDim":2048,"heads":8,"vocab":256000,"kvCacheMb":384}""",
            downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            isDownloaded = false,
            isActive = false
        ),
        LocalModelEntity(
            id = "catalog-mobilediffusion-tflite",
            displayName = "MobileDiffusion Tiled (LiteRT .tflite)",
            modality = "IMAGE_GEN",
            source = "CATALOG",
            format = "TFLITE",
            filePath = "",
            fileSizeBytes = 940_000_000L,
            quantization = "FP16",
            parameterBillions = 0.9f,
            estimatedRamMb = 1450,
            sha256Prefix = "mobilediff-fp16",
            tensorSummaryJson = """{"unetBlocks":12,"latentDim":64,"tileCapable":true,"supportsLowRamOffload":true}""",
            downloadUrl = "https://huggingface.co/litert-community/MobileDiffusion-LiteRT/resolve/main/mobilediffusion_fp16.tflite",
            isDownloaded = false,
            isActive = false
        )
    )

    fun defaultIdeProjects(): Pair<List<IdeProjectEntity>, List<IdeFileEntity>> {
        val proj1 = IdeProjectEntity(
            id = "proj-neon-breaker",
            name = "Neon Brick Breaker",
            targetType = "CANVAS_GAME",
            templateTag = "Arcade Canvas Game",
            description = "Touch-controlled offline HTML5 Canvas arcade game with particle bursts and combo multipliers.",
            lastBuildStatus = "READY"
        )
        val proj2 = IdeProjectEntity(
            id = "proj-orbital-sandbox",
            name = "Orbital Gravity Lab",
            targetType = "CANVAS_GAME",
            templateTag = "Physics Sandbox",
            description = "Interactive n-body orbital gravity simulator running 100% offline in Canvas.",
            lastBuildStatus = "READY"
        )
        val proj3 = IdeProjectEntity(
            id = "proj-compose-tracker",
            name = "Offline Habit Forge",
            targetType = "KOTLIN_COMPOSE",
            templateTag = "Kotlin / Jetpack Compose",
            description = "Clean Material 3 Jetpack Compose multi-file Android module ready for ZIP export.",
            lastBuildStatus = "READY"
        )

        val files = listOf(
            IdeFileEntity(
                projectId = proj1.id,
                fileName = "index.html",
                language = "HTML",
                content = """<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body { background: #070B12; color: #E2E8F0; font-family: monospace; overflow: hidden; touch-action: none; }
  canvas { display: block; width: 100vw; height: 100vh; }
  #hud { position: fixed; top: 10px; left: 12px; right: 12px; display: flex; justify-content: space-between; font-size: 13px; color: #22D3EE; pointer-events: none; }
</style>
</head>
<body>
<div id="hud"><span id="score">SCORE: 0</span><span id="lives">LIVES: 3</span></div>
<canvas id="game"></canvas>
<script src="game.js"></script>
</body>
</html>"""
            ),
            IdeFileEntity(
                projectId = proj1.id,
                fileName = "game.js",
                language = "JS",
                content = """const canvas = document.getElementById('game');
const ctx = canvas.getContext('2d');
let W = canvas.width = window.innerWidth;
let H = canvas.height = window.innerHeight;
let score = 0, lives = 3;
const paddle = { w: Math.min(110, W * 0.28), h: 14, x: W / 2 - 55, y: H - 56 };
const ball = { x: W / 2, y: H - 80, vx: 3.4, vy: -3.8, r: 8 };
const bricks = [];
const cols = 6, rows = 5;
const bw = (W - 40) / cols, bh = 22;
for (let r = 0; r < rows; r++) {
  for (let c = 0; c < cols; c++) {
    bricks.push({ x: 20 + c * bw + 3, y: 58 + r * (bh + 6), w: bw - 6, h: bh, alive: true, hue: 185 + r * 26 });
  }
}
const particles = [];
function spawnSparks(x, y, color) {
  for (let i = 0; i < 10; i++) {
    particles.push({ x, y, vx: (Math.random() - 0.5) * 5, vy: (Math.random() - 0.5) * 5, life: 24, color });
  }
}
function movePaddle(clientX) {
  paddle.x = Math.max(8, Math.min(W - paddle.w - 8, clientX - paddle.w / 2));
}
canvas.addEventListener('touchmove', e => { e.preventDefault(); movePaddle(e.touches[0].clientX); }, { passive: false });
canvas.addEventListener('mousemove', e => movePaddle(e.clientX));
function loop() {
  ctx.fillStyle = 'rgba(7, 11, 18, 0.35)';
  ctx.fillRect(0, 0, W, H);
  ball.x += ball.vx; ball.y += ball.vy;
  if (ball.x < ball.r || ball.x > W - ball.r) ball.vx *= -1;
  if (ball.y < ball.r + 36) ball.vy *= -1;
  if (ball.y > paddle.y - ball.r && ball.y < paddle.y + paddle.h && ball.x > paddle.x && ball.x < paddle.x + paddle.w && ball.vy > 0) {
    const offset = (ball.x - (paddle.x + paddle.w / 2)) / (paddle.w / 2);
    ball.vx = offset * 4.8;
    ball.vy = -Math.abs(ball.vy) * 1.02;
    spawnSparks(ball.x, paddle.y, '#22D3EE');
  }
  if (ball.y > H + 20) {
    lives--;
    document.getElementById('lives').textContent = 'LIVES: ' + lives;
    if (lives <= 0) { lives = 3; score = 0; bricks.forEach(b => b.alive = true); }
    ball.x = W / 2; ball.y = H - 90; ball.vx = 3.2; ball.vy = -3.8;
  }
  bricks.forEach(b => {
    if (!b.alive) return;
    if (ball.x > b.x && ball.x < b.x + b.w && ball.y > b.y && ball.y < b.y + b.h) {
      b.alive = false; ball.vy *= -1; score += 25;
      document.getElementById('score').textContent = 'SCORE: ' + score;
      spawnSparks(b.x + b.w / 2, b.y + b.h / 2, '#F59E0B');
    } else {
      ctx.fillStyle = `hsl(${'$'}{b.hue}, 88%, 55%)`;
      ctx.fillRect(b.x, b.y, b.w, b.h);
    }
  });
  for (let i = particles.length - 1; i >= 0; i--) {
    const p = particles[i];
    p.x += p.vx; p.y += p.vy; p.life--;
    ctx.fillStyle = p.color;
    ctx.fillRect(p.x, p.y, 3, 3);
    if (p.life <= 0) particles.splice(i, 1);
  }
  ctx.fillStyle = '#22D3EE';
  ctx.fillRect(paddle.x, paddle.y, paddle.w, paddle.h);
  ctx.beginPath();
  ctx.arc(ball.x, ball.y, ball.r, 0, Math.PI * 2);
  ctx.fillStyle = '#F59E0B';
  ctx.fill();
  requestAnimationFrame(loop);
}
loop();"""
            ),
            IdeFileEntity(
                projectId = proj2.id,
                fileName = "index.html",
                language = "HTML",
                content = """<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
  body { margin: 0; background: #05080E; overflow: hidden; font-family: monospace; color: #22D3EE; touch-action: none; }
  #tip { position: fixed; top: 10px; left: 12px; font-size: 12px; pointer-events: none; }
</style>
</head>
<body>
<div id="tip">TAP ANYWHERE TO SPAWN ORBITAL BODY</div>
<canvas id="sim"></canvas>
<script>
const c = document.getElementById('sim'), ctx = c.getContext('2d');
let W = c.width = innerWidth, H = c.height = innerHeight;
const star = { x: W/2, y: H/2, m: 3200 };
const bodies = Array.from({length: 14}, (_, i) => {
  const r = 65 + i * 11, a = i * 0.8;
  const v = Math.sqrt(star.m / r) * 0.42;
  return { x: star.x + Math.cos(a)*r, y: star.y + Math.sin(a)*r, vx: -Math.sin(a)*v, vy: Math.cos(a)*v, hue: 170 + i*12 };
});
c.addEventListener('pointerdown', e => {
  const dx = e.clientX - star.x, dy = e.clientY - star.y;
  const d = Math.max(40, Math.hypot(dx, dy));
  const v = Math.sqrt(star.m / d) * 0.42;
  bodies.push({ x: e.clientX, y: e.clientY, vx: -dy/d*v, vy: dx/d*v, hue: Math.random()*360 });
});
function tick() {
  ctx.fillStyle = 'rgba(5, 8, 14, 0.22)';
  ctx.fillRect(0, 0, W, H);
  ctx.beginPath(); ctx.arc(star.x, star.y, 16, 0, Math.PI*2); ctx.fillStyle = '#F59E0B'; ctx.fill();
  bodies.forEach(b => {
    const dx = star.x - b.x, dy = star.y - b.y;
    const distSq = Math.max(400, dx*dx + dy*dy), dist = Math.sqrt(distSq);
    const f = star.m / distSq * 0.16;
    b.vx += (dx/dist)*f; b.vy += (dy/dist)*f;
    b.x += b.vx; b.y += b.vy;
    ctx.beginPath(); ctx.arc(b.x, b.y, 4, 0, Math.PI*2);
    ctx.fillStyle = `hsl(${'$'}{b.hue}, 90%, 60%)`; ctx.fill();
  });
  requestAnimationFrame(tick);
}
tick();
</script>
</body>
</html>"""
            ),
            IdeFileEntity(
                projectId = proj3.id,
                fileName = "HabitForgeScreen.kt",
                language = "KOTLIN",
                content = """package com.localforge.generated.habits

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class HabitItem(val id: Int, val title: String, val streak: Int, val doneToday: Boolean)

@Composable
fun HabitForgeScreen() {
    var habits by remember {
        mutableStateOf(
            listOf(
                HabitItem(1, "Run offline neural benchmark", 5, true),
                HabitItem(2, "Export daily model telemetry", 3, false),
                HabitItem(3, "Refine LoRA dataset samples", 7, false)
            )
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Offline Habit Forge", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(habits, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text("${'$'}{item.streak} day streak", style = MaterialTheme.typography.bodySmall)
                        }
                        Checkbox(
                            checked = item.doneToday,
                            onCheckedChange = { checked ->
                                habits = habits.map { if (it.id == item.id) it.copy(doneToday = checked) else it }
                            }
                        )
                    }
                }
            }
        }
    }
}"""
            )
        )
        return listOf(proj1, proj2, proj3) to files
    }

    fun defaultDatasets(): List<TuningDatasetEntity> = listOf(
        TuningDatasetEntity(
            name = "kotlin-compose-offline-patterns.jsonl",
            taskDomain = "Coding & IDE",
            sampleCount = 48,
            jsonlPreview = """{"instruction":"Create a Jetpack Compose M3 card with live RAM bar","output":"Card { LinearProgressIndicator(...) }"}
{"instruction":"Write an HTML5 Canvas particle explosion","output":"function spawnParticles(x, y) { ... }"}"""
        ),
        TuningDatasetEntity(
            name = "device-tool-agent-calls.jsonl",
            taskDomain = "Tool Calling",
            sampleCount = 32,
            jsonlPreview = """{"instruction":"Check battery temperature and free RAM","output":"CALL: device_telemetry()"}
{"instruction":"Evaluate frame budget for 60fps","output":"CALL: math_eval_engine(1000/60)"}"""
        )
    )

    fun defaultTuningJobs(): List<TuningJobEntity> = listOf(
        TuningJobEntity(
            jobName = "Forge-Coder LoRA r=8 (Compose)",
            baseModelId = "builtin-forge-coder-q4",
            tuningMode = "LORA_ADAPTER",
            datasetName = "kotlin-compose-offline-patterns.jsonl",
            loraRank = 8,
            loraAlpha = 16,
            learningRate = 0.0002f,
            epochs = 3,
            quantProfile = "Q4_K_M",
            progressPct = 100,
            currentLoss = 0.412f,
            lossHistoryCsv = "1.84,1.32,0.91,0.68,0.52,0.41",
            status = "DEPLOYED",
            checkpointPath = "checkpoints/forge_coder_lora_r8.safetensors.json"
        )
    )
}
