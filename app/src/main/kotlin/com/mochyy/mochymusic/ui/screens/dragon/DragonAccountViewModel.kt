package com.mochyy.mochymusic.ui.screens.dragon

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.dragon.BackupPreviewCounts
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
    val preview: BackupPreviewCounts = BackupPreviewCounts(),
)

@HiltViewModel
class DragonAccountViewModel @Inject constructor(
    private val socialStore: SocialStore,
    private val backupManager: DragonAccountBackupManager,
) : ViewModel() {

    val socialState: StateFlow<SocialState> = socialStore.state

    private val _uiState = MutableStateFlow(DragonAccountUiState())
    val uiState: StateFlow<DragonAccountUiState> = _uiState.asStateFlow()

    init {
        refreshPreview()
    }

    fun refreshPreview() {
        viewModelScope.launch {
            val counts = backupManager.getPreviewCounts()
            _uiState.update { it.copy(preview = counts) }
        }
    }

    fun testSheetConnection(serverUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            backupManager.testSheetConnection(serverUrl)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = err.message ?: "Connection failed", isError = true) }
                }
        }
    }

    fun createNewAccount(
        serverUrl: String,
        displayName: String,
        username: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            backupManager.createNewAccount(serverUrl, displayName, username, email, password)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                    refreshPreview()
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = err.message ?: "Could not create account", isError = true) }
                }
        }
    }

    fun changeEmail(serverUrl: String, newEmail: String, currentPassword: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            backupManager.changeEmail(serverUrl, newEmail, currentPassword)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                    onDone(true, msg)
                }
                .onFailure { err ->
                    val m = err.message ?: "Could not change email"
                    _uiState.update { it.copy(isBusy = false, statusMessage = m, isError = true) }
                    onDone(false, m)
                }
        }
    }

    fun changePassword(serverUrl: String, currentPassword: String, newPassword: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            backupManager.changePassword(serverUrl, currentPassword, newPassword)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                    onDone(true, msg)
                }
                .onFailure { err ->
                    val m = err.message ?: "Could not change password"
                    _uiState.update { it.copy(isBusy = false, statusMessage = m, isError = true) }
                    onDone(false, m)
                }
        }
    }

    fun updateMoreLoginDetails(
        serverUrl: String,
        displayName: String,
        username: String,
        bio: String,
        recoveryPhone: String,
        securityQuestion: String,
        securityAnswer: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            backupManager.updateMoreLoginDetails(
                serverUrl, displayName, username, bio, recoveryPhone, securityQuestion, securityAnswer,
            ).onSuccess { msg ->
                _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                onDone(true, msg)
            }.onFailure { err ->
                val m = err.message ?: "Could not save login details"
                _uiState.update { it.copy(isBusy = false, statusMessage = m, isError = true) }
                onDone(false, m)
            }
        }
    }

    fun saveCloudBackup(serverUrl: String, email: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            val result = backupManager.uploadBackupToSheet(serverUrl, email, pin)
            result.onSuccess { msg ->
                _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                refreshPreview()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.message ?: "Backup failed",
                        isError = true,
                    )
                }
            }
        }
    }

    fun loginAndRestore(serverUrl: String, identifier: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            val result = backupManager.loginAndRestoreFromSheet(serverUrl, identifier, pin)
            result.onSuccess { sum ->
                val msg = "Welcome back @${sum.username} (${sum.uid})! Restored " +
                    "${sum.friendsCount} friends, ${sum.messagesCount} messages, " +
                    "${sum.aiMessagesCount} AI chats, ${sum.journalCount} journal entries, " +
                    "${sum.likedSongsRestored} liked songs & ${sum.playlistsRestored} playlists."
                _uiState.update { it.copy(isBusy = false, statusMessage = msg, isError = false) }
                refreshPreview()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.message ?: "Login/restore failed",
                        isError = true,
                    )
                }
            }
        }
    }

    fun exportToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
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
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Saved Dragon recovery file! Keep it on Google Drive or your phone.",
                        isError = false,
                    )
                }
                refreshPreview()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.message ?: "Could not save file",
                        isError = true,
                    )
                }
            }
        }
    }

    fun restoreFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = null) }
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read selected file")
                    backupManager.restoreFullBackupJson(JSONObject(text))
                }
            }
            res.onSuccess { sum ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Restored @${sum.username} (${sum.uid})! " +
                            "${sum.friendsCount} friends, ${sum.likedSongsRestored} liked songs, " +
                            "${sum.playlistsRestored} playlists & AI memory loaded.",
                        isError = false,
                    )
                }
                refreshPreview()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.message ?: "Invalid backup file",
                        isError = true,
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
