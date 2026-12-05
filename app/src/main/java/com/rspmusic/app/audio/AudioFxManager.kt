package com.rspmusic.app.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Context.audioFxDataStore: DataStore<Preferences> by preferencesDataStore(name = "rspmusic_audio_fx")

data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int
)

data class AudioPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassStrength: Int,
    val isBuiltIn: Boolean = false
)

data class AudioFxState(
    val isEqEnabled: Boolean = true,
    val isBassBoostEnabled: Boolean = true,
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val bands: List<EqBand> = defaultBands(),
    val bassStrength: Int = 350,
    val activePresetName: String = "Neon Club",
    val presets: List<AudioPreset> = builtInPresets(),
    val isAttachedToSession: Boolean = false,
    val neonEdgeEnabled: Boolean = true
) {
    companion object {
        fun defaultBands(): List<EqBand> = listOf(
            EqBand(0, 60, "60 Hz", 300),
            EqBand(1, 230, "230 Hz", 150),
            EqBand(2, 910, "910 Hz", 0),
            EqBand(3, 3600, "3.6 kHz", 200),
            EqBand(4, 14000, "14 kHz", 350)
        )

        fun builtInPresets(): List<AudioPreset> = listOf(
            AudioPreset("Flat", listOf(0, 0, 0, 0, 0), 0, isBuiltIn = true),
            AudioPreset("Neon Club", listOf(450, 250, 0, 250, 400), 550, isBuiltIn = true),
            AudioPreset("Bass Boost", listOf(650, 400, 100, 0, 150), 850, isBuiltIn = true),
            AudioPreset("Vocal Clarity", listOf(-200, 100, 450, 500, 200), 150, isBuiltIn = true),
            AudioPreset("Deep Sub", listOf(800, 500, 50, -100, 100), 950, isBuiltIn = true)
        )
    }
}

class AudioFxManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AudioFxState())
    val state: StateFlow<AudioFxState> = _state.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var currentAudioSessionId: Int = 0

    init {
        scope.launch {
            loadFromDataStore()
        }
    }

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (currentAudioSessionId == audioSessionId && equalizer != null) {
            applyHardwareSettings()
            return
        }

        releaseAudioEffects()
        currentAudioSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            val currentBands = _state.value.bands
            val hardwareBands = (0 until bandCount).map { idx ->
                val freqHz = (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
                val label = if (freqHz >= 1000) {
                    val khz = freqHz / 1000f
                    if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
                } else {
                    "$freqHz Hz"
                }
                val savedLevel = currentBands.getOrNull(idx)?.levelMb ?: 0
                EqBand(
                    index = idx,
                    centerFreqHz = freqHz,
                    label = label,
                    levelMb = savedLevel.coerceIn(minMb, maxMb)
                )
            }

            equalizer = eq
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

            _state.update {
                it.copy(
                    minBandLevelMb = minMb,
                    maxBandLevelMb = maxMb,
                    bands = hardwareBands,
                    isAttachedToSession = true
                )
            }
            applyHardwareSettings()
        }
    }

    @Synchronized
    fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        currentAudioSessionId = 0
        _state.update { it.copy(isAttachedToSession = false) }
    }

    fun setEqEnabled(enabled: Boolean) {
        _state.update { it.copy(isEqEnabled = enabled) }
        applyHardwareSettings()
        persistSettings()
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        _state.update { it.copy(isBassBoostEnabled = enabled) }
        applyHardwareSettings()
        persistSettings()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.minBandLevelMb, current.maxBandLevelMb)
        val updatedBands = current.bands.map { band ->
            if (band.index == bandIndex) band.copy(levelMb = clamped) else band
        }
        _state.update {
            it.copy(
                bands = updatedBands,
                activePresetName = "Custom"
            )
        }
        applyHardwareSettings()
        persistSettings()
    }

    fun setBassStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _state.update {
            it.copy(
                bassStrength = clamped,
                activePresetName = "Custom"
            )
        }
        applyHardwareSettings()
        persistSettings()
    }

    fun applyPreset(preset: AudioPreset) {
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            val targetLevel = preset.bandLevelsMb.getOrElse(idx) {
                preset.bandLevelsMb.lastOrNull() ?: 0
            }.coerceIn(current.minBandLevelMb, current.maxBandLevelMb)
            band.copy(levelMb = targetLevel)
        }
        _state.update {
            it.copy(
                bands = updatedBands,
                bassStrength = preset.bassStrength.coerceIn(0, 1000),
                activePresetName = preset.name,
                isEqEnabled = true,
                isBassBoostEnabled = preset.bassStrength > 0
            )
        }
        applyHardwareSettings()
        persistSettings()
    }

    fun saveCustomPreset(rawName: String) {
        val cleanName = rawName.trim()
        if (cleanName.isEmpty()) return

        val current = _state.value
        val newPreset = AudioPreset(
            name = cleanName,
            bandLevelsMb = current.bands.map { it.levelMb },
            bassStrength = current.bassStrength,
            isBuiltIn = false
        )

        val merged = current.presets
            .filterNot { !it.isBuiltIn && it.name.equals(cleanName, ignoreCase = true) } + newPreset

        _state.update {
            it.copy(
                presets = merged,
                activePresetName = cleanName
            )
        }
        persistSettings()
    }

    fun deleteCustomPreset(name: String) {
        val current = _state.value
        val updated = current.presets.filterNot { !it.isBuiltIn && it.name == name }
        val nextActive = if (current.activePresetName == name) "Custom" else current.activePresetName
        _state.update { it.copy(presets = updated, activePresetName = nextActive) }
        persistSettings()
    }

    fun setNeonEdgeEnabled(enabled: Boolean) {
        _state.update { it.copy(neonEdgeEnabled = enabled) }
        scope.launch {
            appContext.audioFxDataStore.edit { prefs ->
                prefs[KEY_NEON_EDGE] = enabled
            }
        }
    }

    @Synchronized
    private fun applyHardwareSettings() {
        val snapshot = _state.value
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = snapshot.isEqEnabled
                snapshot.bands.forEach { band ->
                    if (band.index < eq.numberOfBands) {
                        eq.setBandLevel(band.index.toShort(), band.levelMb.toShort())
                    }
                }
            }
        }
        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = snapshot.isBassBoostEnabled
                if (bb.strengthSupported) {
                    bb.setStrength(snapshot.bassStrength.toShort())
                }
            }
        }
    }

    private suspend fun loadFromDataStore() {
        runCatching {
            val prefs = appContext.audioFxDataStore.data.first()
            val eqEnabled = prefs[KEY_EQ_ENABLED] ?: true
            val bassEnabled = prefs[KEY_BASS_ENABLED] ?: true
            val bassStrength = prefs[KEY_BASS_STRENGTH] ?: 350
            val activePreset = prefs[KEY_ACTIVE_PRESET] ?: "Neon Club"
            val neonEnabled = prefs[KEY_NEON_EDGE] ?: true

            val bandsJson = prefs[KEY_BAND_LEVELS_JSON]
            val savedLevels = parseIntArray(bandsJson)

            val customPresetsJson = prefs[KEY_CUSTOM_PRESETS_JSON]
            val customPresets = parseCustomPresets(customPresetsJson)

            _state.update { current ->
                val updatedBands = if (savedLevels.isNotEmpty()) {
                    current.bands.mapIndexed { idx, band ->
                        val lvl = savedLevels.getOrElse(idx) { band.levelMb }
                            .coerceIn(current.minBandLevelMb, current.maxBandLevelMb)
                        band.copy(levelMb = lvl)
                    }
                } else {
                    current.bands
                }

                current.copy(
                    isEqEnabled = eqEnabled,
                    isBassBoostEnabled = bassEnabled,
                    bassStrength = bassStrength.coerceIn(0, 1000),
                    bands = updatedBands,
                    activePresetName = activePreset,
                    presets = AudioFxState.builtInPresets() + customPresets,
                    neonEdgeEnabled = neonEnabled
                )
            }
            applyHardwareSettings()
        }
    }

    private fun persistSettings() {
        val snapshot = _state.value
        scope.launch {
            runCatching {
                val levelsArray = JSONArray().apply {
                    snapshot.bands.forEach { put(it.levelMb) }
                }
                val customArray = JSONArray().apply {
                    snapshot.presets.filter { !it.isBuiltIn }.forEach { preset ->
                        put(JSONObject().apply {
                            put("name", preset.name)
                            put("bass", preset.bassStrength)
                            put("levels", JSONArray(preset.bandLevelsMb))
                        })
                    }
                }
                appContext.audioFxDataStore.edit { prefs ->
                    prefs[KEY_EQ_ENABLED] = snapshot.isEqEnabled
                    prefs[KEY_BASS_ENABLED] = snapshot.isBassBoostEnabled
                    prefs[KEY_BASS_STRENGTH] = snapshot.bassStrength
                    prefs[KEY_ACTIVE_PRESET] = snapshot.activePresetName
                    prefs[KEY_BAND_LEVELS_JSON] = levelsArray.toString()
                    prefs[KEY_CUSTOM_PRESETS_JSON] = customArray.toString()
                }
            }
        }
    }

    private fun parseIntArray(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.getInt(it) }
        }.getOrDefault(emptyList())
    }

    private fun parseCustomPresets(json: String?): List<AudioPreset> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val bass = obj.optInt("bass", 0)
                val levelsArr = obj.optJSONArray("levels")
                val levels = if (levelsArr != null) {
                    (0 until levelsArr.length()).map { levelsArr.getInt(it) }
                } else {
                    listOf(0, 0, 0, 0, 0)
                }
                AudioPreset(
                    name = name,
                    bandLevelsMb = levels,
                    bassStrength = bass,
                    isBuiltIn = false
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val KEY_EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        private val KEY_BASS_ENABLED = booleanPreferencesKey("bass_enabled")
        private val KEY_BASS_STRENGTH = intPreferencesKey("bass_strength")
        private val KEY_ACTIVE_PRESET = stringPreferencesKey("active_preset")
        private val KEY_BAND_LEVELS_JSON = stringPreferencesKey("band_levels_json")
        private val KEY_CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
        private val KEY_NEON_EDGE = booleanPreferencesKey("neon_edge_enabled")

        @Volatile
        private var instance: AudioFxManager? = null

        fun getInstance(context: Context): AudioFxManager {
            return instance ?: synchronized(this) {
                instance ?: AudioFxManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
