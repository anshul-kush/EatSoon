package com.eatsoon.app.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.eatsoon.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class GitHubRelease(
    @SerialName("tag_name")
    val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url")
    val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
data class GitHubAsset(
    val name: String,
    val size: Long = 0L,
    @SerialName("browser_download_url")
    val downloadUrl: String
)

data class UpdateInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val apkDownloadUrl: String,
    val isNewer: Boolean
)

class AppUpdater(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/anshul-kush/EatSoon/releases/latest"
    }

    suspend fun checkLatestRelease(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openWithRedirects(LATEST_RELEASE_URL, accept = "application/vnd.github+json")
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub returned HTTP $code")
                }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val release = json.decodeFromString<GitHubRelease>(text)
                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?: error("No APK asset attached to release ${release.tagName}")

                UpdateInfo(
                    tagName = release.tagName,
                    title = release.name.ifBlank { "PantryPing ${release.tagName}" },
                    releaseNotes = release.body,
                    releaseUrl = release.htmlUrl,
                    apkName = apkAsset.name,
                    apkSizeBytes = apkAsset.size,
                    apkDownloadUrl = apkAsset.downloadUrl,
                    isNewer = VersionComparator.isNewer(release.tagName, BuildConfig.VERSION_NAME)
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadApk(
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Remove stale APKs before downloading
            updatesDir.listFiles()?.forEach { it.delete() }
            val safeName = info.apkName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(updatesDir, safeName)

            val conn = openWithRedirects(info.apkDownloadUrl, accept = "application/octet-stream")
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Download failed (HTTP $code)")
                }
                val totalBytes = if (conn.contentLengthLong > 0) conn.contentLengthLong else info.apkSizeBytes
                var downloaded = 0L

                try {
                    conn.inputStream.use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0) {
                                    onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                } catch (e: Throwable) {
                    target.delete()
                    throw e
                }
                onProgress(1f)
                target
            } finally {
                conn.disconnect()
            }
        }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallPermissionIntent(): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchInstaller(apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun openWithRedirects(initialUrl: String, accept: String): HttpURLConnection {
        var url = initialUrl
        var redirects = 0
        while (redirects < 6) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "PantryPing-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location") ?: error("Redirect missing Location header")
                conn.disconnect()
                url = location
                redirects++
            } else {
                return conn
            }
        }
        error("Too many redirects while contacting GitHub")
    }
}
