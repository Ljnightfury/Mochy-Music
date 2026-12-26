package com.mochyy.mochymusic.dragon

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.ui.player.AudioEffectsController
import com.mochyy.mochymusic.ui.player.EqPresetProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class LivePromptItem(
    val emoji: String,
    val label: String,
    val prompt: String,
)

@Immutable
data class DragonLivePack(
    val versionName: String = BuildConfig.VERSION_NAME,
    val contentRevision: Int = 0,
    val headline: String = "Go Dragon Fly · ${BuildConfig.VERSION_NAME}",
    val releaseNotes: List<String> = emptyList(),
    val extraPrompts: List<LivePromptItem> = emptyList(),
    val extraEqPresets: List<EqPresetProfile> = emptyList(),
    val appliedAt: Long = 0L,
)

@Immutable
data class DragonReleaseInfo(
    val tagName: String,
    val versionLabel: String,
    val body: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = 0L,
    val htmlUrl: String,
    val isCiBuildFallback: Boolean = false,
)

@Immutable
data class DragonUpdateCheckResult(
    val remotePack: DragonLivePack? = null,
    val releaseInfo: DragonReleaseInfo? = null,
    val hasNewLivePack: Boolean = false,
    val hasNewApkRelease: Boolean = false,
    val error: String? = null,
)

/**
 * Go Dragon Fly updater:
 * 1) Instant live updates (no APK reinstall!) for AI prompts, EQ presets & release notes
 *    fetched from the repo's public dragon_update.json.
 * 2) In-app APK update checker & downloader for full GitHub Releases of Ljnightfury/Mochy-Music
 *    (with graceful fallback to the latest successful CI build page).
 */
object DragonFlyUpdater {
    const val REPO_OWNER = "Ljnightfury"
    const val REPO_NAME = "Mochy-Music"
    private const val LIVE_MANIFEST_URL = "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/dragon_update.json"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val LATEST_CI_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/actions/runs?branch=main&status=success&per_page=1"
    private const val CACHE_FILE = "dragon/dragon_live_pack.json"

    private val _livePack = MutableStateFlow(DragonLivePack())
    val livePack: StateFlow<DragonLivePack> = _livePack.asStateFlow()

    @Volatile
    private var loadedFromDisk = false

    fun loadCached(context: Context) {
        if (loadedFromDisk) return
        loadedFromDisk = true
        runCatching {
            val f = File(context.filesDir, CACHE_FILE)
            if (!f.exists()) return
            val json = JSONObject(f.readText(Charsets.UTF_8))
            val pack = parseLivePack(json).copy(appliedAt = json.optLong("appliedAt", 0L))
            _livePack.value = pack
            if (pack.extraEqPresets.isNotEmpty()) {
                AudioEffectsController.mergeLivePresets(pack.extraEqPresets)
            }
        }
    }

    suspend fun checkForUpdates(context: Context): DragonUpdateCheckResult = withContext(Dispatchers.IO) {
        loadCached(context)
        val currentRev = _livePack.value.contentRevision
        var remotePack: DragonLivePack? = null
        var releaseInfo: DragonReleaseInfo? = null
        var lastError: String? = null

        runCatching {
            val raw = httpGet(LIVE_MANIFEST_URL)
            remotePack = parseLivePack(JSONObject(raw))
        }.onFailure { lastError = it.message }

        runCatching {
            val raw = httpGet(LATEST_RELEASE_API)
            val json = JSONObject(raw)
            val tag = json.optString("tag_name").trim()
            if (tag.isNotBlank()) {
                val assets = json.optJSONArray("assets") ?: JSONArray()
                var apkUrl: String? = null
                var apkSize = 0L
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name").lowercase()
                    if (name.endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkSize = a.optLong("size", 0L)
                        break
                    }
                }
                releaseInfo = DragonReleaseInfo(
                    tagName = tag,
                    versionLabel = tag.removePrefix("v").removePrefix("mochy-").removePrefix("dragon-"),
                    body = json.optString("body").trim(),
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    htmlUrl = json.optString("html_url").ifBlank { "https://github.com/$REPO_OWNER/$REPO_NAME/releases" },
                )
            }
        }

        if (releaseInfo == null) {
            runCatching {
                val raw = httpGet(LATEST_CI_API)
                val runs = JSONObject(raw).optJSONArray("workflow_runs")
                val first = runs?.optJSONObject(0)
                if (first != null) {
                    val sha = first.optString("head_sha").take(8)
                    val title = first.optString("display_title").ifBlank { "Latest Dragon build" }
                    val url = first.optString("html_url").ifBlank { "https://github.com/$REPO_OWNER/$REPO_NAME/actions" }
                    releaseInfo = DragonReleaseInfo(
                        tagName = sha,
                        versionLabel = "${BuildConfig.VERSION_NAME} ($sha)",
                        body = title,
                        apkDownloadUrl = null,
                        htmlUrl = url,
                        isCiBuildFallback = true,
                    )
                }
            }
        }

        val hasNewLive = remotePack != null && (remotePack!!.contentRevision > currentRev)
        val hasNewApk = releaseInfo != null && !releaseInfo!!.isCiBuildFallback &&
            releaseInfo!!.apkDownloadUrl != null &&
            !BuildConfig.VERSION_NAME.contains(releaseInfo!!.versionLabel, ignoreCase = true)

        DragonUpdateCheckResult(
            remotePack = remotePack,
            releaseInfo = releaseInfo,
            hasNewLivePack = hasNewLive,
            hasNewApkRelease = hasNewApk,
            error = if (remotePack == null && releaseInfo == null) (lastError ?: "Could not reach GitHub") else null,
        )
    }

    suspend fun applyLivePack(context: Context, pack: DragonLivePack): Result<DragonLivePack> = withContext(Dispatchers.IO) {
        runCatching {
            val saved = pack.copy(appliedAt = System.currentTimeMillis())
            val out = File(context.filesDir, CACHE_FILE).apply { parentFile?.mkdirs() }
            val json = serializeLivePack(saved)
            out.writeText(json.toString(), Charsets.UTF_8)
            _livePack.value = saved
            if (saved.extraEqPresets.isNotEmpty()) {
                AudioEffectsController.mergeLivePresets(saved.extraEqPresets)
            }
            saved
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "dragon-update.apk")
            val tmp = File(dir, "dragon-update.apk.part")
            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("Download failed (HTTP $code)")
                val total = conn.contentLengthLong.coerceAtLeast(1L)
                var received = 0L
                conn.inputStream.use { inp ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = inp.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            received += read
                            onProgress((received.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                if (tmp.length() < 100_000L) {
                    tmp.delete()
                    error("Downloaded file is too small to be a valid APK")
                }
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                target
            } finally {
                conn.disconnect()
            }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            error("Allow 'Install unknown apps' for Dragon, then tap Install again")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun parseLivePack(json: JSONObject): DragonLivePack {
        val versionName = json.optString("versionName").ifBlank { BuildConfig.VERSION_NAME }
        val notesArr = json.optJSONArray("releaseNotes") ?: JSONArray()
        val notes = buildList {
            for (i in 0 until notesArr.length()) {
                val n = notesArr.optString(i).trim()
                if (n.isNotBlank()) add(n)
            }
        }
        val promptsArr = json.optJSONArray("extraPrompts") ?: JSONArray()
        val prompts = buildList {
            for (i in 0 until promptsArr.length()) {
                val po = promptsArr.optJSONObject(i) ?: continue
                val label = po.optString("label").trim()
                val prompt = po.optString("prompt").trim()
                if (label.isNotBlank() && prompt.isNotBlank()) {
                    add(LivePromptItem(po.optString("emoji", "✨"), label, prompt))
                }
            }
        }
        val eqArr = json.optJSONArray("extraEqPresets") ?: JSONArray()
        val eqPresets = buildList {
            for (i in 0 until eqArr.length()) {
                val eo = eqArr.optJSONObject(i) ?: continue
                val id = eo.optString("id").trim()
                val label = eo.optString("label").trim()
                val bandsArr = eo.optJSONArray("bands") ?: continue
                if (id.isBlank() || label.isBlank() || bandsArr.length() < 5) continue
                val bands = ShortArray(5) { idx -> bandsArr.optInt(idx, 0).toShort() }
                add(
                    EqPresetProfile(
                        id = id,
                        label = label,
                        bassStrength = eo.optInt("bass", 0).toShort(),
                        bandLevels = bands,
                        surroundStrength = eo.optInt("surround", 0).toShort(),
                    ),
                )
            }
        }
        return DragonLivePack(
            versionName = versionName,
            contentRevision = json.optInt("contentRevision", 0),
            headline = json.optString("headline").ifBlank { "Go Dragon Fly · $versionName" },
            releaseNotes = notes,
            extraPrompts = prompts,
            extraEqPresets = eqPresets,
        )
    }

    private fun serializeLivePack(pack: DragonLivePack): JSONObject = JSONObject().apply {
        put("versionName", pack.versionName)
        put("contentRevision", pack.contentRevision)
        put("headline", pack.headline)
        put("appliedAt", pack.appliedAt)
        put("releaseNotes", JSONArray(pack.releaseNotes))
        put(
            "extraPrompts",
            JSONArray().apply {
                pack.extraPrompts.forEach { p ->
                    put(JSONObject().put("emoji", p.emoji).put("label", p.label).put("prompt", p.prompt))
                }
            },
        )
        put(
            "extraEqPresets",
            JSONArray().apply {
                pack.extraEqPresets.forEach { e ->
                    put(
                        JSONObject()
                            .put("id", e.id)
                            .put("label", e.label)
                            .put("bass", e.bassStrength.toInt())
                            .put("surround", e.surroundStrength.toInt())
                            .put("bands", JSONArray(e.bandLevels.map { it.toInt() })),
                    )
                }
            },
        )
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json, application/json")
            setRequestProperty("User-Agent", "DragonMusic/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("GitHub returned HTTP $code")
            body
        } finally {
            conn.disconnect()
        }
    }
}
