package com.mochyy.mochymusic.ui.screens.dragon

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.dragon.DragonAccountBackupManager
import com.mochyy.mochymusic.friends.SocialState
import com.mochyy.mochymusic.friends.SocialStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject

@Immutable
data class DragonAccountUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
)

@HiltViewModel
class DragonAccountViewModel @Inject constructor(
    private val socialStore: SocialStore,
    private val backupManager: DragonAccountBackupManager,
) : ViewModel() {

    val socialState: StateFlow<SocialState> = socialStore.state

    private val _uiState = MutableStateFlow(DragonAccountUiState())
    val uiState: StateFlow<DragonAccountUiState> = _uiState.asStateFlow()

    fun saveCloudBackup(serverUrl: String, email: String, pin: String) {
        viewModelScope.launch {
            _uiState.value = DragonAccountUiState(isBusy = true)
            val result = backupManager.uploadBackupToSheet(serverUrl, email, pin)
            result.onSuccess { msg ->
                _uiState.value = DragonAccountUiState(isBusy = false, statusMessage = msg, isError = false)
            }.onFailure { err ->
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = err.message ?: "Backup failed",
                    isError = true,
                )
            }
        }
    }

    fun loginAndRestore(serverUrl: String, identifier: String, pin: String) {
        viewModelScope.launch {
            _uiState.value = DragonAccountUiState(isBusy = true)
            val result = backupManager.loginAndRestoreFromSheet(serverUrl, identifier, pin)
            result.onSuccess { sum ->
                val msg = "Welcome back @${sum.username} (${sum.uid})! Restored " +
                    "${sum.friendsCount} friends, ${sum.messagesCount} messages, " +
                    "${sum.aiMessagesCount} AI chats, ${sum.journalCount} journal entries, " +
                    "${sum.likedSongsRestored} liked songs & ${sum.playlistsRestored} playlists."
                _uiState.value = DragonAccountUiState(isBusy = false, statusMessage = msg, isError = false)
            }.onFailure { err ->
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = err.message ?: "Login/restore failed",
                    isError = true,
                )
            }
        }
    }

    fun exportToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = DragonAccountUiState(isBusy = true)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = backupManager.buildFullBackupJson().toString(2)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open selected file")
                    socialStore.markBackupNow()
                }
            }
            res.onSuccess {
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = "Saved Dragon recovery file! Keep it on Google Drive or your phone.",
                    isError = false,
                )
            }.onFailure { err ->
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = err.message ?: "Could not save file",
                    isError = true,
                )
            }
        }
    }

    fun restoreFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = DragonAccountUiState(isBusy = true)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read selected file")
                    backupManager.restoreFullBackupJson(JSONObject(text))
                }
            }
            res.onSuccess { sum ->
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = "Restored @${sum.username} (${sum.uid})! " +
                        "${sum.friendsCount} friends, ${sum.likedSongsRestored} liked songs, " +
                        "${sum.playlistsRestored} playlists & AI memory loaded.",
                    isError = false,
                )
            }.onFailure { err ->
                _uiState.value = DragonAccountUiState(
                    isBusy = false,
                    statusMessage = err.message ?: "Invalid backup file",
                    isError = true,
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
