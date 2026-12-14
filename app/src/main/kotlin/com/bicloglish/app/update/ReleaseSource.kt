package com.bicloglish.app.update

import com.bicloglish.core.update.ReleaseAsset
import com.bicloglish.core.update.ReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Reads the latest published release from the GitHub API. */
class ReleaseSource(private val repo: String) {

    class NotReachableException(message: String) : IOException(message)

    suspend fun latest(): ReleaseInfo = withContext(Dispatchers.IO) {
        val connection = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "BicLogLish-Android")
        }
        try {
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND ->
                    throw NotReachableException("Release feed not found. The GitHub repository must be public for update checks.")
                else -> throw NotReachableException("GitHub answered $code")
            }
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: String): ReleaseInfo {
        val root = JSONObject(json)
        val assets = root.optJSONArray("assets")
        return ReleaseInfo(
            tag = root.optString("tag_name"),
            notes = root.optString("body"),
            pageUrl = root.optString("html_url"),
            assets = (0 until (assets?.length() ?: 0)).map { i ->
                val asset = assets!!.getJSONObject(i)
                ReleaseAsset(asset.optString("name"), asset.optString("browser_download_url"))
            },
        )
    }
}
