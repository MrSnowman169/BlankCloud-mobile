package com.mrsnowman.blankcloud.net

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.mrsnowman.blankcloud.BuildConfig
import com.mrsnowman.blankcloud.data.JSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File

/**
 * Updates: the app asks GitHub for the latest release; when it is newer than this build,
 * the settings show an "Update" button that downloads the APK and hands it to the system installer.
 */
object Update {
    private const val API = "https://api.github.com/repos/MrSnowman169/BlankCloud-mobile/releases/latest"
    private const val ASSET = "BlankCloud-mobile.apk"

    /** This build's version; a debug build can pretend to be an older one. */
    var current: String = BuildConfig.VERSION_NAME

    var latest by mutableStateOf("")          // "" = nothing newer
        private set
    var progress by mutableFloatStateOf(-1f)  // -1 idle · 0…1 downloading
        private set
    private var url = ""

    private fun parts(v: String) = v.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }

    fun newer(a: String, b: String): Boolean {
        val x = parts(a); val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }
            if (p != q) return p > q
        }
        return false
    }

    /** Returns the newer version, or "" when this build is the latest (or GitHub did not answer). */
    suspend fun check(): String = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(API).header("Accept", "application/vnd.github+json").build()
            val body = Sources.http.newCall(req).execute().use { r -> if (r.isSuccessful) r.body?.string().orEmpty() else "" }
            val o = JSON.parseToJsonElement(body).jsonObject
            val tag = o["tag_name"]?.jsonPrimitive?.content.orEmpty().removePrefix("v")
            val apk = o["assets"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content == ASSET }
                ?.get("browser_download_url")?.jsonPrimitive?.content.orEmpty()
            if (tag.isNotEmpty() && apk.startsWith("https://") && newer(tag, current)) { url = apk; latest = tag } else latest = ""
        } catch (e: Exception) { /* offline: ask again at the next start */ }
        latest
    }

    /** Downloads the APK and opens the system installer. False when the download failed. */
    suspend fun install(ctx: Context): Boolean {
        if (url.isEmpty() || progress >= 0f) return false
        progress = 0f
        val file = withContext(Dispatchers.IO) {
            try {
                val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val out = File(dir, ASSET)
                Sources.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) return@withContext null
                    val b = r.body ?: return@withContext null
                    val total = b.contentLength()
                    var got = 0L
                    b.byteStream().use { input ->
                        out.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                o.write(buf, 0, n)
                                got += n
                                if (total > 0) progress = (got.toFloat() / total).coerceIn(0f, 1f)
                            }
                        }
                    }
                }
                out.takeIf { it.length() > 100_000 }
            } catch (e: Exception) { null }
        }
        progress = -1f
        if (file == null) return false
        return try {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".update", file)
            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) { false }
    }
}
