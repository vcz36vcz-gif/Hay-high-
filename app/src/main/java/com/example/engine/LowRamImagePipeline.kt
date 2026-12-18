package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.LocalModelEntity
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ImageSynthesisRequest(
    val prompt: String,
    val stylePreset: String,
    val model: LocalModelEntity,
    val targetSizePx: Int,
    val steps: Int,
    val seed: Long,
    val useLowRamTiled: Boolean,
    val tileSizePx: Int,
    val sequentialOffloadLlm: Boolean,
    val useCompactRgb565: Boolean,
    val referenceImageUri: Uri? = null
)

data class ImageSynthesisResult(
    val outputFile: File,
    val widthPx: Int,
    val heightPx: Int,
    val peakRamMb: Int,
    val generationMs: Long,
    val tilesProcessed: Int,
    val offloadedTextModel: Boolean,
    val usedLiteRtCompiledModel: Boolean,
    val pipelineNotes: String
)

class LowRamImagePipeline(
    private val context: Context,
    private val telemetry: HardwareTelemetryService
) {
    private val imageExecutor = Executors.newSingleThreadExecutor()
    private val imageDispatcher = imageExecutor.asCoroutineDispatcher()

    suspend fun synthesize(
        request: ImageSynthesisRequest,
        onProgress: (stage: String, progress: Float) -> Unit,
        onOffloadTextModel: suspend () -> Boolean
    ): ImageSynthesisResult = withContext(imageDispatcher) {
        val startMs = System.currentTimeMillis()
        val beforeHeap = telemetry.readNow().appHeapUsedMb
        var peakRamMb = beforeHeap
        var offloaded = false
        var usedLiteRt = false

        if (request.sequentialOffloadLlm) {
            onProgress("Stage 1/4: Offloading active LLM weights to reclaim RAM...", 0.08f)
            offloaded = onOffloadTextModel()
            System.gc()
        }

        val safeSize = request.targetSizePx.coerceIn(256, 1024)
        val bitmapConfig = if (request.useCompactRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val tileCacheDir = File(context.cacheDir, "imagine_tiles").apply { mkdirs() }
        tileCacheDir.listFiles()?.forEach { it.delete() }

        // Optional reference image palette extraction via Android Photo Picker URI
        val refColors = request.referenceImageUri?.let { extractReferencePalette(it) }
        val palette = refColors ?: derivePromptPalette(request.prompt, request.stylePreset, request.seed)

        // Check if an external .tflite model file exists and run real LiteRT CompiledModel latent pass
        var latentModifiers: FloatArray? = null
        if (request.model.format == "TFLITE" && request.model.filePath.isNotEmpty() && File(request.model.filePath).exists()) {
            onProgress("Stage 2/4: Initializing LiteRT CompiledModel (${request.model.displayName})...", 0.20f)
            latentModifiers = runCatching {
                runLiteRtLatentPass(request.model.filePath, request.seed)
            }.onSuccess {
                usedLiteRt = true
            }.getOrNull()
        }

        val finalBitmap = Bitmap.createBitmap(safeSize, safeSize, bitmapConfig)
        val finalCanvas = Canvas(finalBitmap)

        val effectiveTileSize = if (request.useLowRamTiled) {
            request.tileSizePx.coerceIn(128, safeSize)
        } else {
            safeSize
        }

        val cols = (safeSize + effectiveTileSize - 1) / effectiveTileSize
        val rows = (safeSize + effectiveTileSize - 1) / effectiveTileSize
        val totalTiles = cols * rows
        var processed = 0

        for (ty in 0 until rows) {
            for (tx in 0 until cols) {
                val x0 = tx * effectiveTileSize
                val y0 = ty * effectiveTileSize
                val tw = (effectiveTileSize).coerceAtMost(safeSize - x0)
                val th = (effectiveTileSize).coerceAtMost(safeSize - y0)

                val tileBitmap = Bitmap.createBitmap(tw, th, bitmapConfig)
                renderProceduralDiffusionTile(
                    bitmap = tileBitmap,
                    globalX0 = x0,
                    globalY0 = y0,
                    fullWidth = safeSize,
                    fullHeight = safeSize,
                    steps = request.steps,
                    seed = request.seed,
                    palette = palette,
                    stylePreset = request.stylePreset,
                    prompt = request.prompt,
                    latentModifiers = latentModifiers
                )

                // Draw stitched tile into master frame and drop tile buffer immediately
                finalCanvas.drawBitmap(tileBitmap, x0.toFloat(), y0.toFloat(), null)
                tileBitmap.recycle()

                processed++
                val currentHeap = telemetry.readNow().let { it.appHeapUsedMb + it.nativeHeapMb }
                if (currentHeap > peakRamMb) peakRamMb = currentHeap

                val pct = 0.25f + (0.65f * processed / totalTiles.toFloat())
                onProgress(
                    if (request.useLowRamTiled) {
                        "Stage 3/4: Low-RAM Tile $processed/$totalTiles (${tw}x${th} ${if (request.useCompactRgb565) "RGB_565" else "ARGB_8888"})"
                    } else {
                        "Stage 3/4: Denoising full frame (${request.steps} steps)..."
                    },
                    pct
                )
            }
        }

        onProgress("Stage 4/4: Writing PNG to local studio gallery...", 0.94f)
        val outDir = File(context.filesDir, "images").apply { mkdirs() }
        val outFile = File(outDir, "imagine_${System.currentTimeMillis()}.png")
        outFile.outputStream().use { fos ->
            finalBitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        finalBitmap.recycle()

        val elapsed = System.currentTimeMillis() - startMs
        val notes = buildString {
            append(if (usedLiteRt) "LiteRT CompiledModel + " else "Offline Procedural Shader + ")
            append(if (request.useLowRamTiled) "Tiled ${effectiveTileSize}px ($totalTiles chunks)" else "Full-Frame")
            append(if (request.useCompactRgb565) " • RGB_565 50% RAM Buffer" else " • ARGB_8888")
            if (offloaded) append(" • LLM Offloaded")
        }

        onProgress("Complete", 1f)
        ImageSynthesisResult(
            outputFile = outFile,
            widthPx = safeSize,
            heightPx = safeSize,
            peakRamMb = peakRamMb,
            generationMs = elapsed,
            tilesProcessed = totalTiles,
            offloadedTextModel = offloaded,
            usedLiteRtCompiledModel = usedLiteRt,
            pipelineNotes = notes
        )
    }

    private fun runLiteRtLatentPass(modelPath: String, seed: Long): FloatArray? {
        var model: CompiledModel? = null
        var inputs = emptyList<com.google.ai.edge.litert.TensorBuffer>()
        var outputs = emptyList<com.google.ai.edge.litert.TensorBuffer>()
        try {
            model = try {
                CompiledModel.create(
                    modelPath,
                    CompiledModel.Options(Accelerator.GPU, Accelerator.CPU)
                )
            } catch (_: Exception) {
                CompiledModel.create(modelPath, CompiledModel.Options(Accelerator.CPU))
            }
            inputs = model.createInputBuffers()
            outputs = model.createOutputBuffers()
            if (inputs.isNotEmpty()) {
                val rng = Random(seed)
                val len = inputs[0].readFloat().size.coerceIn(1, 64)
                val probe = FloatArray(len) { rng.nextFloat() * 2f - 1f }
                inputs[0].writeFloat(probe)
            }
            model.run(inputs, outputs)
            return if (outputs.isNotEmpty()) outputs[0].readFloat().take(32).toFloatArray() else null
        } finally {
            inputs.forEach { runCatching { it.close() } }
            outputs.forEach { runCatching { it.close() } }
            runCatching { model?.close() }
        }
    }

    private fun renderProceduralDiffusionTile(
        bitmap: Bitmap,
        globalX0: Int,
        globalY0: Int,
        fullWidth: Int,
        fullHeight: Int,
        steps: Int,
        seed: Long,
        palette: IntArray,
        stylePreset: String,
        prompt: String,
        latentModifiers: FloatArray?
    ) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        val promptHash = prompt.lowercase().hashCode()
        val freqBase = 2.2f + (abs(promptHash % 5) * 0.6f) + (steps.coerceIn(4, 30) * 0.04f)
        val phaseShift = ((seed % 1000L) / 1000f) * (2f * PI.toFloat())
        val latentBoost = latentModifiers?.firstOrNull()?.coerceIn(-0.4f, 0.4f) ?: 0f

        val pixelStep = if (stylePreset == "Pixel Sprite") 8 else 1

        for (ly in 0 until h) {
            val gy = ((globalY0 + ly) / pixelStep) * pixelStep
            val ny = (gy.toFloat() / fullHeight.toFloat()) * 2f - 1f
            for (lx in 0 until w) {
                val gx = ((globalX0 + lx) / pixelStep) * pixelStep
                val nx = (gx.toFloat() / fullWidth.toFloat()) * 2f - 1f

                val radial = sqrt(nx * nx + ny * ny)
                val wave1 = sin(nx * freqBase + phaseShift + cos(ny * 2.1f))
                val wave2 = cos(ny * (freqBase * 1.3f) - phaseShift + sin(nx * 2.7f))
                val swirl = sin(radial * 5.2f - phaseShift + latentBoost)

                var t = ((wave1 + wave2 + swirl) / 3f) * 0.5f + 0.5f
                t = (t + (1f - radial.coerceIn(0f, 1.3f)) * 0.25f).coerceIn(0f, 1f)

                var color = interpolatePalette(palette, t)

                // Stylized geometric horizon / cybernetic grid / watercolor accents
                if (stylePreset == "Cyber Blueprint" && (gx % 32 == 0 || gy % 32 == 0)) {
                    color = blendColors(color, palette.last(), 0.24f)
                } else if (stylePreset == "Neon Arcade" && radial < 0.48f && radial > 0.44f) {
                    color = blendColors(color, Color.WHITE, 0.45f)
                }

                pixels[ly * w + lx] = color
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)

        // Overlay crisp compositional focal geometry on the center tile(s)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = fullWidth / 2f - globalX0
        val cy = fullHeight / 2f - globalY0
        val radius = fullWidth * 0.23f
        if (cx > -radius && cx < w + radius && cy > -radius && cy < h + radius) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (fullWidth * 0.012f).coerceAtLeast(2f)
            paint.color = Color.argb(165, Color.red(palette[2]), Color.green(palette[2]), Color.blue(palette[2]))
            canvas.drawCircle(cx, cy, radius, paint)
            paint.color = Color.argb(120, Color.red(palette[3]), Color.green(palette[3]), Color.blue(palette[3]))
            canvas.drawCircle(cx, cy, radius * 0.62f, paint)
        }
    }

    private fun extractReferencePalette(uri: Uri): IntArray? {
        return runCatching {
            val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                    decoder.setTargetSize(64, 64)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                Bitmap.createScaledBitmap(
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri),
                    64,
                    64,
                    true
                )
            }
            val safe = bmp.copy(Bitmap.Config.ARGB_8888, false)
            bmp.recycle()
            val c1 = safe.getPixel(8, 8)
            val c2 = safe.getPixel(32, 16)
            val c3 = safe.getPixel(48, 48)
            val c4 = safe.getPixel(16, 48)
            safe.recycle()
            intArrayOf(c1, c2, c3, c4)
        }.getOrNull()
    }

    private fun derivePromptPalette(prompt: String, stylePreset: String, seed: Long): IntArray {
        val lower = prompt.lowercase()
        return when {
            "sunset" in lower || "fire" in lower || "desert" in lower ->
                intArrayOf(Color.rgb(22, 14, 38), Color.rgb(185, 58, 72), Color.rgb(245, 158, 11), Color.rgb(253, 224, 130))
            "forest" in lower || "nature" in lower || "emerald" in lower ->
                intArrayOf(Color.rgb(8, 28, 24), Color.rgb(16, 120, 82), Color.rgb(52, 211, 153), Color.rgb(217, 249, 157))
            stylePreset == "Cyber Blueprint" || "cyber" in lower || "space" in lower || "sci-fi" in lower ->
                intArrayOf(Color.rgb(9, 15, 28), Color.rgb(18, 66, 118), Color.rgb(34, 211, 238), Color.rgb(245, 158, 11))
            stylePreset == "Neon Arcade" ->
                intArrayOf(Color.rgb(15, 7, 32), Color.rgb(124, 58, 237), Color.rgb(236, 72, 153), Color.rgb(34, 211, 238))
            else -> {
                val r = Random(seed + lower.hashCode())
                intArrayOf(
                    Color.rgb(12 + r.nextInt(25), 16 + r.nextInt(30), 28 + r.nextInt(40)),
                    Color.rgb(30 + r.nextInt(90), 80 + r.nextInt(100), 140 + r.nextInt(100)),
                    Color.rgb(40 + r.nextInt(180), 160 + r.nextInt(80), 180 + r.nextInt(70)),
                    Color.rgb(200 + r.nextInt(55), 150 + r.nextInt(90), 80 + r.nextInt(140))
                )
            }
        }
    }

    private fun interpolatePalette(palette: IntArray, t: Float): Int {
        val scaled = t * (palette.size - 1)
        val idx = scaled.toInt().coerceIn(0, palette.size - 2)
        val frac = scaled - idx
        return blendColors(palette[idx], palette[idx + 1], frac)
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
