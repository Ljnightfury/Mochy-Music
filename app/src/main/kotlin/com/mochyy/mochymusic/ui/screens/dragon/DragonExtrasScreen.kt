package com.mochyy.mochymusic.ui.screens.dragon

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.DragonSleepFadeKey
import com.mochyy.mochymusic.constants.FlipToPauseKey
import com.mochyy.mochymusic.constants.ShakeToSkipKey
import com.mochyy.mochymusic.dragon.DragonSleepTimer
import com.mochyy.mochymusic.ui.player.AudioEffectsController
import com.mochyy.mochymusic.ui.player.EqualizerBottomSheet
import com.mochyy.mochymusic.utils.rememberPreference

@Composable
fun DragonExtrasScreen(navController: NavController) {
    val playerConnection = LocalPlayerConnection.current
    val (shakeToSkip, setShakeToSkip) = rememberPreference(ShakeToSkipKey, defaultValue = false)
    val (flipToPause, setFlipToPause) = rememberPreference(FlipToPauseKey, defaultValue = false)
    val (sleepFade, setSleepFade) = rememberPreference(DragonSleepFadeKey, defaultValue = true)
    val sleepState by DragonSleepTimer.state.collectAsState()
    val eqPreset by AudioEffectsController.activePresetName.collectAsState()
    var showEqSheet by remember { mutableStateOf(false) }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    Scaffold(containerColor = MaterialTheme.colorScheme.surface) { _ ->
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_dragon_mark),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.dragon_extras_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = stringResource(R.string.dragon_extras_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                    // Quick links
                    item(key = "shortcuts") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ShortcutTile(
                                title = "AI DJ",
                                icon = Icons.Rounded.AutoAwesome,
                                modifier = Modifier.weight(1f),
                                onClick = { navController.navigate("ai_dj") },
                            )
                            ShortcutTile(
                                title = "Journal",
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                modifier = Modifier.weight(1f),
                                onClick = { navController.navigate("ai_journal") },
                            )
                            ShortcutTile(
                                title = "Friends",
                                icon = Icons.Rounded.Group,
                                modifier = Modifier.weight(1f),
                                onClick = { navController.navigate("dragon_friends") },
                            )
                        }
                    }

                    // Go Dragon Fly — Live & App Updates
                    item(key = "dragon_updates_card") {
                        val livePack by com.mochyy.mochymusic.dragon.DragonFlyUpdater.livePack.collectAsState()
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { navController.navigate("dragon_updates") },
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_dragon_mark),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Go Dragon Fly · ${livePack.versionName}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "Instant live updates (no APK) & in-app releases",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Account Login & Cloud Restore
                    item(key = "account_restore") {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { navController.navigate("dragon_account") },
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.dragon_account_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = stringResource(R.string.dragon_account_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Equalizer & Bass Boost
                    item(key = "eq") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    runCatching {
                                        val sid = playerConnection?.player?.audioSessionId ?: 0
                                        if (sid != 0) AudioEffectsController.attachToSession(sid)
                                    }
                                    showEqSheet = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.dragon_eq_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "Preset: $eqPreset · Tap to tune bass & 5-band EQ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Motion Gestures
                    item(key = "gestures") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.dragon_gestures_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                                ToggleRow(
                                    title = stringResource(R.string.dragon_shake_skip),
                                    desc = stringResource(R.string.dragon_shake_skip_desc),
                                    checked = shakeToSkip,
                                    onCheckedChange = setShakeToSkip,
                                )
                                ToggleRow(
                                    title = stringResource(R.string.dragon_flip_pause),
                                    desc = stringResource(R.string.dragon_flip_pause_desc),
                                    checked = flipToPause,
                                    onCheckedChange = setFlipToPause,
                                )
                            }
                        }
                    }

                    // Smart Sleep Timer
                    item(key = "sleep_timer") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.dragon_sleep_timer_title),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                        if (sleepState.isActive) {
                                            val label = if (sleepState.remainingSeconds > 0) {
                                                "Stops in ${DragonSleepTimer.formatRemaining(sleepState.remainingSeconds)}"
                                            } else {
                                                "${sleepState.songsRemaining} song(s) left"
                                            }
                                            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    if (sleepState.isActive) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (sleepState.remainingSeconds > 0L) {
                                                OutlinedButton(onClick = { DragonSleepTimer.extendMinutes(5, playerConnection) }) {
                                                    Text("+5m")
                                                }
                                            }
                                            OutlinedButton(onClick = { DragonSleepTimer.cancel(playerConnection) }) {
                                                Text("Cancel")
                                            }
                                        }
                                    }
                                }

                                Text("Stop after minutes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                                        FilterChip(
                                            selected = sleepState.isActive && sleepState.modeLabel == "$mins min",
                                            onClick = { DragonSleepTimer.startMinutes(mins, sleepFade, playerConnection) },
                                            label = { Text("${mins}m") },
                                        )
                                    }
                                }

                                Text("Stop after songs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(1, 3, 5, 10).forEach { count ->
                                        FilterChip(
                                            selected = sleepState.isActive && sleepState.songsRemaining == count,
                                            onClick = { DragonSleepTimer.startSongs(count, sleepFade, playerConnection) },
                                            label = {
                                                Text(
                                                    when (count) {
                                                        1 -> "End of song"
                                                        else -> "$count songs"
                                                    },
                                                )
                                            },
                                        )
                                    }
                                }

                                ToggleRow(
                                    title = stringResource(R.string.dragon_sleep_fade),
                                    desc = stringResource(R.string.dragon_sleep_fade_desc),
                                    checked = sleepFade,
                                    onCheckedChange = setSleepFade,
                                )
                            }
                        }
                    }

                    // One-tap Mood DJ launcher
                    item(key = "quick_moods") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Instant AI Mood Mix",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "calm_peaceful" to "😌 Chill",
                                        "focus_flow" to "🎯 Focus",
                                        "energetic_pump" to "⚡ Gym",
                                        "sleep_dreamy" to "🌙 Sleep",
                                        "happy_uplift" to "☀️ Happy",
                                        "rainy_reflective" to "🌧️ Rainy",
                                    ).forEach { (moodId, label) ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { navController.navigate("ai_dj?mood=$moodId") },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Open AI DJ + version info
                    item(key = "extras_credit") {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { navController.navigate("ai_dj") },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open AI DJ")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Dragon build on Mochy Music 10.5.0 (latest upstream release)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showEqSheet) {
        EqualizerBottomSheet(onDismiss = { showEqSheet = false })
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
