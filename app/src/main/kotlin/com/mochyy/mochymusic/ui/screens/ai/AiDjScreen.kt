package com.mochyy.mochymusic.ui.screens.ai

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.mochyy.mochymusic.ai.AiPersonality
import com.mochyy.mochymusic.ui.screens.friends.copyToClipboard
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ai.AiChatMessage
import com.mochyy.mochymusic.ai.AiChatRole
import com.mochyy.mochymusic.ai.AiMode
import com.mochyy.mochymusic.ai.AiTrack
import com.mochyy.mochymusic.ai.AiTrackSource
import com.mochyy.mochymusic.ai.LocalAiSettings
import com.mochyy.mochymusic.ai.LocalServerStatus

private data class StarterPrompt(val emoji: String, val label: String, val prompt: String)

private val starterPrompts = listOf(
    StarterPrompt("👋", "Just talk", "Hey, can I tell you how my day went?"),
    StarterPrompt("😮‍💨", "Rough day", "I had a really rough, exhausting day today"),
    StarterPrompt("☀️", "Good news", "I just got amazing news and feel so happy!"),
    StarterPrompt("🌧️", "Rainy mood", "It's raining outside and I feel thoughtful and quiet"),
    StarterPrompt("⚡", "Suggest gym", "Suggest high energy workout songs for the gym"),
    StarterPrompt("🎧", "Make playlist", "Make a playlist called Rainy Night for cozy moods"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDjScreen(
    navController: NavController,
    initialMood: String? = null,
    viewModel: AiDjViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var composerText by remember { mutableStateOf("") }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.sendMessage(spoken, playerConnection)
            }
        }
    }

    LaunchedEffect(initialMood) {
        if (!initialMood.isNullOrBlank()) {
            viewModel.handleWidgetMood(initialMood, playerConnection)
        }
    }

    val moodAccent by animateColorAsState(
        targetValue = uiState.activeMood?.let { Color(it.accentHex) } ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(durationMillis = 600),
        label = "aiMoodAccent",
    )

    LaunchedEffect(uiState.messages.size, uiState.isThinking) {
        val total = uiState.messages.size + if (uiState.isThinking) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        val notice = uiState.statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearNotice()
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val miniPlayerBottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = miniPlayerBottom),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            moodAccent.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset)
                    .imePadding(),
            ) {
                // Classic Editorial Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { navController.navigateUp() },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(moodAccent.copy(alpha = 0.18f))
                            .border(1.dp, moodAccent.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_dragon_mark),
                            contentDescription = null,
                            tint = moodAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.settings.djName.ifBlank { stringResource(R.string.ai_dj_title) },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp,
                            ),
                            maxLines = 1,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(moodAccent),
                            )
                            Text(
                                text = uiState.activeMood?.let { "${it.label} · ${uiState.settings.personality.label}" }
                                    ?: "${uiState.settings.personality.label} · Private",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { navController.navigate("ai_journal") },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = stringResource(R.string.dragon_ai_journal_title),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (uiState.messages.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = { viewModel.clearChat() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.ai_dj_clear),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.ai_dj_settings),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

                // Mood Quick-Switch Bar (shown neatly once conversation begins so Welcome stays serene)
                if (uiState.messages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "😌 Chill" to "Play calm chill songs",
                            "🎯 Focus" to "Suggest focus study songs",
                            "⚡ Gym" to "Play high energy gym workout music",
                            "🌙 Sleep" to "Play sleepy ambient songs and set sleep timer 30 min",
                            "☀️ Happy" to "Suggest upbeat happy songs",
                            "🌧️ Rainy" to "It's raining and I want cozy songs",
                        ).forEach { (label, prompt) ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.sendMessage(prompt, playerConnection) },
                                enabled = !uiState.isThinking,
                                label = { Text(label, fontSize = 12.sp) },
                            )
                        }
                    }
                }

                // Messages or Welcome
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (uiState.messages.isEmpty()) {
                        item(key = "welcome") {
                            WelcomeCard(
                                accent = moodAccent,
                                onPickPrompt = { prompt ->
                                    viewModel.sendMessage(prompt, playerConnection)
                                },
                                onOpenSettings = { showSettingsSheet = true },
                            )
                        }
                    }

                    items(uiState.messages, key = { it.id }) { msg ->
                        if (msg.role == AiChatRole.USER) {
                            UserBubble(text = msg.text, accent = moodAccent)
                        } else {
                            AssistantBubble(
                                message = msg,
                                accent = msg.mood?.let { Color(it.accentHex) } ?: moodAccent,
                                onPlayAll = {
                                    viewModel.playAll(
                                        messageId = msg.id,
                                        tracks = msg.tracks,
                                        title = msg.mood?.label ?: "AI Mood Mix",
                                        playerConnection = playerConnection,
                                    )
                                },
                                onPlayTrack = { index ->
                                    viewModel.playAll(
                                        messageId = msg.id,
                                        tracks = msg.tracks,
                                        title = msg.mood?.label ?: "AI Mood Mix",
                                        playerConnection = playerConnection,
                                        startIndex = index,
                                    )
                                },
                                onQueueAll = {
                                    viewModel.queueAll(msg.id, msg.tracks, playerConnection)
                                },
                                onMakePlaylist = {
                                    val defaultName = msg.mood?.defaultPlaylistTitles?.firstOrNull() ?: "AI Mood Mix"
                                    viewModel.createPlaylistFromMessage(msg.id, defaultName, msg.mood?.label, msg.tracks)
                                },
                                onOpenPlaylist = { playlistId ->
                                    navController.navigate("local_playlist/$playlistId")
                                },
                                onSpeak = {
                                    if (ttsReady) {
                                        tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                    } else {
                                        android.widget.Toast.makeText(context, "Voice reader is getting ready", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onCopy = {
                                    copyToClipboard(context, "AI DJ Reply", msg.text)
                                    android.widget.Toast.makeText(context, "Copied reply", android.widget.Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }

                    if (uiState.isThinking) {
                        item(key = "thinking") {
                            ThinkingBubble(accent = moodAccent)
                        }
                    }
                }

                // Quick follow-up chips when there is already a conversation
                if (uiState.messages.isNotEmpty()) {
                    val lastHasTracks = uiState.messages.lastOrNull { it.role == AiChatRole.ASSISTANT }?.tracks?.isNotEmpty() == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!lastHasTracks) {
                            QuickChip("Suggest songs") { viewModel.sendMessage("suggest me songs for how I feel", playerConnection) }
                            QuickChip("Play for this mood") { viewModel.sendMessage("play songs for this mood", playerConnection) }
                            QuickChip("Make a playlist") { viewModel.sendMessage("make a playlist for this mood", playerConnection) }
                        } else {
                            QuickChip("Play those") { viewModel.sendMessage("play those", playerConnection) }
                            QuickChip("Make a playlist") { viewModel.sendMessage("make a playlist from those", playerConnection) }
                            QuickChip("More upbeat") { viewModel.sendMessage("more upbeat songs", playerConnection) }
                            QuickChip("Softer") { viewModel.sendMessage("softer calmer songs", playerConnection) }
                            QuickChip("Different vibe") { viewModel.sendMessage("different vibe", playerConnection) }
                        }
                    }
                }

                // Classic Elevated Composer Dock
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                start = 10.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = (12.dp + miniPlayerBottom * 0.15f).coerceAtLeast(12.dp),
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell your AI DJ how you feel…")
                                }
                                runCatching { speechLauncher.launch(intent) }
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(moodAccent.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.dragon_ai_voice),
                                tint = moodAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = composerText,
                            onValueChange = { composerText = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.ai_dj_input_hint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(24.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (composerText.isNotBlank() && !uiState.isThinking) {
                                        val msg = composerText
                                        composerText = ""
                                        viewModel.sendMessage(msg, playerConnection)
                                    }
                                },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (composerText.isNotBlank() && !uiState.isThinking) moodAccent
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable(enabled = composerText.isNotBlank() && !uiState.isThinking) {
                                    val msg = composerText
                                    composerText = ""
                                    viewModel.sendMessage(msg, playerConnection)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.ai_dj_send),
                                tint = if (composerText.isNotBlank() && !uiState.isThinking) Color.Black
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        AiEngineSettingsSheet(
            settings = uiState.settings,
            serverStatus = uiState.serverStatus,
            onDismiss = { showSettingsSheet = false },
            onSave = { mode, url, model, includeOnline, djName, personality, autoMoodEq ->
                viewModel.updateSettings(mode, url, model, includeOnline, djName, personality, autoMoodEq)
                showSettingsSheet = false
            },
            onTestServer = { url -> viewModel.checkLocalServer(url) },
        )
    }
}

@Composable
private fun WelcomeCard(
    accent: Color,
    onPickPrompt: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Concentric glowing crest emblem
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.08f))
                .border(1.dp, accent.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_dragon_mark),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.ai_dj_empty_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.ai_dj_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            color = accent.copy(alpha = 0.12f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "100% private · stays on your device",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = accent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.height(22.dp))

        val livePack by com.mochyy.mochymusic.dragon.DragonFlyUpdater.livePack.collectAsState()
        val combinedPrompts = remember(livePack.extraPrompts) {
            starterPrompts + livePack.extraPrompts.map { StarterPrompt(it.emoji, it.label, it.prompt) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            combinedPrompts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { starter ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                                .clickable { onPickPrompt(starter.prompt) },
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "${starter.emoji} ${starter.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = starter.prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        TextButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
            Spacer(Modifier.width(6.dp))
            Text("Personalize DJ name, voice & style", color = accent)
        }
    }
}

@Composable
private fun UserBubble(text: String, accent: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = accent.copy(alpha = 0.18f),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
            modifier = Modifier
                .widthIn(max = 300.dp)
                .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun AssistantBubble(
    message: AiChatMessage,
    accent: Color,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onQueueAll: () -> Unit,
    onMakePlaylist: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!message.engineUsed.isNullOrBlank()) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = message.engineUsed,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(
                    onClick = onSpeak,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Read aloud",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy reply",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Action status badges
            if (message.isPlayingNow || message.isQueued || message.playlistReceipt != null) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (message.isPlayingNow) {
                        StatusBanner(icon = Icons.Rounded.CheckCircle, text = stringResource(R.string.ai_dj_playing_now), accent = accent)
                    }
                    if (message.isQueued) {
                        StatusBanner(icon = Icons.AutoMirrored.Rounded.QueueMusic, text = stringResource(R.string.ai_dj_queued), accent = accent)
                    }
                    message.playlistReceipt?.let { receipt ->
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = accent)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = receipt.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${receipt.trackCount} songs saved to Library",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onOpenPlaylist(receipt.playlistId) }) {
                                    Text(stringResource(R.string.ai_dj_open_playlist), color = accent)
                                }
                            }
                        }
                    }
                }
            }

            if (message.tracks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                // Action buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onPlayAll,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.ai_dj_play_all), fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onQueueAll,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.ai_dj_queue_all), fontSize = 13.sp)
                    }
                    if (message.playlistReceipt == null) {
                        OutlinedButton(
                            onClick = onMakePlaylist,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.ai_dj_save_playlist), fontSize = 13.sp)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    message.tracks.take(8).forEachIndexed { index, track ->
                        AiTrackRow(track = track, accent = accent, onClick = { onPlayTrack(index) })
                    }
                    if (message.tracks.size > 8) {
                        Text(
                            text = "+ ${message.tracks.size - 8} more songs included when you play or save",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiTrackRow(
    track: AiTrack,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!track.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (track.isLiked) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                }
            }
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = if (track.source == AiTrackSource.LIBRARY) accent.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = if (track.source == AiTrackSource.LIBRARY) stringResource(R.string.ai_dj_source_library)
                else stringResource(R.string.ai_dj_source_online),
                style = MaterialTheme.typography.labelSmall,
                color = if (track.source == AiTrackSource.LIBRARY) accent
                else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun StatusBanner(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = accent)
    }
}

@Composable
private fun ThinkingBubble(accent: Color) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                color = accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.ai_dj_thinking),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiEngineSettingsSheet(
    settings: LocalAiSettings,
    serverStatus: LocalServerStatus,
    onDismiss: () -> Unit,
    onSave: (AiMode, String, String, Boolean, String, AiPersonality, Boolean) -> Unit,
    onTestServer: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(settings.mode) { mutableStateOf(settings.mode) }
    var serverUrl by remember(settings.localServerUrl) { mutableStateOf(settings.localServerUrl) }
    var modelName by remember(settings.localModelName) { mutableStateOf(settings.localModelName) }
    var includeOnline by remember(settings.includeOnlineResults) { mutableStateOf(settings.includeOnlineResults) }
    var djName by remember(settings.djName) { mutableStateOf(settings.djName) }
    var personality by remember(settings.personality) { mutableStateOf(settings.personality) }
    var autoMoodEq by remember(settings.autoMoodEq) { mutableStateOf(settings.autoMoodEq) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.ai_dj_settings),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Your messages stay on your phone. The built-in Mood AI works instantly offline with zero downloads, " +
                    "understands English & Hinglish, and can optionally pair with a local LLM (like Ollama or llama.cpp) on 127.0.0.1.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = djName,
                onValueChange = { djName = it.take(24) },
                label = { Text("AI DJ Name") },
                placeholder = { Text(LocalAiSettings.DEFAULT_DJ_NAME) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Personality", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AiPersonality.entries.forEach { p ->
                        FilterChip(
                            selected = personality == p,
                            onClick = { personality = p },
                            label = { Text(p.label, maxLines = 1) },
                        )
                    }
                }
                Text(personality.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Match EQ to mood", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "Automatically tune bass & equalizer when the AI suggests music.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = autoMoodEq, onCheckedChange = { autoMoodEq = it })
            }

            AiMode.entries.forEach { option ->
                val desc = when (option) {
                    AiMode.AUTO -> "Uses a local model server if it's running on this phone, otherwise uses Built-in Offline Mood AI."
                    AiMode.BUILT_IN -> "Fast, zero-download emotion & mood analyzer built right inside the app."
                    AiMode.LOCAL_LLM -> "Prioritizes your local 127.0.0.1 model server (falls back safely if stopped)."
                }
                Surface(
                    color = if (mode == option) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { mode = option },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == option, onClick = { mode = option })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Blend online search", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "Mix saved library favorites with online tracks when connected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = includeOnline, onCheckedChange = { includeOnline = it })
            }

            if (mode != AiMode.BUILT_IN) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("On-device server URL (loopback only)") },
                    placeholder = { Text(LocalAiSettings.DEFAULT_LOCAL_SERVER_URL) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model name (optional — auto-detects)") },
                    placeholder = { Text("e.g. qwen2.5:1.5b or gemma2:2b") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(onClick = { onTestServer(serverUrl) }) {
                        if (serverStatus.isChecking) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Check local server")
                    }
                    Text(
                        text = serverStatus.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (serverStatus.isReachable) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (serverStatus.availableModels.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        serverStatus.availableModels.forEach { m ->
                            FilterChip(
                                selected = modelName == m,
                                onClick = { modelName = m },
                                label = { Text(m, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onSave(mode, serverUrl, modelName, includeOnline, djName, personality, autoMoodEq) }) {
                    Text("Save")
                }
            }
        }
    }
}
