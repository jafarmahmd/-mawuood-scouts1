package com.example.data.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val releaseUrl: String
)

object AppUpdateChecker {
    private val repoRegex = Regex("^[a-zA-Z0-9._-]+/[a-zA-Z0-9._-]+$")

    fun isValidRepoFormat(repo: String): Boolean {
        val clean = normalizeRepo(repo)
        return clean.isEmpty() || repoRegex.matches(clean)
    }

    fun normalizeRepo(raw: String): String {
        return raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trimEnd('/')
            .removeSuffix(".git")
    }

    suspend fun checkLatestRelease(
        githubRepo: String,
        currentVersionName: String
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        val repo = normalizeRepo(githubRepo)
        if (repo.isEmpty()) return@withContext Result.success(null)
        if (!repoRegex.matches(repo)) {
            return@withContext Result.failure(
                IllegalArgumentException("صيغة مستودع GitHub غير صحيحة. استخدم: username/repo")
            )
        }

        val apiUrl = URL("https://api.github.com/repos/$repo/releases/latest")
        var connection: HttpURLConnection? = null
        try {
            connection = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MawuoodScouts-Android")
            }
            val code = connection.responseCode
            if (code == 404) {
                return@withContext Result.success(null)
            }
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("تعذّر التحقق من التحديثات من GitHub (رمز $code).")
                )
            }
            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(bodyText)
            val tag = json.optString("tag_name").trim()
            val htmlUrl = json.optString("html_url").trim()
            val notes = json.optString("body").trim()

            // Prefer direct APK asset link if present on GitHub Release, otherwise open release page
            var downloadUrl = htmlUrl
            json.optJSONArray("assets")?.let { assets ->
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://github.com/")) {
                        downloadUrl = url
                        break
                    }
                }
            }

            if (tag.isBlank() || !downloadUrl.startsWith("https://github.com/")) {
                return@withContext Result.success(null)
            }

            if (compareVersions(tag, currentVersionName) > 0) {
                Result.success(
                    AppUpdateInfo(
                        latestVersion = tag,
                        currentVersion = currentVersionName,
                        releaseNotes = formatReleaseNotes(notes),
                        releaseUrl = downloadUrl
                    )
                )
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Compares version strings like "v1.2.0" and "1.0".
     * Returns > 0 if remote > current, 0 if equal, < 0 if remote < current.
     */
    fun compareVersions(remote: String, current: String): Int {
        val rParts = remote.trim().removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.trim().removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun formatReleaseNotes(raw: String): String {
        val cleanedLines = raw
            .lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.contains("Full Changelog", ignoreCase = true) &&
                    !line.startsWith("<!--")
            }
            .map { line ->
                line.replace(Regex("^#+\\s*"), "")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .replace(Regex("^[-*]\\s+"), "• ")
                    .trim()
            }
            .filter { it.isNotEmpty() }

        return if (cleanedLines.isEmpty()) {
            "يتوفر إصدار جديد يتضمن تحسينات وإصلاحات للتطبيق."
        } else {
            cleanedLines.joinToString("\n").take(600)
        }
    }

    fun openUpdateUrl(context: Context, url: String): Boolean {
        if (!url.startsWith("https://github.com/")) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
