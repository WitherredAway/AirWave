package com.witherredaway.airwave.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.witherredaway.airwave.model.ColorMode
import com.witherredaway.airwave.model.ContentType
import com.witherredaway.airwave.model.DisplayMode
import com.witherredaway.airwave.model.DotStyle
import com.witherredaway.airwave.model.PixelArtDimensions
import com.witherredaway.airwave.model.PixelArtPresets
import com.witherredaway.airwave.model.SavedPreset
import com.witherredaway.airwave.model.WaveConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.airWaveDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "airwave_prefs"
)

class PresetRepository(private val context: Context) {

    private val presetsKey = stringPreferencesKey("saved_presets_json")
    private val lastConfigKey = stringPreferencesKey("last_config_json")
    private val tutorialSeenKey = booleanPreferencesKey("has_seen_tutorial")

    val hasSeenTutorialFlow: Flow<Boolean?> = context.airWaveDataStore.data.map { prefs ->
        prefs[tutorialSeenKey] ?: false
    }

    suspend fun markTutorialSeen() {
        context.airWaveDataStore.edit { prefs ->
            prefs[tutorialSeenKey] = true
        }
    }

    val presetsFlow: Flow<List<SavedPreset>> = context.airWaveDataStore.data.map { prefs ->
        val raw = prefs[presetsKey]
        if (raw.isNullOrBlank()) {
            defaultPresets()
        } else {
            runCatching { decodePresets(raw) }.getOrElse { defaultPresets() }
        }
    }

    val lastConfigFlow: Flow<WaveConfig> = context.airWaveDataStore.data.map { prefs ->
        val raw = prefs[lastConfigKey]
        if (raw.isNullOrBlank()) {
            WaveConfig()
        } else {
            runCatching { decodeConfig(JSONObject(raw)) }.getOrElse { WaveConfig() }
        }
    }

    suspend fun saveLastConfig(config: WaveConfig) {
        context.airWaveDataStore.edit { prefs ->
            prefs[lastConfigKey] = encodeConfig(config).toString()
        }
    }

    suspend fun addPreset(name: String, config: WaveConfig) {
        val trimmed = name.trim().ifEmpty {
            if (config.contentType == ContentType.TEXT) config.text.ifBlank { "Preset" }
            else "Pixel Art"
        }
        context.airWaveDataStore.edit { prefs ->
            val existing = prefs[presetsKey]
                ?.let { runCatching { decodePresets(it) }.getOrNull() }
                ?: defaultPresets()
            val updated = listOf(
                SavedPreset(
                    id = UUID.randomUUID().toString(),
                    name = trimmed,
                    config = config
                )
            ) + existing
            prefs[presetsKey] = encodePresets(updated)
        }
    }

    suspend fun deletePreset(id: String) {
        context.airWaveDataStore.edit { prefs ->
            val existing = prefs[presetsKey]
                ?.let { runCatching { decodePresets(it) }.getOrNull() }
                ?: defaultPresets()
            prefs[presetsKey] = encodePresets(existing.filterNot { it.id == id })
        }
    }

    suspend fun resetPresets() {
        context.airWaveDataStore.edit { prefs ->
            prefs[presetsKey] = encodePresets(defaultPresets())
        }
    }

    companion object {
        fun defaultPresets(): List<SavedPreset> = listOf(
            SavedPreset(
                id = "default-hello",
                name = "HELLO!",
                config = WaveConfig(
                    contentType = ContentType.TEXT,
                    text = "HELLO!",
                    displayMode = DisplayMode.POV_STRIP,
                    colorMode = ColorMode.SOLID,
                    primaryColorArgb = 0xFFFFAB00
                )
            ),
            SavedPreset(
                id = "default-nokia",
                name = "FUN SHELL",
                config = WaveConfig(
                    contentType = ContentType.TEXT,
                    text = "FUN!",
                    displayMode = DisplayMode.POV_STRIP,
                    dotStyle = DotStyle.LED_DOTS,
                    colorMode = ColorMode.SOLID,
                    primaryColorArgb = 0xFFFFAB00
                )
            ),
            SavedPreset(
                id = "default-heart",
                name = "Heart",
                config = WaveConfig(
                    contentType = ContentType.PIXEL_ART,
                    pixelArt = PixelArtPresets.HEART.pixels,
                    displayMode = DisplayMode.POV_STRIP,
                    colorMode = ColorMode.GRADIENT,
                    primaryColorArgb = 0xFFFF1744,
                    secondaryColorArgb = 0xFFFF4081
                )
            ),
            SavedPreset(
                id = "default-rainbow",
                name = "CONCERT",
                config = WaveConfig(
                    contentType = ContentType.TEXT,
                    text = "ENCORE!",
                    displayMode = DisplayMode.SLIT_WINDOW,
                    colorMode = ColorMode.RAINBOW
                )
            )
        )

        private fun encodePresets(presets: List<SavedPreset>): String {
            val array = JSONArray()
            presets.forEach { preset ->
                array.put(
                    JSONObject().apply {
                        put("id", preset.id)
                        put("name", preset.name)
                        put("config", encodeConfig(preset.config))
                    }
                )
            }
            return array.toString()
        }

        private fun decodePresets(json: String): List<SavedPreset> {
            val array = JSONArray(json)
            val list = ArrayList<SavedPreset>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    SavedPreset(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = obj.optString("name", "Preset"),
                        config = decodeConfig(obj.getJSONObject("config"))
                    )
                )
            }
            return list
        }

        private fun encodeConfig(config: WaveConfig): JSONObject = JSONObject().apply {
            put("contentType", config.contentType.name)
            put("text", config.text)
            put("pixelArt", config.pixelArt.joinToString("") { if (it) "1" else "0" })
            if (config.pixelArtColors.size == PixelArtDimensions.TOTAL && config.pixelArtColors.any { it != 0L }) {
                put("pixelArtColors", config.pixelArtColors.joinToString(",") { it.toString(16) })
            }
            put("displayMode", config.displayMode.name)
            put("dotStyle", config.dotStyle.name)
            put("colorMode", config.colorMode.name)
            put("primaryColorArgb", config.primaryColorArgb)
            put("secondaryColorArgb", config.secondaryColorArgb)
            put("mirrorMode", config.mirrorMode)
            put("autoPace", config.autoPace)
            put("autoPaceHz", config.autoPaceHz.toDouble())
            put("hapticsEnabled", config.hapticsEnabled)
            put("sensitivity", config.sensitivity.toDouble())
        }

        private fun decodeConfig(obj: JSONObject): WaveConfig {
            val artBits = obj.optString("pixelArt", "")
            val pixelArt = if (artBits.length == PixelArtDimensions.TOTAL) {
                artBits.map { it == '1' }
            } else {
                PixelArtPresets.HEART.pixels
            }
            val rawColors = obj.optString("pixelArtColors", "")
            val pixelArtColors = if (rawColors.isNotBlank()) {
                val parsed = rawColors.split(",").mapNotNull { it.toLongOrNull(16) }
                if (parsed.size == PixelArtDimensions.TOTAL) parsed else emptyList()
            } else {
                emptyList()
            }
            return WaveConfig(
                contentType = runCatching {
                    ContentType.valueOf(obj.optString("contentType", ContentType.TEXT.name))
                }.getOrDefault(ContentType.TEXT),
                text = obj.optString("text", "HELLO!"),
                pixelArt = pixelArt,
                pixelArtColors = pixelArtColors,
                displayMode = runCatching {
                    DisplayMode.valueOf(obj.optString("displayMode", DisplayMode.POV_STRIP.name))
                }.getOrDefault(DisplayMode.POV_STRIP),
                dotStyle = runCatching {
                    DotStyle.valueOf(obj.optString("dotStyle", DotStyle.LED_DOTS.name))
                }.getOrDefault(DotStyle.LED_DOTS),
                colorMode = runCatching {
                    ColorMode.valueOf(obj.optString("colorMode", ColorMode.SOLID.name))
                }.getOrDefault(ColorMode.SOLID),
                primaryColorArgb = obj.optLong("primaryColorArgb", 0xFFFFAB00),
                secondaryColorArgb = obj.optLong("secondaryColorArgb", 0xFFFF3D00),
                mirrorMode = obj.optBoolean("mirrorMode", false),
                autoPace = obj.optBoolean("autoPace", false),
                autoPaceHz = obj.optDouble("autoPaceHz", 1.4).toFloat().coerceIn(0.5f, 3.0f),
                hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                sensitivity = obj.optDouble("sensitivity", 1.0).toFloat().coerceIn(0.5f, 2.0f)
            )
        }
    }
}
