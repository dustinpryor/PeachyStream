package com.peachystream.iptv.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(
        val info: AppUpdateInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFilePath: String) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

enum class InstallLaunchResult {
    LAUNCHED_INSTALLER,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FILE_MISSING,
    FAILED
}

class AppUpdateManager(
    private val okHttpClient: OkHttpClient,
    private val githubOwner: String = DEFAULT_GITHUB_OWNER,
    private val githubRepo: String = DEFAULT_GITHUB_REPO
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Checks GitHub Releases (`releases/latest`) and returns [AppUpdateInfo] if a newer
     * semantic version with an `.apk` asset is available, or `null` if already up to date.
     */
    suspend fun checkForUpdate(currentVersion: String): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = "https://api.github.com/repos/$githubOwner/$githubRepo/releases/latest"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PeachyStream/$currentVersion")
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@runCatching null
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub API returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                parseLatestRelease(body, currentVersion)
            }
        }
    }

    internal fun parseLatestRelease(jsonBody: String, currentVersion: String): AppUpdateInfo? {
        if (jsonBody.isBlank()) return null
        val root = json.parseToJsonElement(jsonBody).jsonObject
        val isDraft = root["draft"].asStringOrEmpty().equals("true", ignoreCase = true)
        val isPrerelease = root["prerelease"].asStringOrEmpty().equals("true", ignoreCase = true)
        if (isDraft || isPrerelease) return null

        val tagName = root["tag_name"].asStringOrEmpty().trim()
        if (tagName.isBlank()) return null

        val normalizedLatest = normalizeVersion(tagName)
        if (!isNewerVersion(normalizedLatest, currentVersion)) {
            return null
        }

        val assets = root["assets"] as? JsonArray ?: return null
        var apkName = ""
        var apkUrl = ""
        var apkSize = 0L

        for (elem in assets) {
            val asset = elem as? JsonObject ?: continue
            val name = asset["name"].asStringOrEmpty()
            val url = asset["browser_download_url"].asStringOrEmpty()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                apkName = name
                apkUrl = url
                apkSize = asset["size"].asStringOrEmpty().toLongOrNull() ?: 0L
                break
            }
        }
        if (apkUrl.isBlank()) return null

        val releaseTitle = root["name"].asStringOrEmpty().ifBlank { "PeachyStream $tagName" }
        val releaseNotes = root["body"].asStringOrEmpty().trim()
        val releasePageUrl = root["html_url"].asStringOrEmpty()
            .ifBlank { "https://github.com/$githubOwner/$githubRepo/releases/tag/$tagName" }

        return AppUpdateInfo(
            latestVersion = normalizedLatest,
            tagName = tagName,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            apkName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            releasePageUrl = releasePageUrl
        )
    }

    /**
     * Streams the release APK into `cacheDir/updates/` while reporting progress in O(1) RAM.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Remove older cached APKs before downloading
            updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val safeName = info.apkName
                .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                .ifBlank { "PeachyStream-${info.tagName}.apk" }
            val destFile = File(updatesDir, safeName)

            val req = Request.Builder()
                .url(info.apkDownloadUrl)
                .header("User-Agent", "PeachyStream-Updater/1.0")
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("APK download failed with HTTP ${resp.code}")
                }
                val body = resp.body ?: throw IllegalStateException("Empty APK download response")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                val pct = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(pct, downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!destFile.exists() || destFile.length() < 100_000L) {
                destFile.delete()
                throw IllegalStateException("Downloaded APK appears incomplete")
            }
            destFile
        }
    }

    /**
     * Launches the Android system package installer for [apkFile], or directs the user to enable
     * "Install unknown apps" for PeachyStream on Android 8+ when permission hasn't been granted yet.
     */
    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.FILE_MISSING
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(permIntent)
                InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
            }.getOrDefault(InstallLaunchResult.FAILED)
        }

        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED_INSTALLER
        }.getOrDefault(InstallLaunchResult.FAILED)
    }

    private fun JsonElement?.asStringOrEmpty(): String {
        return (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()
    }

    companion object {
        const val DEFAULT_GITHUB_OWNER = "dustinpryor"
        const val DEFAULT_GITHUB_REPO = "PeachyStream"

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
                .trim()
        }

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            val remoteParts = normalizeVersion(remoteVersion)
                .split(".")
                .mapNotNull { it.toIntOrNull() }
            val currentParts = normalizeVersion(currentVersion)
                .split(".")
                .mapNotNull { it.toIntOrNull() }

            if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }
    }
}
