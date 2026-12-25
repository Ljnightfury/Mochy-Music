package com.mochyy.mochymusic.ui.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqPresetProfile(
    val id: String,
    val label: String,
    val bassStrength: Short,
    /** 5-band levels in millibels (-1500..1500 approx), mapped to device range. */
    val bandLevels: ShortArray,
)

object AudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    private val _currentBass = MutableStateFlow<Short>(0)
    val currentBass: StateFlow<Short> = _currentBass.asStateFlow()

    private val _currentBands = MutableStateFlow(shortArrayOf(0, 0, 0, 0, 0))
    val currentBands: StateFlow<ShortArray> = _currentBands.asStateFlow()

    private val _activePresetName = MutableStateFlow("Flat")
    val activePresetName: StateFlow<String> = _activePresetName.asStateFlow()

    val presets: List<EqPresetProfile> = listOf(
        EqPresetProfile("flat", "Flat", 0, shortArrayOf(0, 0, 0, 0, 0)),
        EqPresetProfile("bass", "Bass Boost", 720, shortArrayOf(500, 320, 40, 80, 160)),
        EqPresetProfile("chill", "Chill", 280, shortArrayOf(220, 150, 0, -80, -160)),
        EqPresetProfile("vocal", "Vocal", 100, shortArrayOf(-150, 60, 320, 260, 80)),
        EqPresetProfile("gym", "Gym Hype", 850, shortArrayOf(580, 300, -40, 220, 420)),
        EqPresetProfile("sleep", "Sleep Soft", 120, shortArrayOf(120, 60, -120, -260, -400)),
        EqPresetProfile("focus", "Focus", 160, shortArrayOf(80, 120, 140, 60, -100)),
    )

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0) return
        if (audioSessionId == attachedSessionId && equalizer != null) return
        release()
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            attachedSessionId = audioSessionId
            // Re-apply user's last chosen settings onto the new session
            bassBoost?.setStrength(_currentBass.value.coerceIn(0, 1000))
            val bands = _currentBands.value
            val count = getBandCount().toInt()
            for (i in 0 until minOf(count, bands.size)) {
                equalizer?.setBandLevel(i.toShort(), bands[i])
            }
        }
    }

    fun isAttached(): Boolean = equalizer != null && attachedSessionId != 0

    fun getBandCount(): Short = equalizer?.numberOfBands ?: 5

    fun getBandLevelRange(): ShortArray = equalizer?.bandLevelRange ?: shortArrayOf(-1500, 1500)

    fun setBandLevel(band: Short, level: Short) {
        val range = getBandLevelRange()
        val clamped = level.coerceIn(range[0], range[1])
        val copy = _currentBands.value.copyOf()
        if (band.toInt() in copy.indices) {
            copy[band.toInt()] = clamped
            _currentBands.value = copy
            _activePresetName.value = "Custom"
        }
        runCatching { equalizer?.setBandLevel(band, clamped) }
    }

    fun setBassStrength(strength: Short) {
        val clamped = strength.coerceIn(0, 1000)
        _currentBass.value = clamped
        runCatching { bassBoost?.setStrength(clamped) }
    }

    fun applyPresetProfile(profile: EqPresetProfile) {
        val range = getBandLevelRange()
        val clampedBands = ShortArray(profile.bandLevels.size) { i ->
            profile.bandLevels[i].coerceIn(range[0], range[1])
        }
        _currentBands.value = clampedBands
        _currentBass.value = profile.bassStrength.coerceIn(0, 1000)
        _activePresetName.value = profile.label

        runCatching { bassBoost?.setStrength(_currentBass.value) }
        val count = getBandCount().toInt()
        for (i in 0 until minOf(count, clampedBands.size)) {
            runCatching { equalizer?.setBandLevel(i.toShort(), clampedBands[i]) }
        }
    }

    fun applyMoodPreset(moodId: String) {
        val targetId = when (moodId) {
            "energetic_pump", "party_celebrate", "angry_release" -> "gym"
            "confident_drive" -> "bass"
            "sleep_dreamy" -> "sleep"
            "calm_peaceful", "rainy_reflective", "comfort_healing" -> "chill"
            "focus_flow" -> "focus"
            "romantic_soft", "nostalgic_warm" -> "vocal"
            "happy_uplift" -> "bass"
            else -> "flat"
        }
        presets.firstOrNull { it.id == targetId }?.let { applyPresetProfile(it) }
    }

    fun applyPreset(index: Short) {
        runCatching { equalizer?.usePreset(index) }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
    }
}
