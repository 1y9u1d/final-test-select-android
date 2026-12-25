package com.example.quiz.data

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
)

/** GitHub Releases 查询与 APK 下载（公开仓库，无需 Token）。 */
class GitHubReleaseClient(private val objectMapper: ObjectMapper) {

    /** 最新正式 Release；仓库还没有 Release 时返回 null（HTTP 404）。 */
    fun fetchLatestRelease(): GitHubReleaseInfo? {
        val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status !in 200..299) {
                throw IOException("GitHub Releases 返回 HTTP $status")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = try {
                objectMapper.readTree(body)
            } catch (e: Exception) {
                throw IOException("GitHub Release 响应不是有效 JSON：${e.message}", e)
            }
            val tag = root.path("tag_name").asText("").trim()
            if (tag.isEmpty()) throw IOException("GitHub Release 缺少 tag_name")

            var apkName: String? = null
            var apkUrl: String? = null
            var apkSize = 0L
            val assets = root.path("assets")
            if (assets.isArray) {
                for (asset in assets) {
                    val name = asset.path("name").asText("")
                    if (name.lowercase().endsWith(".apk")) {
                        apkName = name
                        apkUrl = asset.path("browser_download_url").asText("")
                        apkSize = asset.path("size").asLong(0L)
                        break
                    }
                }
            }
            if (apkUrl.isNullOrBlank()) apkUrl = null
            return GitHubReleaseInfo(
                tagName = tag,
                name = root.path("name").asText(tag),
                notes = root.path("body").asText(""),
                htmlUrl = root.path("html_url").asText(""),
                apkName = apkName,
                apkUrl = apkUrl,
                apkSize = apkSize,
            )
        } finally {
            connection.disconnect()
        }
    }

    /** 下载 Release APK 到 target，完成前写 .part 临时文件；进度为 0–100，未知时回调 null。 */
    fun downloadApk(url: String, target: File, onProgress: (Int?) -> Unit) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("下载更新包返回 HTTP $status")
            val total = connection.contentLengthLong
            if (total > MAX_APK_BYTES) throw IOException("更新包过大，已拒绝下载")
            val parent = target.parentFile
            if (parent == null || (!parent.exists() && !parent.mkdirs())) {
                throw IOException("无法创建更新下载目录")
            }
            val temp = File(parent, target.name + ".part")
            if (temp.exists()) temp.delete()
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) throw IOException("更新包过大，已中止下载")
                        onProgress(
                            if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 99)
                            else null
                        )
                    }
                    if (total > 0 && downloaded != total) {
                        throw IOException("更新包下载不完整：$downloaded/$total")
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("无法保存更新包")
            }
            onProgress(100)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val GITHUB_REPO = "1y9u1d/final-test-select-android"
        const val GITHUB_RELEASES_PAGE = "https://github.com/$GITHUB_REPO/releases"
        private const val USER_AGENT = "quiz-android-updater"
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
        private const val MAX_APK_BYTES = 200L * 1024 * 1024
    }
}

/** 比较 GitHub Release tag（如 v3.7.0）与本地 versionName（如 3.6.1）。 */
object AppVersionComparator {
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate)
        val b = parts(current)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun parts(value: String): List<Int> {
        val core = value.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        return core.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
