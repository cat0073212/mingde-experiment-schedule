package net.mdsy.schedule

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val notes: String,
    val sha256: String,
    val apkUrls: List<String>,
)

object UpdateChecker {
    private const val REPOSITORY = "cat0073212/mingde-experiment-schedule"
    private const val RELEASE = "android-latest"
    private const val ASSET = "latest.json"
    private const val OFFICIAL_METADATA =
        "https://github.com/$REPOSITORY/releases/download/$RELEASE/$ASSET"

    val releasePageUrl = "https://github.com/$REPOSITORY/releases"

    private val metadataUrls = listOf(
        "https://ghfast.top/$OFFICIAL_METADATA",
        "https://gh-proxy.com/$OFFICIAL_METADATA",
        OFFICIAL_METADATA,
    )

    fun check(): UpdateInfo {
        var lastError: Exception? = null
        for (url in metadataUrls) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 10000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "MingDeSchedule-Android")
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                connection.disconnect()
                val json = JSONObject(body)
                val urls = json.getJSONArray("apkUrls")
                return UpdateInfo(
                    versionCode = json.getLong("versionCode"),
                    versionName = json.getString("versionName"),
                    notes = json.optString("notes", "修复已知问题并优化使用体验"),
                    sha256 = json.optString("sha256"),
                    apkUrls = List(urls.length()) { urls.getString(it) },
                )
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("无法连接更新服务器")
    }
}
