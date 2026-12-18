package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ForgeThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.forgeDataStore: DataStore<Preferences> by preferencesDataStore(name = "localforge_prefs")

enum class AssistanceJobType(
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    CODING_IDE("Coding & IDE Builder", "Coding", "Deterministic code generation, game loops, and Kotlin scaffolds"),
    TOOL_AGENT("Offline Tool Agent", "Agent", "Low-temperature structured tool execution and system inspection"),
    FAST_QA("Fast Offline Q&A", "Fast Q&A", "Low-latency short context responses for quick answers"),
    CREATIVE_REASONING("Deep Reasoning & Creative", "Creative", "Extended context and balanced sampling for brainstorming"),
    IMAGE_SYNTHESIS("Image Creator (Imagine)", "Imagine", "Memory-managed text-to-image and style synthesis")
}

enum class LowRamImageMode(val label: String, val subtitle: String) {
    AUTO("Auto (Device-Aware)", "Automatically enables tiling & LLM offload on <= 6 GB RAM devices"),
    FORCE_LOW_RAM("Force Low-RAM Tiled", "Always unload LLM, tile into chunks, and use compact RGB_565"),
    STANDARD("Standard Full-Frame", "Keep models resident and render full frame in ARGB_8888")
}

data class ForgeSettings(
    val onlineEnabled: Boolean = false,
    val themeMode: ForgeThemeMode = ForgeThemeMode.DARK_STUDIO,
    val activeJobType: AssistanceJobType = AssistanceJobType.CODING_IDE,
    val lowRamImageMode: LowRamImageMode = LowRamImageMode.AUTO,
    val lowRamTileSizePx: Int = 256,
    val lowRamSequentialOffload: Boolean = true,
    val lowRamCompactBuffers: Boolean = true,
    val preferredBackend: String = "AUTO",
    val activeTextModelId: String = "builtin-forge-coder-q4",
    val activeImageModelId: String = "builtin-forge-imagine-v1"
)

class ForgePreferences(private val context: Context) {

    private object Keys {
        val ONLINE_ENABLED = booleanPreferencesKey("online_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_JOB_TYPE = stringPreferencesKey("active_job_type")
        val LOW_RAM_IMAGE_MODE = stringPreferencesKey("low_ram_image_mode")
        val LOW_RAM_TILE_SIZE = intPreferencesKey("low_ram_tile_size")
        val LOW_RAM_OFFLOAD = booleanPreferencesKey("low_ram_offload")
        val LOW_RAM_COMPACT = booleanPreferencesKey("low_ram_compact")
        val PREFERRED_BACKEND = stringPreferencesKey("preferred_backend")
        val ACTIVE_TEXT_MODEL_ID = stringPreferencesKey("active_text_model_id")
        val ACTIVE_IMAGE_MODEL_ID = stringPreferencesKey("active_image_model_id")
    }

    val settingsFlow: Flow<ForgeSettings> = context.forgeDataStore.data.map { prefs ->
        ForgeSettings(
            onlineEnabled = prefs[Keys.ONLINE_ENABLED] ?: false,
            themeMode = runCatching {
                ForgeThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ForgeThemeMode.DARK_STUDIO.name)
            }.getOrDefault(ForgeThemeMode.DARK_STUDIO),
            activeJobType = runCatching {
                AssistanceJobType.valueOf(prefs[Keys.ACTIVE_JOB_TYPE] ?: AssistanceJobType.CODING_IDE.name)
            }.getOrDefault(AssistanceJobType.CODING_IDE),
            lowRamImageMode = runCatching {
                LowRamImageMode.valueOf(prefs[Keys.LOW_RAM_IMAGE_MODE] ?: LowRamImageMode.AUTO.name)
            }.getOrDefault(LowRamImageMode.AUTO),
            lowRamTileSizePx = prefs[Keys.LOW_RAM_TILE_SIZE] ?: 256,
            lowRamSequentialOffload = prefs[Keys.LOW_RAM_OFFLOAD] ?: true,
            lowRamCompactBuffers = prefs[Keys.LOW_RAM_COMPACT] ?: true,
            preferredBackend = prefs[Keys.PREFERRED_BACKEND] ?: "AUTO",
            activeTextModelId = prefs[Keys.ACTIVE_TEXT_MODEL_ID] ?: "builtin-forge-coder-q4",
            activeImageModelId = prefs[Keys.ACTIVE_IMAGE_MODEL_ID] ?: "builtin-forge-imagine-v1"
        )
    }

    suspend fun setOnlineEnabled(enabled: Boolean) {
        context.forgeDataStore.edit { it[Keys.ONLINE_ENABLED] = enabled }
    }

    suspend fun setThemeMode(mode: ForgeThemeMode) {
        context.forgeDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setActiveJobType(jobType: AssistanceJobType) {
        context.forgeDataStore.edit { it[Keys.ACTIVE_JOB_TYPE] = jobType.name }
    }

    suspend fun setLowRamImageMode(mode: LowRamImageMode) {
        context.forgeDataStore.edit { it[Keys.LOW_RAM_IMAGE_MODE] = mode.name }
    }

    suspend fun setLowRamTileSize(sizePx: Int) {
        context.forgeDataStore.edit { it[Keys.LOW_RAM_TILE_SIZE] = sizePx }
    }

    suspend fun setLowRamSequentialOffload(enabled: Boolean) {
        context.forgeDataStore.edit { it[Keys.LOW_RAM_OFFLOAD] = enabled }
    }

    suspend fun setLowRamCompactBuffers(enabled: Boolean) {
        context.forgeDataStore.edit { it[Keys.LOW_RAM_COMPACT] = enabled }
    }

    suspend fun setPreferredBackend(backend: String) {
        context.forgeDataStore.edit { it[Keys.PREFERRED_BACKEND] = backend }
    }

    suspend fun setActiveTextModelId(modelId: String) {
        context.forgeDataStore.edit { it[Keys.ACTIVE_TEXT_MODEL_ID] = modelId }
    }

    suspend fun setActiveImageModelId(modelId: String) {
        context.forgeDataStore.edit { it[Keys.ACTIVE_IMAGE_MODEL_ID] = modelId }
    }
}
