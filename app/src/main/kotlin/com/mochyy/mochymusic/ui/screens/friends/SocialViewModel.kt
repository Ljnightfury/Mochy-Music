package com.mochyy.mochymusic.ui.screens.friends

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.backend.CatalogBackend
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.PlaylistEntity
import com.mochyy.mochymusic.db.entities.PlaylistSongMap
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.module.catalog.SearchFilter
import com.mochyy.mochymusic.module.catalog.SongItem
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.friends.SharedPlaylistPayload
import com.mochyy.mochymusic.friends.SharedSongPayload
import com.mochyy.mochymusic.friends.SocialFriend
import com.mochyy.mochymusic.friends.SocialMessage
import com.mochyy.mochymusic.friends.SocialProfile
import com.mochyy.mochymusic.friends.SocialState
import com.mochyy.mochymusic.friends.SocialStore
import com.mochyy.mochymusic.friends.SocialSyncClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
data class SocialUiExtras(
    val isBusy: Boolean = false,
    val isRefreshingChat: Boolean = false,
    val isSearchingSongs: Boolean = false,
    val librarySongs: List<SharedSongPayload> = emptyList(),
    val libraryPlaylists: List<SharedPlaylistPayload> = emptyList(),
    val songSearchResults: List<SharedSongPayload> = emptyList(),
    val notice: String? = null,
)

@HiltViewModel
class SocialViewModel @Inject constructor(
    private val store: SocialStore,
    private val database: MusicDatabase,
) : ViewModel() {

    val socialState: StateFlow<SocialState> = store.state

    private val _extras = MutableStateFlow(SocialUiExtras())
    val extras: StateFlow<SocialUiExtras> = _extras.asStateFlow()

    fun updateProfile(username: String, displayName: String, bio: String, nowPlaying: SharedSongPayload? = null) {
        viewModelScope.launch {
            _extras.update { it.copy(isBusy = true) }
            val updated = store.updateProfile(username, displayName, bio)
            val serverUrl = socialState.value.syncServerUrl
            val msg = if (socialState.value.hasSyncServer) {
                val res = SocialSyncClient.registerProfile(serverUrl, updated, nowPlaying?.title, nowPlaying?.artist)
                if (res.isSuccess) {
                    store.markSyncedNow()
                    "Profile saved & synced (@${updated.username})"
                } else {
                    "Saved locally (sync failed: ${res.exceptionOrNull()?.message ?: "offline"})"
                }
            } else {
                "Profile saved (@${updated.username})"
            }
            _extras.update { it.copy(isBusy = false, notice = msg) }
        }
    }

    fun syncNowPlayingAndFriends(currentSong: SharedSongPayload?) {
        val state = socialState.value
        if (!state.hasSyncServer) return
        viewModelScope.launch {
            _extras.update { it.copy(isBusy = true) }
            SocialSyncClient.registerProfile(
                state.syncServerUrl,
                state.profile,
                currentSong?.title,
                currentSong?.artist,
            )
            state.friends.forEach { f ->
                SocialSyncClient.lookupFriend(state.syncServerUrl, f.uid).getOrNull()?.let { updated ->
                    store.addOrUpdateFriend(updated)
                }
            }
            store.markSyncedNow()
            _extras.update { it.copy(isBusy = false, notice = "Updated friends & Now Listening status") }
        }
    }

    fun saveSyncServerUrl(rawUrl: String) {
        viewModelScope.launch {
            _extras.update { it.copy(isBusy = true) }
            val cleaned = rawUrl.trim()
            store.setSyncServerUrl(cleaned)
            val notice = if (cleaned.startsWith("https://") || cleaned.startsWith("http://")) {
                val res = SocialSyncClient.registerProfile(cleaned, socialState.value.profile)
                if (res.isSuccess) {
                    store.markSyncedNow()
                    "Connected! Your UID & @${socialState.value.profile.username} are registered."
                } else {
                    "URL saved, but registration failed: ${res.exceptionOrNull()?.message ?: "check URL"}"
                }
            } else {
                "Switched to on-device mode"
            }
            _extras.update { it.copy(isBusy = false, notice = notice) }
        }
    }

    fun addFriend(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _extras.update { it.copy(isBusy = true) }
            val current = socialState.value
            val parsedLocal = store.parseFriendShareInput(text)

            val resolved: SocialFriend? = if (current.hasSyncServer && !text.contains("dragon://friend")) {
                val lookupQuery = parsedLocal?.username?.takeIf { !text.uppercase().startsWith("DRG-") } ?: text
                SocialSyncClient.lookupFriend(current.syncServerUrl, lookupQuery).getOrNull() ?: parsedLocal
            } else {
                parsedLocal
            }

            if (resolved == null) {
                _extras.update { it.copy(isBusy = false, notice = "Enter a valid @username, DRG UID, or invite code") }
                return@launch
            }

            if (resolved.uid.equals(current.profile.uid, ignoreCase = true)) {
                _extras.update { it.copy(isBusy = false, notice = "That's your own UID!") }
                return@launch
            }

            val saved = store.addOrUpdateFriend(resolved)
            val statusText = if (current.hasSyncServer) {
                "Added @${saved.username} (${saved.uid})"
            } else {
                "Added @${saved.username} locally — connect a sync server to chat live across phones"
            }
            _extras.update { it.copy(isBusy = false, notice = statusText) }
        }
    }

    fun removeFriend(uid: String) {
        viewModelScope.launch {
            store.removeFriend(uid)
            _extras.update { it.copy(notice = "Friend removed") }
        }
    }

    fun buildFriendShareCode(profile: SocialProfile = socialState.value.profile): String =
        store.buildFriendShareCode(profile)

    fun buildFriendShareText(profile: SocialProfile = socialState.value.profile): String {
        val code = store.buildFriendShareCode(profile)
        return "Add me on Dragon Music!\nUsername: @${profile.username}\nUID: ${profile.uid}\n$code"
    }

    fun buildSongShareText(song: SharedSongPayload): String {
        val code = store.buildSongShareCode(song, socialState.value.profile)
        return "🎵 Listen to \"${song.title}\" by ${song.artist} on Dragon!\n$code"
    }

    fun buildPlaylistShareText(playlist: SharedPlaylistPayload): String = buildString {
        appendLine("🎶 Playlist: ${playlist.name} (${playlist.tracks.size} songs)")
        playlist.tracks.take(12).forEachIndexed { idx, s ->
            appendLine("${idx + 1}. ${s.title} — ${s.artist}")
        }
        append("Shared from Dragon Music!")
    }

    fun sendMessage(
        peerUid: String,
        rawText: String,
        song: SharedSongPayload? = null,
        playlist: SharedPlaylistPayload? = null,
    ) {
        val text = rawText.trim()
        if (text.isEmpty() && song == null && playlist == null) return

        val profile = socialState.value.profile
        val msg = SocialMessage(
            peerUid = peerUid,
            senderUid = profile.uid,
            senderName = profile.displayName,
            text = text,
            song = song,
            playlist = playlist,
            isLocalOnly = true,
        )

        viewModelScope.launch {
            store.addMessage(msg)
            val state = socialState.value
            if (state.hasSyncServer) {
                val res = SocialSyncClient.sendMessage(state.syncServerUrl, peerUid, msg)
                if (res.isSuccess) {
                    store.markMessageSynced(peerUid, msg.id)
                } else {
                    _extras.update { it.copy(notice = "Saved locally — couldn't reach sync server") }
                }
            } else if (song != null || playlist != null) {
                _extras.update { it.copy(notice = "Sent inside chat (saved locally)") }
            }
        }
    }

    fun refreshMessages(peerUid: String) {
        val state = socialState.value
        if (!state.hasSyncServer) {
            _extras.update { it.copy(notice = "No sync server connected — tap Sync server in Friends to chat live") }
            return
        }
        viewModelScope.launch {
            _extras.update { it.copy(isRefreshingChat = true) }
            val res = SocialSyncClient.fetchMessages(state.syncServerUrl, state.profile.uid, peerUid)
            res.onSuccess { list ->
                store.mergeMessages(peerUid, list)
            }.onFailure { err ->
                _extras.update { it.copy(notice = "Refresh failed: ${err.message ?: "check connection"}") }
            }
            _extras.update { it.copy(isRefreshingChat = false) }
        }
    }

    fun importSongCodeIntoChat(peerUid: String, friendName: String, raw: String) {
        val parsed = store.parseSongShareCode(raw)
        if (parsed == null) {
            _extras.update { it.copy(notice = "No valid Dragon song code found") }
            return
        }
        val (song, fromName) = parsed
        val msg = SocialMessage(
            peerUid = peerUid,
            senderUid = peerUid,
            senderName = fromName ?: friendName,
            text = "Shared a song with you",
            song = song,
            isLocalOnly = true,
        )
        viewModelScope.launch {
            store.addMessage(msg)
            _extras.update { it.copy(notice = "Imported \"${song.title}\"") }
        }
    }

    fun loadLibrarySongsForPicker() {
        viewModelScope.launch(Dispatchers.IO) {
            val songs = runCatching { database.likedSongsByCreateDateAsc().first() }
                .getOrDefault(emptyList())
                .ifEmpty { runCatching { database.songsByPlayTimeAsc().first() }.getOrDefault(emptyList()) }
                .take(40)
                .map { s ->
                    SharedSongPayload(
                        id = s.id,
                        title = s.song.title,
                        artist = s.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                        album = s.album?.title ?: s.song.albumName,
                        thumbnailUrl = s.song.thumbnailUrl,
                        durationSeconds = s.song.duration,
                    )
                }

            val playlists = runCatching { database.playlistsByCreateDateAsc().first() }
                .getOrDefault(emptyList())
                .take(25)
                .mapNotNull { pl ->
                    val plSongs = runCatching { database.playlistSongsBlocking(pl.id) }.getOrDefault(emptyList())
                    if (plSongs.isEmpty()) return@mapNotNull null
                    SharedPlaylistPayload(
                        name = pl.playlist.name,
                        tracks = plSongs.take(25).map { ps ->
                            SharedSongPayload(
                                id = ps.song.id,
                                title = ps.song.song.title,
                                artist = ps.song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                                album = ps.song.album?.title ?: ps.song.song.albumName,
                                thumbnailUrl = ps.song.song.thumbnailUrl,
                                durationSeconds = ps.song.song.duration,
                            )
                        },
                    )
                }

            _extras.update { it.copy(librarySongs = songs, libraryPlaylists = playlists) }
        }
    }

    fun searchSongsForPicker(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _extras.update { it.copy(songSearchResults = emptyList(), isSearchingSongs = false) }
            return
        }
        viewModelScope.launch {
            _extras.update { it.copy(isSearchingSongs = true) }
            val localMatches = _extras.value.librarySongs.filter {
                it.title.contains(clean, ignoreCase = true) || it.artist.contains(clean, ignoreCase = true)
            }
            val onlineMatches = withContext(Dispatchers.IO) {
                if (!CatalogBackend.isAvailable.value) return@withContext emptyList()
                runCatching {
                    CatalogBackend.search(clean, SearchFilter.FILTER_SONG).getOrNull()
                        ?.items
                        ?.filterIsInstance<SongItem>()
                        ?.take(15)
                        ?.map { item ->
                            val meta = item.toMediaMetadata()
                            SharedSongPayload(
                                id = item.id,
                                title = item.title,
                                artist = item.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                                album = item.album?.name,
                                thumbnailUrl = meta.thumbnailUrl ?: item.thumbnail,
                                durationSeconds = item.duration ?: -1,
                            )
                        }
                        .orEmpty()
                }.getOrDefault(emptyList())
            }
            val merged = (localMatches + onlineMatches).distinctBy { it.id }
            _extras.update { it.copy(songSearchResults = merged, isSearchingSongs = false) }
        }
    }

    fun playSong(playerConnection: PlayerConnection?, song: SharedSongPayload) {
        val connection = playerConnection ?: run {
            _extras.update { it.copy(notice = "Player is not ready yet") }
            return
        }
        connection.playQueue(
            ListQueue(
                title = song.title,
                items = listOf(song.toMediaMetadata().toMediaItem()),
                startIndex = 0,
            ),
        )
        _extras.update { it.copy(notice = "Playing \"${song.title}\"") }
    }

    fun playPlaylist(playerConnection: PlayerConnection?, playlist: SharedPlaylistPayload) {
        val connection = playerConnection ?: run {
            _extras.update { it.copy(notice = "Player is not ready yet") }
            return
        }
        if (playlist.tracks.isEmpty()) return
        connection.playQueue(
            ListQueue(
                title = playlist.name,
                items = playlist.tracks.map { it.toMediaMetadata().toMediaItem() },
                startIndex = 0,
            ),
        )
        _extras.update { it.copy(notice = "Playing playlist \"${playlist.name}\"") }
    }

    fun saveSharedPlaylist(playlist: SharedPlaylistPayload) {
        if (playlist.tracks.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val playlistId = PlaylistEntity.generatePlaylistId()
            val cover = playlist.tracks.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            val unique = playlist.tracks.distinctBy { it.id }
            runCatching {
                database.query {
                    unique.forEach { insert(it.toMediaMetadata()) }
                    insert(
                        PlaylistEntity(
                            id = playlistId,
                            name = playlist.name,
                            bookmarkedAt = LocalDateTime.now(),
                            isEditable = true,
                            isLocal = true,
                            thumbnailUrl = cover,
                            description = "Shared via Dragon Friends",
                        ),
                    )
                    unique.forEachIndexed { idx, t ->
                        insert(PlaylistSongMap(songId = t.id, playlistId = playlistId, position = idx))
                    }
                }
            }.onSuccess {
                _extras.update { it.copy(notice = "Saved \"${playlist.name}\" (${unique.size} songs) to Library") }
            }.onFailure {
                _extras.update { it.copy(notice = "Could not save playlist") }
            }
        }
    }

    fun clearNotice() {
        _extras.update { it.copy(notice = null) }
    }
}
