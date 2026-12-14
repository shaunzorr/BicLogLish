package com.bicloglish.app.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/** Downloads release APKs into the app cache (cache/updates/), which the FileProvider exposes to the installer. */
class ApkDownloader(private val context: Context) {

    private val dir: File get() = File(context.cacheDir, "updates").apply { mkdirs() }

    suspend fun download(url: String, versionCode: Int, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { it.delete() } // only ever keep the newest download
        val target = File(dir, "BicLogLish-$versionCode.apk")
        val partial = File(dir, "${target.name}.part")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "BicLogLish-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download failed (${connection.responseCode})")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
            if (!partial.renameTo(target)) throw IOException("Couldn't save the download")
            target
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }
}
