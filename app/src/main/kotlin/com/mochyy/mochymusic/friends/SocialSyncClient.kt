package com.mochyy.mochymusic.friends

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Optional HTTP sync client for Dragon Friends & UID.
 * Works with the included free Google Sheet Apps Script (`docs/dragon-friends-sheet-script.gs`)
 * or any simple compatible JSON endpoint provided by the user.
 *
 * No URL or API key is hardcoded in the app — if unconfigured, the app stays cleanly in on-device mode.
 */
object SocialSyncClient {

    suspend fun registerProfile(
        serverUrl: String,
        profile: SocialProfile,
        nowPlayingTitle: String? = null,
        nowPlayingArtist: String? = null,
    ): Result<SocialProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = requireValidUrl(serverUrl)
                val body = JSONObject()
                    .put("action", "register")
                    .put("uid", profile.uid)
                    .put("username", profile.username)
                    .put("displayName", profile.displayName)
                    .put("bio", profile.bio)
                    .put("nowPlayingTitle", nowPlayingTitle ?: "")
                    .put("nowPlayingArtist", nowPlayingArtist ?: "")
                    .put("nowPlayingUpdatedAt", if (!nowPlayingTitle.isNullOrBlank()) System.currentTimeMillis() else 0L)
                    .toString()
                val raw = postJson(base, body)
                val json = JSONObject(raw)
                if (!json.optBoolean("ok", true)) {
                    error(json.optString("error", "Could not register profile"))
                }
                profile
            }
        }

    suspend fun lookupFriend(serverUrl: String, query: String): Result<SocialFriend?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = requireValidUrl(serverUrl)
                val clean = URLEncoder.encode(query.trim().removePrefix("@"), "UTF-8")
                val sep = if (base.contains("?")) "&" else "?"
                val raw = getJson("$base${sep}action=lookup&query=$clean")
                val json = JSONObject(raw)
                val userObj = json.optJSONObject("user") ?: return@runCatching null
                val uid = userObj.optString("uid").trim()
                val username = userObj.optString("username").trim()
                if (uid.isEmpty() && username.isEmpty()) return@runCatching null
                SocialFriend(
                    uid = uid.ifBlank { SocialStore.deterministicUidForUsername(username) },
                    username = SocialStore.normalizeUsername(username),
                    displayName = userObj.optString("displayName").ifBlank { username },
                    nowPlayingTitle = userObj.optString("nowPlayingTitle").takeIf { it.isNotBlank() },
                    nowPlayingArtist = userObj.optString("nowPlayingArtist").takeIf { it.isNotBlank() },
                    nowPlayingUpdatedAt = userObj.optLong("nowPlayingUpdatedAt", 0L),
                )
            }
        }

    suspend fun sendMessage(
        serverUrl: String,
        toUid: String,
        message: SocialMessage,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val base = requireValidUrl(serverUrl)
            val payload = JSONObject()
                .put("action", "send_message")
                .put("id", message.id)
                .put("fromUid", message.senderUid)
                .put("fromName", message.senderName)
                .put("toUid", toUid)
                .put("text", message.text)
                .put("timestamp", message.timestamp)
                .apply {
                    message.song?.let { s ->
                        put(
                            "song",
                            JSONObject()
                                .put("id", s.id)
                                .put("title", s.title)
                                .put("artist", s.artist)
                                .put("album", s.album ?: "")
                                .put("thumbnailUrl", s.thumbnailUrl ?: "")
                                .put("durationSeconds", s.durationSeconds),
                        )
                    }
                    message.playlist?.let { p ->
                        put(
                            "playlist",
                            JSONObject()
                                .put("name", p.name)
                                .put(
                                    "tracks",
                                    JSONArray().apply {
                                        p.tracks.take(25).forEach { s ->
                                            put(
                                                JSONObject()
                                                    .put("id", s.id)
                                                    .put("title", s.title)
                                                    .put("artist", s.artist)
                                                    .put("album", s.album ?: "")
                                                    .put("thumbnailUrl", s.thumbnailUrl ?: "")
                                                    .put("durationSeconds", s.durationSeconds),
                                            )
                                        }
                                    },
                                ),
                        )
                    }
                }
            val raw = postJson(base, payload.toString())
            val json = JSONObject(raw)
            if (!json.optBoolean("ok", true)) {
                error(json.optString("error", "Send failed"))
            }
        }
    }

    suspend fun fetchMessages(
        serverUrl: String,
        myUid: String,
        peerUid: String,
    ): Result<List<SocialMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = requireValidUrl(serverUrl)
            val sep = if (base.contains("?")) "&" else "?"
            val url = "$base${sep}action=messages&uid=${URLEncoder.encode(myUid, "UTF-8")}&peerUid=${URLEncoder.encode(peerUid, "UTF-8")}"
            val raw = getJson(url)
            val json = JSONObject(raw)
            val arr = json.optJSONArray("messages") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val songObj = m.optJSONObject("song")
                    val song = songObj?.optString("id")?.takeIf { it.isNotBlank() }?.let { songId ->
                        SharedSongPayload(
                            id = songId,
                            title = songObj.optString("title", "Song"),
                            artist = songObj.optString("artist", "Unknown Artist"),
                            album = songObj.optString("album").takeIf { it.isNotBlank() },
                            thumbnailUrl = songObj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                            durationSeconds = songObj.optInt("durationSeconds", -1),
                        )
                    }
                    val plObj = m.optJSONObject("playlist")
                    val playlist = plObj?.let { po ->
                        val pName = po.optString("name", "Shared Playlist")
                        val tArr = po.optJSONArray("tracks") ?: JSONArray()
                        val tracks = buildList {
                            for (j in 0 until tArr.length()) {
                                val to = tArr.optJSONObject(j) ?: continue
                                val tid = to.optString("id").takeIf { it.isNotBlank() } ?: continue
                                add(
                                    SharedSongPayload(
                                        id = tid,
                                        title = to.optString("title", "Song"),
                                        artist = to.optString("artist", "Unknown Artist"),
                                        album = to.optString("album").takeIf { it.isNotBlank() },
                                        thumbnailUrl = to.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                                        durationSeconds = to.optInt("durationSeconds", -1),
                                    ),
                                )
                            }
                        }
                        if (tracks.isNotEmpty()) SharedPlaylistPayload(pName, tracks) else null
                    }
                    add(
                        SocialMessage(
                            id = m.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            peerUid = peerUid,
                            senderUid = m.optString("fromUid"),
                            senderName = m.optString("fromName", "Friend"),
                            text = m.optString("text"),
                            song = song,
                            playlist = playlist,
                            timestamp = m.optLong("timestamp", System.currentTimeMillis()),
                            isLocalOnly = false,
                        ),
                    )
                }
            }
        }.onFailure { err ->
            Timber.tag("SocialSyncClient").w(err, "Fetching messages failed")
        }
    }

    private fun requireValidUrl(raw: String): String {
        val cleaned = raw.trim().trimEnd('/')
        require(cleaned.startsWith("https://") || cleaned.startsWith("http://")) {
            "Server URL must start with https:// or http://"
        }
        return cleaned
    }

    private fun getJson(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 8_000
            readTimeout = 10_000
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Server returned HTTP $code")
            body
        } finally {
            conn.disconnect()
        }
    }

    private fun postJson(urlStr: String, body: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = true
            connectTimeout = 8_000
            readTimeout = 12_000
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
}
