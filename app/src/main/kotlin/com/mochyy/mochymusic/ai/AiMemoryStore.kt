package com.mochyy.mochymusic.ai

import android.content.Context
import com.mochyy.mochymusic.models.MediaMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists AI DJ chat history and the Daily Mood & Music Journal in app-private JSON
 * (filesDir/ai/dragon_ai_memory.json) so no Room database schema change is required.
 */
@Singleton
class AiMemoryStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val file: File
        get() = File(context.filesDir, "ai/dragon_ai_memory.json").apply {
            parentFile?.mkdirs()
        }

    private val lock = Any()

    private val _journal = MutableStateFlow<List<MoodJournalEntry>>(emptyList())
    val journal: StateFlow<List<MoodJournalEntry>> = _journal.asStateFlow()

    @Volatile
    private var cachedMessages: List<AiChatMessage> = emptyList()

    @Volatile
    private var cachedLastMoodId: String? = null

    init {
        loadFromDisk()
    }

    fun getSavedMessages(): List<AiChatMessage> = cachedMessages

    fun getLastMoodId(): String? = cachedLastMoodId

    private fun loadFromDisk() {
        synchronized(lock) {
            runCatching {
                if (!file.exists()) return
                val root = JSONObject(file.readText(Charsets.UTF_8))
                cachedLastMoodId = root.optString("lastMoodId").takeIf { it.isNotBlank() }

                val msgArr = root.optJSONArray("messages") ?: JSONArray()
                cachedMessages = buildList {
                    for (i in 0 until msgArr.length()) {
                        val obj = msgArr.optJSONObject(i) ?: continue
                        val role = if (obj.optString("role") == "USER") AiChatRole.USER else AiChatRole.ASSISTANT
                        val action = runCatching { AiAction.valueOf(obj.optString("action", "CHAT")) }
                            .getOrDefault(AiAction.CHAT)
                        val mood = EmotionMoodEngine.findMoodById(obj.optString("moodId"))
                        val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                        val tracks = buildList {
                            for (t in 0 until tracksArr.length()) {
                                val to = tracksArr.optJSONObject(t) ?: continue
                                val tid = to.optString("id").takeIf { it.isNotBlank() } ?: continue
                                val title = to.optString("title", "Song")
                                val artist = to.optString("artist", "Unknown Artist")
                                val thumb = to.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                                val dur = to.optInt("durationSeconds", -1)
                                val src = if (to.optString("source") == "LIBRARY") AiTrackSource.LIBRARY else AiTrackSource.ONLINE
                                add(
                                    AiTrack(
                                        id = tid,
                                        title = title,
                                        artist = artist,
                                        thumbnailUrl = thumb,
                                        durationSeconds = dur,
                                        source = src,
                                        isLiked = to.optBoolean("isLiked", false),
                                        mediaMetadata = MediaMetadata(
                                            id = tid,
                                            title = title,
                                            artists = artist.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                                .ifEmpty { listOf("Unknown Artist") }
                                                .map { MediaMetadata.Artist(id = null, name = it) },
                                            duration = dur,
                                            thumbnailUrl = thumb,
                                        ),
                                    ),
                                )
                            }
                        }
                        val receipt = obj.optJSONObject("receipt")?.let { r ->
                            val pid = r.optString("playlistId").takeIf { it.isNotBlank() } ?: return@let null
                            AiPlaylistReceipt(pid, r.optString("name", "Playlist"), r.optInt("trackCount", 0))
                        }
                        add(
                            AiChatMessage(
                                id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                role = role,
                                text = obj.optString("text"),
                                engineUsed = obj.optString("engineUsed").takeIf { it.isNotBlank() },
                                mood = mood,
                                action = action,
                                tracks = tracks,
                                playlistReceipt = receipt,
                                offeredSuggestions = obj.optBoolean("offeredSuggestions", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            ),
                        )
                    }
                }

                val jArr = root.optJSONArray("journal") ?: JSONArray()
                _journal.value = buildList {
                    for (i in 0 until jArr.length()) {
                        val jo = jArr.optJSONObject(i) ?: continue
                        add(
                            MoodJournalEntry(
                                id = jo.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                timestamp = jo.optLong("timestamp", System.currentTimeMillis()),
                                moodId = jo.optString("moodId"),
                                moodLabel = jo.optString("moodLabel", "Mood"),
                                moodEmoji = jo.optString("moodEmoji", "🎵"),
                                accentHex = jo.optLong("accentHex", 0xFF6BA5E7L),
                                note = jo.optString("note"),
                                songCount = jo.optInt("songCount", 0),
                                topSongTitle = jo.optString("topSongTitle").takeIf { it.isNotBlank() },
                            ),
                        )
                    }
                }
            }.onFailure { err ->
                Timber.tag("AiMemoryStore").w(err, "Failed reading AI memory")
            }
        }
    }

    suspend fun saveMessages(messages: List<AiChatMessage>, lastMoodId: String?) =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                cachedMessages = messages.takeLast(80)
                cachedLastMoodId = lastMoodId
                writeToDiskLocked()
            }
        }

    suspend fun addJournalEntry(entry: MoodJournalEntry) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _journal.value = (listOf(entry) + _journal.value).take(200)
            writeToDiskLocked()
        }
    }

    suspend fun clearChatOnly() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            cachedMessages = emptyList()
            cachedLastMoodId = null
            writeToDiskLocked()
        }
    }

    suspend fun clearJournal() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _journal.value = emptyList()
            writeToDiskLocked()
        }
    }

    fun exportJson(): JSONObject = synchronized(lock) {
        buildJsonLocked()
    }

    suspend fun restoreFromJson(root: JSONObject) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            parseFromJsonLocked(root)
            writeToDiskLocked()
        }
    }

    private fun parseFromJsonLocked(root: JSONObject) {
        cachedLastMoodId = root.optString("lastMoodId").takeIf { it.isNotBlank() }

        val msgArr = root.optJSONArray("messages") ?: JSONArray()
        cachedMessages = buildList {
            for (i in 0 until msgArr.length()) {
                val obj = msgArr.optJSONObject(i) ?: continue
                val role = if (obj.optString("role") == "USER") AiChatRole.USER else AiChatRole.ASSISTANT
                val action = runCatching { AiAction.valueOf(obj.optString("action", "CHAT")) }
                    .getOrDefault(AiAction.CHAT)
                val mood = EmotionMoodEngine.findMoodById(obj.optString("moodId"))
                val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                val tracks = buildList {
                    for (t in 0 until tracksArr.length()) {
                        val to = tracksArr.optJSONObject(t) ?: continue
                        val tid = to.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = to.optString("title", "Song")
                        val artist = to.optString("artist", "Unknown Artist")
                        val thumb = to.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                        val dur = to.optInt("durationSeconds", -1)
                        val src = if (to.optString("source") == "LIBRARY") AiTrackSource.LIBRARY else AiTrackSource.ONLINE
                        add(
                            AiTrack(
                                id = tid,
                                title = title,
                                artist = artist,
                                thumbnailUrl = thumb,
                                durationSeconds = dur,
                                source = src,
                                isLiked = to.optBoolean("isLiked", false),
                                mediaMetadata = MediaMetadata(
                                    id = tid,
                                    title = title,
                                    artists = artist.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                        .ifEmpty { listOf("Unknown Artist") }
                                        .map { MediaMetadata.Artist(id = null, name = it) },
                                    duration = dur,
                                    thumbnailUrl = thumb,
                                ),
                            ),
                        )
                    }
                }
                val receipt = obj.optJSONObject("receipt")?.let { r ->
                    val pid = r.optString("playlistId").takeIf { it.isNotBlank() } ?: return@let null
                    AiPlaylistReceipt(pid, r.optString("name", "Playlist"), r.optInt("trackCount", 0))
                }
                add(
                    AiChatMessage(
                        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        role = role,
                        text = obj.optString("text"),
                        engineUsed = obj.optString("engineUsed").takeIf { it.isNotBlank() },
                        mood = mood,
                        action = action,
                        tracks = tracks,
                        playlistReceipt = receipt,
                        offeredSuggestions = obj.optBoolean("offeredSuggestions", false),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val jArr = root.optJSONArray("journal") ?: JSONArray()
        _journal.value = buildList {
            for (i in 0 until jArr.length()) {
                val jo = jArr.optJSONObject(i) ?: continue
                add(
                    MoodJournalEntry(
                        id = jo.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        timestamp = jo.optLong("timestamp", System.currentTimeMillis()),
                        moodId = jo.optString("moodId"),
                        moodLabel = jo.optString("moodLabel", "Mood"),
                        moodEmoji = jo.optString("moodEmoji", "🎵"),
                        accentHex = jo.optLong("accentHex", 0xFF6BA5E7L),
                        note = jo.optString("note"),
                        songCount = jo.optInt("songCount", 0),
                        topSongTitle = jo.optString("topSongTitle").takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
    }

    private fun buildJsonLocked(): JSONObject = JSONObject().apply {
        put("lastMoodId", cachedLastMoodId ?: "")
        put(
            "messages",
            JSONArray().apply {
                cachedMessages.forEach { m ->
                    put(
                        JSONObject()
                            .put("id", m.id)
                            .put("role", m.role.name)
                            .put("text", m.text)
                            .put("engineUsed", m.engineUsed ?: "")
                            .put("moodId", m.mood?.id ?: "")
                            .put("action", m.action.name)
                            .put("offeredSuggestions", m.offeredSuggestions)
                            .put("timestamp", m.timestamp)
                            .put(
                                "tracks",
                                JSONArray().apply {
                                    m.tracks.take(15).forEach { t ->
                                        put(
                                            JSONObject()
                                                .put("id", t.id)
                                                .put("title", t.title)
                                                .put("artist", t.artist)
                                                .put("thumbnailUrl", t.thumbnailUrl ?: "")
                                                .put("durationSeconds", t.durationSeconds)
                                                .put("source", t.source.name)
                                                .put("isLiked", t.isLiked),
                                        )
                                    }
                                },
                            )
                            .apply {
                                m.playlistReceipt?.let { r ->
                                    put(
                                        "receipt",
                                        JSONObject()
                                            .put("playlistId", r.playlistId)
                                            .put("name", r.name)
                                            .put("trackCount", r.trackCount),
                                    )
                                }
                            },
                    )
                }
            },
        )
        put(
            "journal",
            JSONArray().apply {
                _journal.value.forEach { j ->
                    put(
                        JSONObject()
                            .put("id", j.id)
                            .put("timestamp", j.timestamp)
                            .put("moodId", j.moodId)
                            .put("moodLabel", j.moodLabel)
                            .put("moodEmoji", j.moodEmoji)
                            .put("accentHex", j.accentHex)
                            .put("note", j.note)
                            .put("songCount", j.songCount)
                            .put("topSongTitle", j.topSongTitle ?: ""),
                    )
                }
            },
        )
    }

    private fun writeToDiskLocked() {
        runCatching {
            val root = buildJsonLocked()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }.onFailure { err ->
            Timber.tag("AiMemoryStore").e(err, "Failed saving AI memory")
        }
    }
}
