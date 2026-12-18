package com.audiocapture.subs.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** A newer build published on the update channel. */
data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

/**
 * Reads the newest release from a public GitHub repository that holds only APKs.
 * Release tags are `v<versionCode>` and carry a `live-subs.apk` asset.
 */
class UpdateRepository(
    private val repository: String,
    private val client: OkHttpClient,
) {
    /** The latest published build, or null when none is published. Throws [IOException] on network errors. */
    suspend fun fetchLatest(): AppUpdate? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repository/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            parseRelease(response.body?.string().orEmpty())
        }
    }

    companion object {
        const val APK_ASSET_NAME = "live-subs.apk"

        /** CI titles releases "Live Subs <versionName>"; the app shows only the version. */
        private const val RELEASE_TITLE_PREFIX = "Live Subs "

        internal fun parseRelease(payload: String): AppUpdate? = try {
            val json = JSONObject(payload)
            val versionCode = parseVersionCode(json.optString("tag_name"))
            val assets = json.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0))
                .mapNotNull { assets?.optJSONObject(it) }
                .firstOrNull { it.optString("name") == APK_ASSET_NAME }
            if (versionCode == null || apk == null) {
                null
            } else {
                AppUpdate(
                    versionCode = versionCode,
                    versionName = json.optString("name").removePrefix(RELEASE_TITLE_PREFIX)
                        .ifBlank { json.optString("tag_name") },
                    notes = json.optString("body").trim(),
                    downloadUrl = apk.getString("browser_download_url"),
                    sizeBytes = apk.optLong("size"),
                )
            }
        } catch (e: JSONException) {
            null
        }

        /** "v123" → 123. */
        internal fun parseVersionCode(tag: String): Int? = tag.removePrefix("v").toIntOrNull()
    }
}
