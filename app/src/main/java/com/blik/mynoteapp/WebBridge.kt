package com.blik.mynoteapp
import android.content.*
import android.os.*
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import org.json.JSONObject
import java.io.*
import java.net.*
class WebBridge(private val context: Context) {
    private val db = StateDbHelper(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    @JavascriptInterface fun getItem(key: String): String = db.getItem(key)
    @JavascriptInterface fun setItem(key: String, jsonValue: String) = db.setItem(key, jsonValue)
    @JavascriptInterface fun removeItem(key: String) = db.removeItem(key)
    @JavascriptInterface fun getAllJson(): String {
        val sb = StringBuilder("{")
        var first = true
        for ((k, v) in db.getAllRawMap()) {
            if (!first) sb.append(','); first = false
            sb.append(JSONObject.quote(k)).append(':').append(v)
        }
        return sb.append('}').toString()
    }
    @JavascriptInterface fun httpFetch(url: String, method: String, headersJson: String, body: String?): String {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method.ifEmpty { "GET" }; connectTimeout = 15000; readTimeout = 20000; doInput = true
                if (headersJson.isNotBlank()) {
                    val h = JSONObject(headersJson); val keys = h.keys()
                    while (keys.hasNext()) { val k = keys.next(); setRequestProperty(k, h.optString(k)) }
                }
                if (body != null && (requestMethod == "POST" || requestMethod == "PUT" || requestMethod == "PATCH")) {
                    doOutput = true; outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val txt = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            JSONObject().put("ok", code in 200..299).put("status", code).put("statusText", conn.responseMessage ?: "").put("body", txt).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("status", 0).put("statusText", e.message ?: "Error").put("body", "").toString()
        }
    }
    @JavascriptInterface fun saveBase64File(fileName: String, mimeType: String, base64Data: String): Boolean {
        return try {
            val clean = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "file.bin" }
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val mime = mimeType.ifBlank { "application/octet-stream" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, clean)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return false
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                FileOutputStream(File(dir, clean)).use { it.write(bytes) }
            }
            showToast("Сохранено: " + clean); true
        } catch (e: Exception) { showToast("Ошибка: " + (e.message ?: "err")); false }
    }
    @JavascriptInterface fun showToast(message: String) {
        mainHandler.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}
