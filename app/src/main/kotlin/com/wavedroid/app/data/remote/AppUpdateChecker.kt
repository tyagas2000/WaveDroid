package com.wavedroid.app.data.remote

import com.wavedroid.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val isUpdateAvailable: Boolean,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long?
)

@Singleton
class AppUpdateChecker @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): Result<AppUpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(LATEST_RELEASE_API_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "WaveDroid/$currentVersion")
                    .build()

                val body = okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("GitHub API HTTP ${response.code}")
                    }
                    response.body?.string().orEmpty()
                }
                parseReleaseJson(body, currentVersion, json)
            }
        }

    companion object {
        const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/tyagas2000/WaveDroid/releases/latest"
        const val RELEASES_PAGE_URL = "https://github.com/tyagas2000/WaveDroid/releases"

        fun parseReleaseJson(
            body: String,
            currentVersion: String,
            json: Json = Json { ignoreUnknownKeys = true }
        ): AppUpdateInfo {
            val obj = json.parseToJsonElement(body).jsonObject
            val rawTag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().ifBlank { currentVersion }
            val latestClean = rawTag.trim().removePrefix("v").removePrefix("V")
            val releaseNotes = obj["body"]?.jsonPrimitive?.content.orEmpty().trim()
            val releaseUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty().ifBlank { RELEASES_PAGE_URL }

            val assets = obj["assets"] as? JsonArray
            val apkAsset = assets
                ?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
                ?.firstOrNull { asset ->
                    asset["name"]?.jsonPrimitive?.content.orEmpty().endsWith(".apk", ignoreCase = true)
                }

            val apkUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content
            val apkSize = apkAsset?.get("size")?.jsonPrimitive?.longOrNull

            return AppUpdateInfo(
                currentVersion = currentVersion.trim().removePrefix("v").removePrefix("V"),
                latestVersion = latestClean,
                isUpdateAvailable = isNewerVersion(rawTag, currentVersion),
                releaseNotes = releaseNotes,
                releaseUrl = releaseUrl,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize
            )
        }

        fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
            val latest = parseSemverParts(latestTag)
            val current = parseSemverParts(currentVersion)
            val maxLen = maxOf(latest.size, current.size)
            for (i in 0 until maxLen) {
                val l = latest.getOrElse(i) { 0 }
                val c = current.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }

        fun parseSemverParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (cleaned.isBlank()) return emptyList()
            return cleaned.split('.').map { part ->
                part.filter { it.isDigit() }.toIntOrNull() ?: 0
            }
        }
    }
}
