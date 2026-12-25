package com.mochyy.mochymusic.ai

import androidx.compose.runtime.Immutable
import com.mochyy.mochymusic.models.MediaMetadata
import java.util.UUID

/**
 * Which on-device AI brain handles mood understanding and chat replies.
 * All modes stay strictly on the user's device (no cloud servers or API keys).
 */
enum class AiMode(val key: String, val label: String) {
    AUTO("auto", "Smart Combine (Auto)"),
    BUILT_IN("built_in", "Built-in Offline Mood AI"),
    LOCAL_LLM("local_llm", "Local Model Server (127.0.0.1)");

    companion object {
        fun fromKey(key: String?): AiMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/**
 * Personality tone used by the AI DJ while chatting and reacting.
 */
enum class AiPersonality(val key: String, val label: String, val desc: String) {
    CHILL_FRIEND("chill_friend", "Chill Friend", "Warm, relaxed, easygoing"),
    HYPE_COACH("hype_coach", "Hype Coach", "Energetic, encouraging, upbeat"),
    CALM_LISTENER("calm_listener", "Calm Listener", "Gentle, soft-spoken, soothing"),
    WITTY_DJ("witty_dj", "Witty DJ", "Playful, music-savvy, cheeky");

    companion object {
        fun fromKey(key: String?): AiPersonality = entries.firstOrNull { it.key == key } ?: CHILL_FRIEND
    }
}

enum class AiAction {
    CHAT,
    SUGGEST,
    PLAY_NOW,
    QUEUE,
    CREATE_PLAYLIST,
    SLEEP_TIMER,
}

enum class AiTrackSource {
    LIBRARY,
    ONLINE,
}

@Immutable
data class SleepTimerCommand(
    val cancel: Boolean = false,
    val minutes: Int? = null,
    val songs: Int? = null,
)

@Immutable
data class MoodProfile(
    val id: String,
    val label: String,
    val emoji: String,
    /** -1.0 (very heavy/sad) to +1.0 (very bright/joyful). */
    val valence: Float,
    /** 0.0 (calm/sleepy) to 1.0 (intense/high energy). */
    val energy: Float,
    val accentHex: Long,
    val description: String,
    val defaultPlaylistTitles: List<String>,
    val searchQueries: List<String>,
    val libraryKeywords: List<String>,
)

@Immutable
data class EmotionAnalysis(
    val primaryMood: MoodProfile,
    val secondaryMood: MoodProfile? = null,
    val action: AiAction = AiAction.CHAT,
    val requestedCount: Int = 12,
    val requestedPlaylistName: String? = null,
    val languageHints: List<String> = emptyList(),
    val genreHints: List<String> = emptyList(),
    val artistOrTopicHints: List<String> = emptyList(),
    val negatedMoodIds: Set<String> = emptySet(),
    /** True if the user is referring to the previous list of tracks (e.g. "play those", "save them"). */
    val usesPreviousTracks: Boolean = false,
    /** Relative energy tweak requested in follow-up messages (-1..+1). */
    val energyShift: Float = 0f,
    val confidence: Float = 0.5f,
    val searchQueries: List<String> = emptyList(),
    val empathyLine: String = "",
    val reasonLine: String = "",
    val suggestedPlaylistTitle: String = "",
    val sleepTimerCommand: SleepTimerCommand? = null,
    val engineUsed: String = "Built-in Mood AI",
    /** Optional natural language reply from an on-device LLM. */
    val customReply: String? = null,
) {
    val shouldSuggestSongs: Boolean
        get() = action != AiAction.CHAT && action != AiAction.SLEEP_TIMER
}

@Immutable
data class AiTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val thumbnailUrl: String? = null,
    val durationSeconds: Int = -1,
    val source: AiTrackSource,
    val isLiked: Boolean = false,
    val matchReason: String = "",
    val mediaMetadata: MediaMetadata,
)

@Immutable
data class AiPlaylistReceipt(
    val playlistId: String,
    val name: String,
    val trackCount: Int,
)

enum class AiChatRole {
    USER,
    ASSISTANT,
}

@Immutable
data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: AiChatRole,
    val text: String,
    val engineUsed: String? = null,
    val mood: MoodProfile? = null,
    val secondaryMood: MoodProfile? = null,
    val action: AiAction = AiAction.CHAT,
    val tracks: List<AiTrack> = emptyList(),
    val playlistReceipt: AiPlaylistReceipt? = null,
    val isPlayingNow: Boolean = false,
    val isQueued: Boolean = false,
    val offeredSuggestions: Boolean = false,
    val isLoading: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

@Immutable
data class MoodJournalEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val moodId: String,
    val moodLabel: String,
    val moodEmoji: String,
    val accentHex: Long,
    val note: String,
    val songCount: Int = 0,
    val topSongTitle: String? = null,
)

@Immutable
data class LocalAiSettings(
    val mode: AiMode = AiMode.AUTO,
    val localServerUrl: String = DEFAULT_LOCAL_SERVER_URL,
    val localModelName: String = "",
    val includeOnlineResults: Boolean = true,
    val djName: String = DEFAULT_DJ_NAME,
    val personality: AiPersonality = AiPersonality.CHILL_FRIEND,
    val autoMoodEq: Boolean = false,
) {
    companion object {
        const val DEFAULT_LOCAL_SERVER_URL = "http://127.0.0.1:11434"
        const val DEFAULT_DJ_NAME = "Dragon DJ"
    }
}

@Immutable
data class LocalServerStatus(
    val isChecking: Boolean = false,
    val isReachable: Boolean = false,
    val availableModels: List<String> = emptyList(),
    val message: String = "Not checked yet",
)

/**
 * Common boundary for any on-device AI engine (built-in emotion model,
 * loopback llama.cpp/Ollama server, or a future bundled GGUF/LiteRT runtime).
 */
interface LocalAiEngine {
    val name: String

    suspend fun analyze(
        userMessage: String,
        previousMood: MoodProfile?,
        hasPreviousTracks: Boolean,
        recentConversation: List<AiChatMessage>,
    ): EmotionAnalysis?
}
