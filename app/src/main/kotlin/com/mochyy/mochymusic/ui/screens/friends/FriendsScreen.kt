package com.mochyy.mochymusic.ui.screens.friends

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.ui.graphics.asImageBitmap
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.friends.QrCodeGenerator
import com.mochyy.mochymusic.friends.SharedSongPayload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.friends.SocialFriend
import com.mochyy.mochymusic.friends.SocialMessage
import com.mochyy.mochymusic.friends.SocialProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    navController: NavController,
    viewModel: SocialViewModel = hiltViewModel(),
) {
    val state by viewModel.socialState.collectAsState()
    val extras by viewModel.extras.collectAsState()
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val snackbarHostState = remember { SnackbarHostState() }

    var addInput by remember { mutableStateOf("") }
    var friendSearch by remember { mutableStateOf("") }
    var showEditProfile by remember { mutableStateOf(false) }
    var showSyncSheet by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    LaunchedEffect(extras.notice) {
        val msg = extras.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearNotice()
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomInset),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dragon_social_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showSyncSheet = true },
                        ) {
                            Icon(
                                imageVector = if (state.hasSyncServer) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (state.hasSyncServer) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.hasSyncServer) stringResource(R.string.dragon_social_synced_badge)
                                else stringResource(R.string.dragon_social_on_device_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.hasSyncServer) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (state.hasSyncServer) {
                        IconButton(
                            onClick = {
                                val meta = playerConnection?.mediaMetadata?.value
                                val nowSong = meta?.let {
                                    SharedSongPayload(
                                        id = it.id,
                                        title = it.title,
                                        artist = it.artists.joinToString(", ") { a -> a.name }.ifBlank { "Unknown Artist" },
                                    )
                                }
                                viewModel.syncNowPlayingAndFriends(nowSong)
                            },
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.dragon_social_refresh))
                        }
                    }
                    IconButton(onClick = { navController.navigate("dragon_account") }) {
                        Icon(Icons.Rounded.Badge, contentDescription = stringResource(R.string.dragon_account_title))
                    }
                    IconButton(onClick = { showSyncSheet = true }) {
                        Icon(Icons.Rounded.Sync, contentDescription = stringResource(R.string.dragon_social_sync_settings))
                    }
                }

                if (extras.isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomInset + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // My UID Card
                    item(key = "my_uid") {
                        ProfileUidCard(
                            profile = state.profile,
                            onCopyUid = {
                                copyToClipboard(context, "Dragon UID", state.profile.uid)
                                android.widget.Toast.makeText(context, "Copied ${state.profile.uid}", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            onShareInvite = {
                                shareText(context, viewModel.buildFriendShareText(state.profile))
                            },
                            onShowQr = { showQrDialog = true },
                            onEdit = { showEditProfile = true },
                        )
                    }

                    // Add Friend by Username / UID
                    item(key = "add_friend") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.dragon_social_add_friend),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                                OutlinedTextField(
                                    value = addInput,
                                    onValueChange = { addInput = it },
                                    placeholder = { Text(stringResource(R.string.dragon_social_add_friend_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val clip = readFromClipboard(context)
                                            if (clip.isNotBlank()) addInput = clip
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.dragon_social_paste_invite))
                                    }
                                    Button(
                                        onClick = {
                                            val v = addInput
                                            addInput = ""
                                            viewModel.addFriend(v)
                                        },
                                        enabled = addInput.isNotBlank() && !extras.isBusy,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.dragon_social_add_friend))
                                    }
                                }
                            }
                        }
                    }

                    // Friends section header + live search
                    item(key = "friends_header") {
                        Text(
                            text = "Friends (${state.friends.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                    }

                    if (state.friends.size >= 2) {
                        item(key = "friends_search") {
                            OutlinedTextField(
                                value = friendSearch,
                                onValueChange = { friendSearch = it },
                                placeholder = { Text("Search friends by name, @handle, or UID", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    val filteredFriends = if (friendSearch.isBlank()) {
                        state.friends
                    } else {
                        val q = friendSearch.trim().lowercase()
                        state.friends.filter {
                            it.displayName.lowercase().contains(q) ||
                                it.username.lowercase().contains(q) ||
                                it.uid.lowercase().contains(q)
                        }
                    }

                    if (state.friends.isEmpty()) {
                        item(key = "friends_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.dragon_social_friends_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else if (filteredFriends.isEmpty()) {
                        item(key = "friends_no_match") {
                            Text(
                                text = "No friends match \"$friendSearch\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        items(filteredFriends, key = { it.uid }) { friend ->
                            val lastMsg = state.messagesByPeer[friend.uid]?.lastOrNull()
                            FriendRowCard(
                                friend = friend,
                                lastMessage = lastMsg,
                                onOpenChat = { navController.navigate("dragon_friends/chat/${android.net.Uri.encode(friend.uid)}") },
                                onRemove = { viewModel.removeFriend(friend.uid) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            profile = state.profile,
            onDismiss = { showEditProfile = false },
            onSave = { username, displayName, bio ->
                viewModel.updateProfile(username, displayName, bio)
                showEditProfile = false
            },
        )
    }

    if (showSyncSheet) {
        SyncServerSheet(
            currentUrl = state.syncServerUrl,
            onDismiss = { showSyncSheet = false },
            onSave = { url ->
                viewModel.saveSyncServerUrl(url)
                showSyncSheet = false
            },
        )
    }

    if (showQrDialog) {
        val shareCode = remember(state.profile) { viewModel.buildFriendShareCode(state.profile) }
        QrInviteDialog(
            profile = state.profile,
            shareCode = shareCode,
            onCopyCode = {
                copyToClipboard(context, "Dragon invite code", shareCode)
                android.widget.Toast.makeText(context, "Copied invite code", android.widget.Toast.LENGTH_SHORT).show()
            },
            onShare = { shareText(context, viewModel.buildFriendShareText(state.profile)) },
            onDismiss = { showQrDialog = false },
        )
    }
}

@Composable
private fun ProfileUidCard(
    profile: SocialProfile,
    onCopyUid: () -> Unit,
    onShareInvite: () -> Unit,
    onShowQr: () -> Unit,
    onEdit: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(22.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = profile.displayName.take(1).uppercase().ifBlank { "D" },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "@${profile.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.dragon_social_edit_profile))
                }
            }

            if (profile.bio.isNotBlank()) {
                Text(
                    text = profile.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dragon_social_your_uid),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = profile.uid,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onCopyUid) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.dragon_social_copy_uid), modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onShareInvite, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.dragon_social_share_profile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(onClick = onShowQr) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = stringResource(R.string.dragon_qr_invite), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QR")
                }
            }
        }
    }
}

@Composable
private fun QrInviteDialog(
    profile: SocialProfile,
    shareCode: String,
    onCopyCode: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val qrBitmap = remember(shareCode) { QrCodeGenerator.createBitmap(shareCode, pixelSize = 560) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.dragon_qr_invite), fontWeight = FontWeight.Bold)
                Text(
                    text = "@${profile.username} · ${profile.uid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (qrBitmap != null) {
                    Surface(
                        color = androidx.compose.ui.graphics.Color.White,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 2.dp,
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Dragon friend QR code",
                            modifier = Modifier
                                .size(220.dp)
                                .padding(10.dp),
                        )
                    }
                    Text(
                        text = "Scan or copy this Dragon invite code to add you right away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Your profile name is too long for a compact QR code. Copy or share the invite code instead:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onCopyCode, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy invite code")
                }
            }
        },
        confirmButton = {
            Button(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun FriendRowCard(
    friend: SocialFriend,
    lastMessage: SocialMessage?,
    onOpenChat: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenChat),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = friend.displayName.take(1).uppercase().ifBlank { "F" },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "@${friend.username} · ${friend.uid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!friend.nowPlayingTitle.isNullOrBlank()) {
                    val artistPart = friend.nowPlayingArtist?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Listening: ${friend.nowPlayingTitle}$artistPart",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                lastMessage?.let { msg ->
                    val preview = when {
                        msg.playlist != null -> "🎶 ${msg.playlist.name} (${msg.playlist.tracks.size} songs)"
                        msg.song != null -> "🎵 ${msg.song.title}"
                        msg.text.isNotBlank() -> msg.text
                        else -> ""
                    }
                    if (preview.isNotBlank()) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: SocialProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dragon_social_edit_profile)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "UID: ${profile.uid} (permanent user number)",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (@handle)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Short status / bio") },
                    maxLines = 2,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(username, displayName, bio) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SyncServerSheet(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var url by remember(currentUrl) { mutableStateOf(currentUrl) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Cross-Phone Sync (Optional)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "By default, Friends & UID runs privately on your phone — you can share UID/song codes over any app. " +
                    "To sync friends, chat, and songs live across phones using your own free Google Sheet, paste your Apps Script " +
                    "Web App URL below (setup guide: docs/dragon-friends-sheet-script.gs).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Google Sheet Web App URL (or leave blank)") },
                placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (url.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) { Text("Use offline") }
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onSave(url) }) { Text("Save") }
            }
        }
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun readFromClipboard(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    return cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
}

internal fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share via"))
}
