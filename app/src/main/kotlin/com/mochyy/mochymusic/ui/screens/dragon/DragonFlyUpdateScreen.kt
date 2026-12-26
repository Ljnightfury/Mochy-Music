package com.mochyy.mochymusic.ui.screens.dragon

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.dragon.DragonFlyUpdater
import com.mochyy.mochymusic.dragon.DragonLivePack
import com.mochyy.mochymusic.dragon.DragonReleaseInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val FlyGold = Color(0xFFE5A96C)
private val FlyEmber = Color(0xFFFF7A3D)
private val FlySkyTop = Color(0xFF1D1316)
private val FlySkyBottom = Color(0xFF0E0C10)

@Composable
fun DragonFlyUpdateScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appliedPack by DragonFlyUpdater.livePack.collectAsState()

    var isChecking by remember { mutableStateOf(false) }
    var isApplyingLive by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    var remotePack by remember { mutableStateOf<DragonLivePack?>(null) }
    var releaseInfo by remember { mutableStateOf<DragonReleaseInfo?>(null) }
    var hasNewLive by remember { mutableStateOf(false) }
    var hasNewApk by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    fun runCheck() {
        scope.launch {
            isChecking = true
            isError = false
            statusBanner = null
            val res = DragonFlyUpdater.checkForUpdates(context)
            remotePack = res.remotePack
            releaseInfo = res.releaseInfo
            hasNewLive = res.hasNewLivePack
            hasNewApk = res.hasNewApkRelease
            if (res.error != null) {
                isError = true
                statusBanner = res.error
            } else if (res.hasNewLivePack || res.hasNewApkRelease) {
                val targetName = res.releaseInfo?.versionLabel ?: res.remotePack?.versionName ?: BuildConfig.VERSION_NAME
                statusBanner = "Update ready: Go Dragon Fly · $targetName"
            } else {
                statusBanner = "You're flying on the latest version!"
            }
            isChecking = false
        }
    }

    LaunchedEffect(Unit) {
        DragonFlyUpdater.loadCached(context)
        runCheck()
    }

    val isUpdatingNow = isChecking || isApplyingLive || isDownloading
    val shownVersion = releaseInfo?.versionLabel
        ?: remotePack?.versionName
        ?: appliedPack.versionName.ifBlank { BuildConfig.VERSION_NAME }
    val headlineText = "Go Dragon Fly · $shownVersion"

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val accent = MaterialTheme.colorScheme.primary

    Scaffold(containerColor = MaterialTheme.colorScheme.surface) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            FlyEmber.copy(alpha = 0.16f),
                            FlyGold.copy(alpha = 0.04f),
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
                // Classic Top Bar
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
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dragon Updates",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Text(
                            text = "Installed: ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { if (!isUpdatingNow) runCheck() },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Check again", modifier = Modifier.size(20.dp))
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = bottomInset + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Hero Flying Dragon Animation Stage
                    item(key = "hero_stage") {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    Brush.linearGradient(listOf(FlyGold.copy(alpha = 0.55f), FlyEmber.copy(alpha = 0.35f))),
                                    RoundedCornerShape(28.dp),
                                )
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.verticalGradient(listOf(FlySkyTop, FlySkyBottom)),
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                FlyingDragonCanvas(
                                    isActiveFlight = isUpdatingNow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(142.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = headlineText,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = Color(0xFFFFF5E9),
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        isDownloading -> "Flying down your update… ${(downloadProgress * 100).toInt()}%"
                                        isApplyingLive -> "Soaring in new AI moods & EQ presets…"
                                        isChecking -> "Scanning the skies for updates…"
                                        hasNewLive || hasNewApk -> "A fresh update is ready to launch"
                                        else -> "Ready for takeoff · All synced"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FlyGold.copy(alpha = 0.9f),
                                    textAlign = TextAlign.Center,
                                )
                                if (isUpdatingNow) {
                                    Spacer(Modifier.height(14.dp))
                                    if (isDownloading) {
                                        LinearProgressIndicator(
                                            progress = { downloadProgress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = FlyEmber,
                                            trackColor = Color.White.copy(alpha = 0.14f),
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = FlyEmber,
                                            trackColor = Color.White.copy(alpha = 0.14f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Status message
                    statusBanner?.let { msg ->
                        item(key = "status") {
                            Surface(
                                color = if (isError) MaterialTheme.colorScheme.errorContainer
                                else accent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (!isError) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    // Instant Live Update Card (NO APK reinstall needed!)
                    item(key = "live_pack") {
                        val pack = remotePack ?: appliedPack
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, FlyGold.copy(alpha = 0.28f), RoundedCornerShape(22.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(FlyEmber.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FlyEmber, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Instant Live Update (No APK)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = "Rev ${pack.contentRevision} · ${pack.extraPrompts.size} AI prompts · ${pack.extraEqPresets.size} EQ presets",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (pack.releaseNotes.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        pack.releaseNotes.forEach { note ->
                                            Text(
                                                text = "• $note",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }

                                if (appliedPack.appliedAt > 0L) {
                                    Text(
                                        text = "Last live update applied: ${dateFmt.format(Date(appliedPack.appliedAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                    )
                                }

                                Button(
                                    onClick = {
                                        val toApply = remotePack ?: return@Button
                                        scope.launch {
                                            isApplyingLive = true
                                            // Keep flying animation visible briefly so it feels crisp & celebratory
                                            delay(1200L)
                                            DragonFlyUpdater.applyLivePack(context, toApply)
                                                .onSuccess {
                                                    hasNewLive = false
                                                    isError = false
                                                    statusBanner = "Go Dragon Fly · ${it.versionName} applied live! New AI prompts & EQ presets are ready."
                                                }
                                                .onFailure {
                                                    isError = true
                                                    statusBanner = it.message ?: "Could not apply live update"
                                                }
                                            isApplyingLive = false
                                        }
                                    },
                                    enabled = !isUpdatingNow && remotePack != null,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (hasNewLive) "Apply Go Dragon Fly · ${pack.versionName}"
                                        else "Re-apply Live Pack (No APK needed)",
                                    )
                                }
                            }
                        }
                    }

                    // Full App Update Card (GitHub Release APK download + installer)
                    item(key = "full_apk") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f), RoundedCornerShape(22.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Full App Update",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = releaseInfo?.let {
                                                if (it.isCiBuildFallback) "Latest build: ${it.versionLabel}"
                                                else "Release: Go Dragon Fly · ${it.versionLabel}"
                                            } ?: "Checks Ljnightfury/Mochy-Music on GitHub",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                releaseInfo?.body?.takeIf { it.isNotBlank() }?.let { body ->
                                    Text(
                                        text = body.take(260),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                val apkUrl = releaseInfo?.apkDownloadUrl
                                if (downloadedApk != null) {
                                    Button(
                                        onClick = {
                                            DragonFlyUpdater.launchInstaller(context, downloadedApk!!)
                                                .onFailure {
                                                    Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
                                                }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Install Go Dragon Fly · ${releaseInfo?.versionLabel ?: shownVersion}")
                                    }
                                } else if (!apkUrl.isNullOrBlank()) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isDownloading = true
                                                downloadProgress = 0f
                                                isError = false
                                                DragonFlyUpdater.downloadApk(context, apkUrl) { p ->
                                                    downloadProgress = p
                                                }.onSuccess { file ->
                                                    downloadedApk = file
                                                    statusBanner = "Download finished! Tap Install to update."
                                                    DragonFlyUpdater.launchInstaller(context, file)
                                                        .onFailure {
                                                            Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
                                                        }
                                                }.onFailure { err ->
                                                    isError = true
                                                    statusBanner = err.message ?: "Download failed"
                                                }
                                                isDownloading = false
                                            }
                                        },
                                        enabled = !isUpdatingNow,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Download & Update Inside App")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            val url = releaseInfo?.htmlUrl
                                                ?: "https://github.com/${DragonFlyUpdater.REPO_OWNER}/${DragonFlyUpdater.REPO_NAME}/actions"
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Open Latest Build on GitHub")
                                    }
                                }

                                Text(
                                    text = "Why Android sometimes asks to tap Update: small tweaks (AI moods, prompts, EQ presets) apply right inside Dragon with zero APK. " +
                                        "Major app-code updates download here and open Android's Update screen for security.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth 60/120fps pure-Compose animated flying dragon with flapping curved wings,
 * glowing gold eye, trailing tail ribbon, and streaming ember stardust.
 */
@Composable
private fun FlyingDragonCanvas(
    isActiveFlight: Boolean,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "dragonFlight")
    val wingPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActiveFlight) 680 else 1450, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wingFlap",
    )
    val bob by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActiveFlight) 900 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dragonBob",
    )
    val trailOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActiveFlight) 900 else 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "emberTrail",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.54f
        val cy = h * 0.50f + bob * (if (isActiveFlight) 10f else 5f)
        val flap = sin(wingPhase)

        // Soft glowing moon/aura behind dragon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    FlyEmber.copy(alpha = if (isActiveFlight) 0.42f else 0.24f),
                    FlyGold.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = h * 0.62f,
            ),
            radius = h * 0.62f,
            center = Offset(cx, cy),
        )

        // Streaming wind & ember trail particles behind dragon
        val particleCount = if (isActiveFlight) 14 else 7
        for (i in 0 until particleCount) {
            val t = ((trailOffset + i / particleCount.toFloat()) % 1f)
            val px = cx - 20f - t * (w * 0.52f)
            val py = cy + sin((t * 6f + i).toDouble()).toFloat() * (14f + (i % 3) * 8f)
            val alpha = (1f - t) * (if (isActiveFlight) 0.85f else 0.45f)
            val radius = (1f - t) * (if (i % 3 == 0) 4.5f else 2.8f) + 1f
            drawCircle(
                color = if (i % 2 == 0) FlyGold.copy(alpha = alpha) else FlyEmber.copy(alpha = alpha),
                radius = radius,
                center = Offset(px, py),
            )
        }

        // Flowing wind streak lines during active update
        if (isActiveFlight) {
            for (s in 0 until 4) {
                val t = ((trailOffset + s * 0.25f) % 1f)
                val sx = w * (1f - t)
                val sy = h * (0.2f + s * 0.2f)
                drawLine(
                    color = FlyGold.copy(alpha = (1f - t) * 0.35f),
                    start = Offset(sx, sy),
                    end = Offset((sx - 54f).coerceAtLeast(0f), sy),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
            }
        }

        val scale = (h / 130f).coerceIn(0.85f, 1.35f)

        // Back wing (darker ember)
        val backWingLift = -flap * 28f * scale
        val backWing = Path().apply {
            moveTo(cx - 4f * scale, cy - 2f * scale)
            quadraticTo(cx - 24f * scale, cy - 34f * scale + backWingLift, cx - 58f * scale, cy - 28f * scale + backWingLift * 1.15f)
            quadraticTo(cx - 38f * scale, cy - 10f * scale + backWingLift * 0.4f, cx - 18f * scale, cy + 4f * scale)
            close()
        }
        drawPath(backWing, color = Color(0xFFB84A24))

        // Sweeping ribbon tail
        val tailWave = sin(wingPhase - 1.2f) * 14f * scale
        val tail = Path().apply {
            moveTo(cx - 22f * scale, cy + 3f * scale)
            quadraticTo(cx - 56f * scale, cy + 16f * scale + tailWave, cx - 88f * scale, cy + 2f * scale - tailWave * 0.6f)
        }
        drawPath(
            tail,
            brush = Brush.horizontalGradient(listOf(Color.Transparent, FlyEmber, FlyGold)),
            style = Stroke(width = 6f * scale, cap = StrokeCap.Round),
        )

        // Sleek dragon body & arched neck
        val body = Path().apply {
            moveTo(cx + 42f * scale, cy - 6f * scale) // snout
            quadraticTo(cx + 26f * scale, cy - 18f * scale, cx + 10f * scale, cy - 8f * scale) // crown/neck
            quadraticTo(cx - 10f * scale, cy - 6f * scale, cx - 28f * scale, cy + 4f * scale) // spine
            quadraticTo(cx - 6f * scale, cy + 16f * scale, cx + 18f * scale, cy + 8f * scale) // chest
            quadraticTo(cx + 30f * scale, cy + 4f * scale, cx + 42f * scale, cy - 6f * scale) // jaw
            close()
        }
        drawPath(
            body,
            brush = Brush.linearGradient(
                colors = listOf(FlyGold, FlyEmber, Color(0xFFCC4A20)),
                start = Offset(cx + 40f * scale, cy - 14f * scale),
                end = Offset(cx - 28f * scale, cy + 16f * scale),
            ),
        )

        // Swept back horns
        val horns = Path().apply {
            moveTo(cx + 24f * scale, cy - 12f * scale)
            lineTo(cx + 12f * scale, cy - 26f * scale)
            lineTo(cx + 18f * scale, cy - 10f * scale)
            close()
        }
        drawPath(horns, color = FlyGold)

        // Front main wing (bright ember-to-gold gradient)
        val frontWingLift = flap * 34f * scale
        val frontWing = Path().apply {
            moveTo(cx + 4f * scale, cy - 1f * scale)
            quadraticTo(cx - 10f * scale, cy - 38f * scale - frontWingLift, cx - 50f * scale, cy - 42f * scale - frontWingLift * 1.15f)
            quadraticTo(cx - 42f * scale, cy - 18f * scale - frontWingLift * 0.55f, cx - 56f * scale, cy - 8f * scale - frontWingLift * 0.4f)
            quadraticTo(cx - 32f * scale, cy + 2f * scale, cx - 12f * scale, cy + 6f * scale)
            close()
        }
        drawPath(
            frontWing,
            brush = Brush.linearGradient(
                colors = listOf(FlyGold, FlyEmber, Color(0xFFD84E24)),
                start = Offset(cx - 4f * scale, cy),
                end = Offset(cx - 52f * scale, cy - 38f * scale - frontWingLift),
            ),
        )

        // Glowing golden eye
        drawCircle(
            color = Color(0xFFFFF4D2),
            radius = 2.6f * scale,
            center = Offset(cx + 27f * scale, cy - 6f * scale),
        )
    }
}
