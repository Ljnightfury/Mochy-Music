package com.mochyy.mochymusic.dragon

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.ai.AiMemoryStore
import com.mochyy.mochymusic.constants.AiDjAutoMoodEqKey
import com.mochyy.mochymusic.constants.AiDjNameKey
import com.mochyy.mochymusic.constants.AiDjPersonalityKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.PlaylistEntity
import com.mochyy.mochymusic.db.entities.PlaylistSongMap
import com.mochyy.mochymusic.friends.SharedSongPayload
import com.mochyy.mochymusic.friends.SocialProfile
import com.mochyy.mochymusic.friends.SocialStore
import com.mochyy.mochymusic.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

data class DragonRestoreSummary(
    val uid: String,
    val username: String,
    val friendsCount: Int,
    val messagesCount: Int,
    val aiMessagesCount: Int,
    val journalCount: Int,
    val likedSongsRestored: Int,
    val playlistsRestored: Int,
)

data class BackupPreviewCounts(
    val friends: Int = 0,
    val messages: Int = 0,
    val aiMessages: Int = 0,
    val journalEntries: Int = 0,
    val likedSongs: Int = 0,
    val playlists: Int = 0,
)

/**
 * Full Dragon Account backup & recovery manager.
 *
 * Works with zero hardcoded secrets or OAuth keys:
 * 1) Optional user-provided Google Sheet Apps Script Web App URL (uses the user's own free Google storage
 *    and can be shared with friends so every friend can save/restore their own UID with their own PIN).
 * 2) Offline/Google Drive recovery file via Android's system file picker.
 */
@Singleton
class DragonAccountBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val socialStore: SocialStore,
    private val aiMemoryStore: AiMemoryStore,
    private val database: MusicDatabase,
) {
    suspend fun getPreviewCounts(): BackupPreviewCounts = withContext(Dispatchers.IO) {
        val social = socialStore.state.value
        val aiMsgs = aiMemoryStore.getSavedMessages().size
        val journal = aiMemoryStore.journal.value.size
        val liked = runCatching { database.likedSongsByCreateDateAsc().first().size }.getOrDefault(0)
        val playlists = runCatching { database.playlistsByCreateDateAsc().first().size }.getOrDefault(0)
        BackupPreviewCounts(
            friends = social.friends.size,
            messages = social.messagesByPeer.values.sumOf { it.size },
            aiMessages = aiMsgs,
            journalEntries = journal,
            likedSongs = liked,
            playlists = playlists,
        )
    }

    suspend fun testSheetConnection(serverUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = requireValidUrl(serverUrl)
            val conn = (URL(base).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 12_000
            }
            try {
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) error("HTTP $code — check your Web App URL deployment")
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    socialStore.setSyncServerUrl(base)
                    "Connected! Ready to sync friends, chats & backups (${json.optString("service", "dragon-sheet")})."
                } else {
                    error(json.optString("error", "Unexpected response from Sheet script"))
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun createNewAccount(
        serverUrl: String,
        displayName: String,
        username: String,
        email: String,
        password: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim().lowercase()
            val cleanPass = password.trim()
            require(cleanPass.length >= 4) { "Password must be at least 4 characters" }
            if (cleanEmail.isNotBlank()) {
                require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter a valid email / Gmail address" }
            }
            val passHash = hashRecoveryPin(cleanPass)
            val updated = socialStore.updateSecurityDetails(
                displayName = displayName.ifBlank { null },
                username = username.ifBlank { null },
                email = cleanEmail,
            )
            socialStore.updatePasswordHash(passHash)

            val trimmedUrl = serverUrl.trim()
            if (trimmedUrl.startsWith("https://") || trimmedUrl.startsWith("http://")) {
                uploadBackupToSheet(trimmedUrl, cleanEmail, cleanPass).getOrThrow()
                "Account created & backed up! Your UID is ${updated.uid}"
            } else {
                "Account created on this phone! Your UID is ${updated.uid}. Connect your Google Sheet URL anytime to back up online."
            }
        }
    }

    suspend fun changeEmail(
        serverUrl: String,
        newEmail: String,
        currentPassword: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = newEmail.trim().lowercase()
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter a valid Gmail / email address" }
            val profile = socialStore.state.value.profile
            val pass = currentPassword.trim()
            val passHash = if (pass.isNotBlank()) hashRecoveryPin(pass) else ""
            if (profile.passwordHash.isNotBlank()) {
                require(passHash == profile.passwordHash) { "Current password doesn't match" }
            }

            val targetUrl = serverUrl.trim().ifBlank { socialStore.state.value.syncServerUrl }
            if (targetUrl.startsWith("https://") || targetUrl.startsWith("http://")) {
                val body = JSONObject()
                    .put("action", "change_email")
                    .put("uid", profile.uid)
                    .put("newEmail", cleanEmail)
                    .put("pinHash", passHash)
                    .toString()
                val json = JSONObject(postJson(requireValidUrl(targetUrl), body))
                if (!json.optBoolean("ok", false)) {
                    error(json.optString("error", "Could not update email in Google Sheet"))
                }
            }
            socialStore.updateLinkedEmail(cleanEmail)
            "Email updated to $cleanEmail"
        }
    }

    suspend fun changePassword(
        serverUrl: String,
        currentPassword: String,
        newPassword: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val newPass = newPassword.trim()
            require(newPass.length >= 4) { "New password must be at least 4 characters" }
            val profile = socialStore.state.value.profile
            val oldPass = currentPassword.trim()
            val oldHash = if (oldPass.isNotBlank()) hashRecoveryPin(oldPass) else ""
            if (profile.passwordHash.isNotBlank()) {
                require(oldHash == profile.passwordHash) { "Current password is wrong" }
            }
            val newHash = hashRecoveryPin(newPass)

            val targetUrl = serverUrl.trim().ifBlank { socialStore.state.value.syncServerUrl }
            if (targetUrl.startsWith("https://") || targetUrl.startsWith("http://")) {
                val body = JSONObject()
                    .put("action", "change_password")
                    .put("uid", profile.uid)
                    .put("oldPinHash", oldHash)
                    .put("newPinHash", newHash)
                    .toString()
                val json = JSONObject(postJson(requireValidUrl(targetUrl), body))
                if (!json.optBoolean("ok", false)) {
                    error(json.optString("error", "Could not update password in Google Sheet"))
                }
            }
            socialStore.updatePasswordHash(newHash)
            "Password updated securely!"
        }
    }

    suspend fun updateMoreLoginDetails(
        serverUrl: String,
        displayName: String,
        username: String,
        bio: String,
        recoveryPhone: String,
        securityQuestion: String,
        securityAnswer: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val answerHash = if (securityAnswer.trim().isNotBlank()) {
                hashSecurityAnswer(securityAnswer.trim())
            } else {
                null
            }
            val updated = socialStore.updateSecurityDetails(
                displayName = displayName,
                username = username,
                bio = bio,
                recoveryPhone = recoveryPhone,
                securityQuestion = securityQuestion,
                securityAnswerHash = answerHash,
            )
            val targetUrl = serverUrl.trim().ifBlank { socialStore.state.value.syncServerUrl }
            if (targetUrl.startsWith("https://") || targetUrl.startsWith("http://")) {
                val body = JSONObject()
                    .put("action", "update_details")
                    .put("uid", updated.uid)
                    .put("username", updated.username)
                    .put("displayName", updated.displayName)
                    .put("bio", updated.bio)
                    .put("recoveryPhone", updated.recoveryPhone)
                    .put("securityQuestion", updated.securityQuestion)
                    .put("securityAnswerHash", updated.securityAnswerHash)
                    .toString()
                runCatching { postJson(requireValidUrl(targetUrl), body) }
            }
            "Login details saved (@${updated.username})"
        }
    }

    suspend fun buildFullBackupJson(): JSONObject = withContext(Dispatchers.IO) {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val socialJson = socialStore.exportStateJson()
        val aiJson = aiMemoryStore.exportJson()

        val likedSongs = runCatching { database.likedSongsByCreateDateAsc().first() }
            .getOrDefault(emptyList())
            .take(300)
            .map { s ->
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.song.title)
                    .put("artist", s.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" })
                    .put("album", s.album?.title ?: s.song.albumName ?: "")
                    .put("thumbnailUrl", s.song.thumbnailUrl ?: "")
                    .put("durationSeconds", s.song.duration)
            }

        val playlists = runCatching { database.playlistsByCreateDateAsc().first() }
            .getOrDefault(emptyList())
            .take(40)
            .mapNotNull { pl ->
                val plSongs = runCatching { database.playlistSongsBlocking(pl.id) }.getOrDefault(emptyList())
                if (plSongs.isEmpty()) return@mapNotNull null
                JSONObject()
                    .put("name", pl.playlist.name)
                    .put("description", pl.playlist.description ?: "")
                    .put(
                        "tracks",
                        JSONArray().apply {
                            plSongs.take(80).forEach { ps ->
                                put(
                                    JSONObject()
                                        .put("id", ps.song.id)
                                        .put("title", ps.song.song.title)
                                        .put("artist", ps.song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" })
                                        .put("album", ps.song.album?.title ?: ps.song.song.albumName ?: "")
                                        .put("thumbnailUrl", ps.song.song.thumbnailUrl ?: "")
                                        .put("durationSeconds", ps.song.song.duration),
                                )
                            }
                        },
                    )
            }

        JSONObject().apply {
            put("format", "dragon_account_backup")
            put("version", 1)
            put("createdAt", System.currentTimeMillis())
            put("social", socialJson)
            put("aiMemory", aiJson)
            put(
                "aiSettings",
                JSONObject()
                    .put("djName", prefs?.get(AiDjNameKey).orEmpty())
                    .put("personality", prefs?.get(AiDjPersonalityKey).orEmpty())
                    .put("autoMoodEq", prefs?.get(AiDjAutoMoodEqKey) ?: false),
            )
            put("likedSongs", JSONArray(likedSongs))
            put("playlists", JSONArray(playlists))
        }
    }

    suspend fun restoreFullBackupJson(root: JSONObject): DragonRestoreSummary = withContext(Dispatchers.IO) {
        require(root.optString("format") == "dragon_account_backup" || root.has("social")) {
            "Not a valid Dragon backup file"
        }

        val socialObj = root.optJSONObject("social") ?: JSONObject()
        val restoredSocial = socialStore.restoreFromBackupJson(socialObj, keepCurrentServerUrlIfBlank = true)

        val aiObj = root.optJSONObject("aiMemory")
        var aiMsgsCount = 0
        var journalCount = 0
        if (aiObj != null) {
            aiMemoryStore.restoreFromJson(aiObj)
            aiMsgsCount = aiObj.optJSONArray("messages")?.length() ?: 0
            journalCount = aiObj.optJSONArray("journal")?.length() ?: 0
        }

        root.optJSONObject("aiSettings")?.let { aiSettings ->
            val name = aiSettings.optString("djName").trim()
            val personality = aiSettings.optString("personality").trim()
            val autoEq = aiSettings.optBoolean("autoMoodEq", false)
            runCatching {
                context.dataStore.edit { p ->
                    if (name.isNotBlank()) p[AiDjNameKey] = name
                    if (personality.isNotBlank()) p[AiDjPersonalityKey] = personality
                    p[AiDjAutoMoodEqKey] = autoEq
                }
            }
        }

        var likedRestored = 0
        val likedArr = root.optJSONArray("likedSongs") ?: JSONArray()
        if (likedArr.length() > 0) {
            val likedItems = parseSongs(likedArr)
            runCatching {
                database.query {
                    likedItems.forEach { item ->
                        insert(item.toMediaMetadata())
                    }
                }
            }
            likedItems.forEach { item ->
                runCatching {
                    val current = database.song(item.id).first()
                    if (current != null) {
                        if (!current.song.liked) {
                            database.query { update(current.song.toggleLike()) }
                        }
                        likedRestored++
                    }
                }
            }
        }

        var playlistsRestored = 0
        val plArr = root.optJSONArray("playlists") ?: JSONArray()
        if (plArr.length() > 0) {
            val existingNames = runCatching {
                database.playlistsByCreateDateAsc().first().map { it.playlist.name.lowercase() }.toSet()
            }.getOrDefault(emptySet())

            for (i in 0 until plArr.length()) {
                val po = plArr.optJSONObject(i) ?: continue
                val pName = po.optString("name").trim().ifBlank { continue }
                if (pName.lowercase() in existingNames) continue
                val tracks = parseSongs(po.optJSONArray("tracks") ?: JSONArray()).distinctBy { it.id }
                if (tracks.isEmpty()) continue
                val plId = PlaylistEntity.generatePlaylistId()
                val cover = tracks.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                val desc = po.optString("description").ifBlank { "Restored from Dragon Backup" }
                runCatching {
                    database.query {
                        tracks.forEach { insert(it.toMediaMetadata()) }
                        insert(
                            PlaylistEntity(
                                id = plId,
                                name = pName,
                                bookmarkedAt = LocalDateTime.now(),
                                isEditable = true,
                                isLocal = true,
                                thumbnailUrl = cover,
                                description = desc,
                            ),
                        )
                        tracks.forEachIndexed { idx, t ->
                            insert(PlaylistSongMap(songId = t.id, playlistId = plId, position = idx))
                        }
                    }
                    playlistsRestored++
                }
            }
        }

        val totalMsgs = restoredSocial.messagesByPeer.values.sumOf { it.size }
        DragonRestoreSummary(
            uid = restoredSocial.profile.uid,
            username = restoredSocial.profile.username,
            friendsCount = restoredSocial.friends.size,
            messagesCount = totalMsgs,
            aiMessagesCount = aiMsgsCount,
            journalCount = journalCount,
            likedSongsRestored = likedRestored,
            playlistsRestored = playlistsRestored,
        )
    }

    suspend fun uploadBackupToSheet(
        serverUrl: String,
        email: String,
        recoveryPin: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = requireValidUrl(serverUrl)
            val pin = recoveryPin.trim()
            require(pin.length >= 4) { "Recovery PIN must be at least 4 characters" }

            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isNotBlank()) {
                socialStore.updateLinkedEmail(cleanEmail)
            }
            socialStore.setSyncServerUrl(base)

            val profile: SocialProfile = socialStore.state.value.profile
            val payloadStr = buildFullBackupJson().toString()
            val pinHash = hashRecoveryPin(pin)
            val chunks = payloadStr.chunked(SHEET_CHUNK_SIZE).ifEmpty { listOf("{}") }
            require(chunks.size <= MAX_CHUNKS) { "Backup is too large for a single Sheet entry (use Save Backup File instead)" }

            chunks.forEachIndexed { index, chunk ->
                val body = JSONObject()
                    .put("action", "save_backup")
                    .put("uid", profile.uid)
                    .put("username", profile.username)
                    .put("displayName", profile.displayName)
                    .put("bio", profile.bio)
                    .put("email", profile.linkedEmail)
                    .put("pinHash", pinHash)
                    .put("chunkIndex", index)
                    .put("totalChunks", chunks.size)
                    .put("data", chunk)
                    .toString()

                val resp = postJson(base, body)
                val json = JSONObject(resp)
                if (!json.optBoolean("ok", false)) {
                    error(json.optString("error", "Backup upload failed"))
                }
            }

            socialStore.markBackupNow()
            "Backed up ${profile.uid} (${chunks.size} part${if (chunks.size == 1) "" else "s"}) to your Google Sheet!"
        }
    }

    suspend fun loginAndRestoreFromSheet(
        serverUrl: String,
        identifier: String,
        recoveryPin: String,
    ): Result<DragonRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val base = requireValidUrl(serverUrl)
            val id = identifier.trim().removePrefix("@")
            val pin = recoveryPin.trim()
            require(id.isNotBlank()) { "Enter your DRG UID, @username, or linked email" }
            require(pin.length >= 4) { "Enter your recovery PIN (4+ characters)" }

            val body = JSONObject()
                .put("action", "restore_backup")
                .put("identifier", id)
                .put("pinHash", hashRecoveryPin(pin))
                .toString()

            val resp = postJson(base, body)
            val json = JSONObject(resp)
            if (!json.optBoolean("ok", false)) {
                error(json.optString("error", "Account not found or wrong PIN"))
            }

            val dataStr = json.optString("data")
            require(dataStr.isNotBlank()) { "No backup data saved for this account yet" }

            socialStore.setSyncServerUrl(base)
            restoreFullBackupJson(JSONObject(dataStr))
        }
    }

    private fun parseSongs(arr: JSONArray): List<SharedSongPayload> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            add(
                SharedSongPayload(
                    id = id,
                    title = o.optString("title", "Song"),
                    artist = o.optString("artist", "Unknown Artist"),
                    album = o.optString("album").takeIf { it.isNotBlank() },
                    thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                    durationSeconds = o.optInt("durationSeconds", -1),
                ),
            )
        }
    }

    private fun requireValidUrl(raw: String): String {
        val cleaned = raw.trim().trimEnd('/')
        require(cleaned.startsWith("https://") || cleaned.startsWith("http://")) {
            "Paste your Google Sheet Web App URL (starts with https://)"
        }
        return cleaned
    }

    private fun postJson(urlStr: String, body: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        return try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Server returned HTTP $code")
            resp
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val SHEET_CHUNK_SIZE = 40_000
        private const val MAX_CHUNKS = 20

        /** Deterministic SHA-256 hash so raw recovery PINs are never sent or stored in the Google Sheet. */
        fun hashRecoveryPin(pin: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val bytes = md.digest("dragon-recovery-v1:${pin.trim()}".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        /** Deterministic SHA-256 hash for optional security question answers (case-insensitive). */
        fun hashSecurityAnswer(answer: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val bytes = md.digest("dragon-secq-v1:${answer.trim().lowercase()}".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
