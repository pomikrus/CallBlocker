package com.example.callblocker

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val version: String, val apkUrl: String)

object AppUpdater {
    private const val GITHUB_USER = "pomikrus"
    private const val GITHUB_REPO = "CallBlocker"

    fun getCurrentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    } catch (e: Exception) { "1.0" }

    suspend fun checkUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val apiHost = "api." + "github.com"
            val url = URL("https://$apiHost/repos/$GITHUB_USER/$GITHUB_REPO/releases/latest")

            val conn = (url.openConnection() as HttpURLConnection).apply {
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                connectTimeout = 5000
                readTimeout = 5000
            }
            when (conn.responseCode) {
                200 -> {
                    val json = JSONObject(conn.inputStream.bufferedReader().readText())
                    val tag = json.getString("tag_name").removePrefix("v")
                    val assets = json.getJSONArray("assets")
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.getString("name").endsWith(".apk")) {
                            return@withContext Result.success(ReleaseInfo(tag, asset.getString("browser_download_url")))
                        }
                    }
                    Result.success(null)
                }
                404 -> Result.failure(Exception("Релизы на GitHub пока не опубликованы"))
                else -> Result.failure(Exception("Ошибка сервера: ${conn.responseCode}"))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Нет подключения к GitHub"))
        }
    }

    suspend fun downloadAndInstall(context: Context, apkUrl: String, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        try {
            val conn = URL(apkUrl).openConnection() as HttpURLConnection
            conn.connect()
            val fileLength = conn.contentLength
            val apkFile = File(context.externalCacheDir, "update.apk").apply { if (exists()) delete() }

            conn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    var count: Int
                    while (input.read(buffer).also { count = it } != -1) {
                        total += count
                        output.write(buffer, 0, count)
                        if (fileLength > 0) withContext(Dispatchers.Main) { onProgress(total.toFloat() / fileLength) }
                    }
                }
            }
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                }
                context.startActivity(intent)
            }
        } catch (e: Exception) { e.printStackTrace() }
    }
}
