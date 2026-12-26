package com.mochyy.mochymusic.dragon

import androidx.compose.runtime.Immutable
import com.mochyy.mochymusic.playback.PlayerConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingSeconds: Long = 0L,
    val songsRemaining: Int = 0,
    val fadeOutEnabled: Boolean = true,
    val modeLabel: String = "",
)

/**
 * Smart Sleep Timer supporting:
 * - Countdown timer in minutes with optional smooth 20-second volume fade-out
 * - Stop after N songs (tracks media item changes cleanly)
 */
object DragonSleepTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var lastVolume: Float = 1f
    private var lastSongId: String? = null
    private var activeFadeOut: Boolean = true
    private var activeRemainingSeconds: Long = 0L

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun startMinutes(
        minutes: Int,
        fadeOut: Boolean = true,
        playerConnection: PlayerConnection?,
    ) {
        cancel(playerConnection, restoreVolume = true)
        val totalSeconds = (minutes.coerceIn(1, 240)) * 60L
        activeFadeOut = fadeOut
        activeRemainingSeconds = totalSeconds
        lastVolume = runCatching { playerConnection?.player?.volume }.getOrNull()?.takeIf { it > 0.05f } ?: 1f

        _state.value = SleepTimerState(
            isActive = true,
            remainingSeconds = totalSeconds,
            fadeOutEnabled = fadeOut,
            modeLabel = "$minutes min",
        )

        timerJob = scope.launch {
            while (activeRemainingSeconds > 0L) {
                delay(1000L)
                activeRemainingSeconds = (activeRemainingSeconds - 1L).coerceAtLeast(0L)
                _state.value = _state.value.copy(remainingSeconds = activeRemainingSeconds)
                if (activeFadeOut && activeRemainingSeconds in 1L..20L) {
                    val factor = activeRemainingSeconds / 20f
                    runCatching { playerConnection?.player?.volume = (lastVolume * factor).coerceIn(0f, 1f) }
                }
            }
            finishTimer(playerConnection)
        }
    }

    fun extendMinutes(extraMinutes: Int, playerConnection: PlayerConnection?) {
        val current = _state.value
        if (!current.isActive || current.remainingSeconds <= 0L) return
        activeRemainingSeconds = (activeRemainingSeconds + extraMinutes * 60L).coerceAtMost(240L * 60L)
        if (activeRemainingSeconds > 20L) {
            runCatching { playerConnection?.player?.volume = lastVolume }
        }
        _state.value = current.copy(remainingSeconds = activeRemainingSeconds)
    }

    fun startSongs(
        songCount: Int,
        fadeOut: Boolean = true,
        playerConnection: PlayerConnection?,
    ) {
        cancel(playerConnection, restoreVolume = true)
        val target = songCount.coerceIn(1, 30)
        activeFadeOut = fadeOut
        lastSongId = playerConnection?.mediaMetadata?.value?.id
        lastVolume = runCatching { playerConnection?.player?.volume }.getOrNull()?.takeIf { it > 0.05f } ?: 1f

        _state.value = SleepTimerState(
            isActive = true,
            songsRemaining = target,
            fadeOutEnabled = fadeOut,
            modeLabel = "$target song(s)",
        )
    }

    /** Called when the current song changes from MainActivity's player observer. */
    fun onTrackChanged(newSongId: String?, playerConnection: PlayerConnection?) {
        val current = _state.value
        if (!current.isActive || current.songsRemaining <= 0) return
        if (newSongId.isNullOrBlank() || newSongId == lastSongId) return
        lastSongId = newSongId
        val next = current.songsRemaining - 1
        if (next <= 0) {
            scope.launch {
                if (activeFadeOut) {
                    for (step in 10 downTo 1) {
                        runCatching { playerConnection?.player?.volume = (lastVolume * (step / 10f)).coerceIn(0f, 1f) }
                        delay(400L)
                    }
                }
                finishTimer(playerConnection)
            }
        } else {
            _state.value = current.copy(songsRemaining = next, modeLabel = "$next song(s) left")
        }
    }

    fun cancel(playerConnection: PlayerConnection? = null, restoreVolume: Boolean = true) {
        timerJob?.cancel()
        timerJob = null
        lastSongId = null
        if (restoreVolume) {
            runCatching { playerConnection?.player?.volume = lastVolume }
        }
        _state.value = SleepTimerState()
    }

    private fun finishTimer(playerConnection: PlayerConnection?) {
        timerJob = null
        lastSongId = null
        runCatching {
            playerConnection?.pause()
            playerConnection?.player?.volume = lastVolume
        }
        _state.value = SleepTimerState()
    }

    fun formatRemaining(seconds: Long): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return "%d:%02d".format(mins, secs)
    }
}
