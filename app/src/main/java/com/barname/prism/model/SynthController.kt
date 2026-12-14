package com.barname.prism.model

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.barname.prism.audio.SynthEngine

enum class LaneSize(val label: String, val widthDp: Float) {
    Narrow("Narrow", 52f),
    Regular("Regular", 66f),
    Wide("Wide", 86f),
}

/**
 * Owns everything the player can change: the sound (one value per [Param]) and
 * how the surface plays (key, scale, octave, snapping, hold). Changes go straight
 * to the engine and are saved with [save].
 */
class SynthController(
    val engine: SynthEngine,
    private val prefs: SharedPreferences? = null,
) {
    private val values = mutableStateListOf<Float>().apply { addAll(Param.defaults().toList()) }

    var presetIndex by mutableIntStateOf(0)
        private set
    /** True once a knob has moved away from the loaded preset. */
    var presetEdited by mutableStateOf(false)
        private set

    var root by mutableIntStateOf(0)
    var scaleIndex by mutableIntStateOf(Scales.defaultIndex)
    var octave by mutableIntStateOf(3)
    var fretless by mutableStateOf(false)
    var haptics by mutableStateOf(true)
    var laneSize by mutableStateOf(LaneSize.Regular)

    /** Hold keeps notes sounding after fingers lift, until the next fresh touch. */
    var hold by mutableStateOf(false)

    /** What one finger plays: a single note or a chord built from the scale. */
    var chordMode by mutableStateOf(ChordMode.Off)
    var strum by mutableStateOf(Strum.Quick)

    val scale: Scale get() = Scales.all[scaleIndex.coerceIn(0, Scales.all.lastIndex)]
    val preset: Preset get() = Presets.all[presetIndex]
    val presetName: String get() = preset.name

    /** The sound source the current patch uses. */
    val source: Engine get() = Engine.of(this[Param.Engine])

    fun selectSource(source: Engine) = set(Param.Engine, source.ordinal.toFloat())

    init {
        restore()
        pushAll()
    }

    operator fun get(param: Param): Float = values[param.ordinal]

    fun set(param: Param, value: Float) {
        val v = value.coerceIn(param.min, param.max)
        if (values[param.ordinal] == v) return
        values[param.ordinal] = v
        engine.setParam(param.id, v)
        if (param != Param.Volume) presetEdited = true
    }

    fun loadPreset(index: Int) {
        val i = Math.floorMod(index, Presets.all.size)
        val preset = Presets.all[i].values()
        for (p in Param.entries) {
            // Volume belongs to the player, not the patch.
            if (p == Param.Volume) continue
            values[p.ordinal] = preset[p.ordinal]
        }
        presetIndex = i
        presetEdited = false
        pushAll()
    }

    fun nextPreset() = loadPreset(presetIndex + 1)
    fun previousPreset() = loadPreset(presetIndex - 1)

    fun shiftOctave(delta: Int) {
        octave = (octave + delta).coerceIn(MIN_OCTAVE, MAX_OCTAVE)
    }

    private fun pushAll() {
        for (p in Param.entries) engine.setParam(p.id, values[p.ordinal])
    }

    fun save() {
        val p = prefs ?: return
        p.edit().apply {
            for (param in Param.entries) putFloat("param.${param.name}", values[param.ordinal])
            putInt("presetIndex", presetIndex)
            putString("presetName", presetName)
            putBoolean("presetEdited", presetEdited)
            putInt("root", root)
            putInt("scaleIndex", scaleIndex)
            putInt("octave", octave)
            putBoolean("fretless", fretless)
            putBoolean("haptics", haptics)
            putString("laneSize", laneSize.name)
            putString("chordMode", chordMode.name)
            putString("strum", strum.name)
        }.apply()
    }

    private fun restore() {
        val p = prefs
        if (p == null || !p.contains("presetIndex")) {
            loadPresetValues(0)
            return
        }
        // Presets are found by name so a reordered library keeps the right one.
        presetIndex = Presets.indexOf(p.getString("presetName", null)).takeIf { it >= 0 }
            ?: p.getInt("presetIndex", 0).coerceIn(0, Presets.all.lastIndex)
        presetEdited = p.getBoolean("presetEdited", false)
        // Existing edits survive upgrades. Newly introduced controls inherit
        // the patch's voicing, and untouched presets follow the new bank.
        val bank = preset.values()
        for (param in Param.entries) {
            val initial = bank[param.ordinal]
            values[param.ordinal] = if (presetEdited || param == Param.Volume) {
                p.getFloat("param.${param.name}", initial).coerceIn(param.min, param.max)
            } else initial
        }
        root = p.getInt("root", 0).coerceIn(0, 11)
        scaleIndex = p.getInt("scaleIndex", Scales.defaultIndex).coerceIn(0, Scales.all.lastIndex)
        octave = p.getInt("octave", 3).coerceIn(MIN_OCTAVE, MAX_OCTAVE)
        fretless = p.getBoolean("fretless", false)
        haptics = p.getBoolean("haptics", true)
        laneSize = LaneSize.entries.firstOrNull { it.name == p.getString("laneSize", null) }
            ?: LaneSize.Regular
        chordMode = ChordMode.entries.firstOrNull { it.name == p.getString("chordMode", null) } ?: ChordMode.Off
        strum = Strum.entries.firstOrNull { it.name == p.getString("strum", null) } ?: Strum.Quick
    }

    private fun loadPresetValues(index: Int) {
        val preset = Presets.all[index].values()
        for (param in Param.entries) values[param.ordinal] = preset[param.ordinal]
        presetIndex = index
        presetEdited = false
    }

    companion object {
        const val MIN_OCTAVE = 1
        const val MAX_OCTAVE = 6
    }
}
