package com.tsouli.salat.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val htmlUrl: String
)

sealed class UpdateCheckResult {
    data object Idle : UpdateCheckResult()
    data object Checking : UpdateCheckResult()
    data class Available(val release: ReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {
    const val REPO = "AchrafTsouli/salat"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"
    private const val PREF_FILE = "updater"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    val available = MutableStateFlow<ReleaseInfo?>(null)

    fun currentVersionName(ctx: Context): String = runCatching {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        info.versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    internal fun parseSemVer(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        return cleaned.split('.').mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(0) }
    }

    internal fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val r = parseSemVer(remoteTag)
        val c = parseSemVer(currentVersion)
        val max = maxOf(r.size, c.size)
        for (i in 0 until max) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    internal fun parseReleaseJson(jsonText: String): ReleaseInfo? {
        val root = JSONObject(jsonText)
        if (root.optBoolean("draft", false)) return null
        val tag = root.optString("tag_name").trim()
        if (tag.isEmpty()) return null
        val name = root.optString("name").ifBlank { tag }
        val notes = root.optString("body").trim()
        val htmlUrl = root.optString("html_url").ifBlank { RELEASES_PAGE }
        val assets = root.optJSONArray("assets")
        var apkUrl = ""
        var apkName = "salat-$tag.apk"
        var apkSize = 0L
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val n = a.optString("name")
                val url = a.optString("browser_download_url")
                if (n.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                    apkUrl = url
                    apkName = n
                    apkSize = a.optLong("size", 0L)
                    break
                }
            }
        }
        if (apkUrl.isEmpty()) return null
        return ReleaseInfo(tag, name, notes, apkUrl, apkName, apkSize, htmlUrl)
    }

    suspend fun check(ctx: Context, force: Boolean = false): UpdateCheckResult = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(KEY_LAST_CHECK, 0L) < CHECK_INTERVAL_MS) {
            val cached = available.value
            return@withContext if (cached != null) UpdateCheckResult.Available(cached)
            else UpdateCheckResult.UpToDate(currentVersionName(ctx))
        }
        val current = currentVersionName(ctx)
        runCatching {
            val conn = (URL(LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 12000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Salat-Android/$current")
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    available.value = null
                    return@withContext UpdateCheckResult.Error("لا يوجد إصدار عام متاح حالياً على GitHub")
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("تعذر الاتصال بخادم التحديثات ($code)")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
                val release = parseReleaseJson(body)
                if (release != null && isNewerVersion(release.tag, current)) {
                    available.value = release
                    UpdateCheckResult.Available(release)
                } else {
                    available.value = null
                    UpdateCheckResult.UpToDate(current)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            UpdateCheckResult.Error("تعذر التحقق من التحديثات. تحقق من الاتصال بالإنترنت.")
        }
    }

    suspend fun downloadApk(ctx: Context, release: ReleaseInfo, onProgress: (Float) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles()?.forEach { runCatching { it.delete() } }
                val target = File(dir, "salat-update.apk")
                val tmp = File(dir, "salat-update.apk.tmp")
                val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "Salat-Android/${currentVersionName(ctx)}")
                }
                try {
                    val code = conn.responseCode
                    check(code in 200..299) { "HTTP $code" }
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
                    conn.inputStream.use { input ->
                        tmp.outputStream().use { output ->
                            val buf = ByteArray(16384)
                            var done = 0L
                            var lastEmit = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                done += read
                                if (total > 0 && (done - lastEmit >= 131072 || done >= total)) {
                                    lastEmit = done
                                    onProgress((done.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    check(tmp.length() > 1_000_000L) { "APK incomplete" }
                    if (target.exists()) target.delete()
                    check(tmp.renameTo(target))
                    onProgress(1f)
                    target
                } finally {
                    tmp.delete()
                    conn.disconnect()
                }
            }
        }

    fun installApk(ctx: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(settingsIntent) }
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", apkFile)
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(install)
        return true
    }
}
