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

/** 根据真实下载地址显示线路名称，避免仅按列表顺序误标。 */
fun updateSourceLabel(url: String): String = when {
    url.contains("ghfast.top", ignoreCase = true) -> "ghfast 备用线路"
    url.contains("gh-proxy.com", ignoreCase = true) -> "gh-proxy 备用线路"
    else -> "GitHub 官方线路"
}

object UpdateChecker {
    private const val REPOSITORY = "cat0073212/mingde-experiment-schedule"
    private const val RELEASE = "android-latest"
    private const val ASSET = "latest.json"
    private const val OFFICIAL_METADATA =
        "https://github.com/$REPOSITORY/releases/download/$RELEASE/$ASSET"

    val releasePageUrl = "https://github.com/$REPOSITORY/releases"

    // 2026-12-04 实测官方最快；加速线路作为备用，避免默认落在较慢线路上。
    private val metadataUrls = listOf(
        OFFICIAL_METADATA,
        "https://ghfast.top/$OFFICIAL_METADATA",
        "https://gh-proxy.com/$OFFICIAL_METADATA",
    )

    fun check(): UpdateInfo {
        var lastError: Exception? = null
        for (url in metadataUrls) {
            var connection: HttpURLConnection? = null
            try {
                // 防止代理长期缓存 latest.json，导致旧版本误判“已是最新”。
                val freshUrl = "$url?update=${System.currentTimeMillis()}"
                connection = (URL(freshUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 8000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "MingDeSchedule-Android")
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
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
            } finally {
                connection?.disconnect()
            }
        }
        throw lastError ?: IllegalStateException("无法连接更新服务器")
    }
}
