package com.halstar.practice.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class UpdateRelease(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
)

object UpdateChecker {
    const val LATEST_RELEASE_URL = "https://api.github.com/repos/AuraStar2022/practice-app/releases/latest"

    fun fetchLatestRelease(): UpdateRelease {
        val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = TimeUnit.SECONDS.toMillis(15).toInt()
        connection.readTimeout = TimeUnit.SECONDS.toMillis(20).toInt()
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "hspractice-updater")
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                throw IllegalStateException("检查更新失败（HTTP $code）")
            }
            return parseRelease(response)
        } finally {
            connection.disconnect()
        }
    }

    fun parseRelease(json: String): UpdateRelease {
        val obj = JSONObject(json)
        val tag = obj.optString("tag_name").trim()
        if (tag.isEmpty()) throw IllegalStateException("更新信息缺少版本号")
        val assets = obj.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                val isApk = name.endsWith(".apk", ignoreCase = true) ||
                    asset.optString("content_type") == "application/vnd.android.package-archive"
                if (isApk) {
                    val url = asset.optString("browser_download_url").trim()
                    if (url.isNotEmpty()) {
                        apkUrl = url
                        break
                    }
                }
            }
        }
        return UpdateRelease(
            tagName = tag,
            name = obj.optString("name").trim().ifBlank { tag },
            notes = obj.optString("body").trim(),
            htmlUrl = obj.optString("html_url").trim(),
            apkUrl = apkUrl,
        )
    }

    /** Returns true when [latest] is a newer semantic version than [current]. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        val coreSize = maxOf(a.core.size, b.core.size)
        for (index in 0 until coreSize) {
            val av = a.core.getOrElse(index) { 0 }
            val bv = b.core.getOrElse(index) { 0 }
            if (av != bv) return av > bv
        }
        if (a.pre.isEmpty() && b.pre.isEmpty()) return false
        if (a.pre.isEmpty()) return true
        if (b.pre.isEmpty()) return false
        val preSize = maxOf(a.pre.size, b.pre.size)
        for (index in 0 until preSize) {
            if (index >= a.pre.size) return false
            if (index >= b.pre.size) return true
            val ai = a.pre[index]
            val bi = b.pre[index]
            val an = ai.toIntOrNull()
            val bn = bi.toIntOrNull()
            when {
                an != null && bn != null -> if (an != bn) return an > bn
                an != null -> return false
                bn != null -> return true
                else -> {
                    val cmp = ai.compareTo(bi, ignoreCase = true)
                    if (cmp != 0) return cmp > 0
                }
            }
        }
        return false
    }

    private data class ParsedVersion(val core: List<Int>, val pre: List<String>)

    private fun parseVersion(raw: String): ParsedVersion {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        val dash = clean.indexOf('-')
        val corePart = if (dash >= 0) clean.substring(0, dash) else clean
        val prePart = if (dash >= 0) clean.substring(dash + 1) else ""
        val core = corePart.split('.').map { part -> part.toIntOrNull() ?: 0 }
        val pre = if (prePart.isBlank()) emptyList() else prePart.split('.')
        return ParsedVersion(core, pre)
    }
}
