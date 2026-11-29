package com.example.keyboxstudio.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class KeyboxRepository(private val context: Context) {

    private val activeKeyboxFile: File
        get() = File(context.filesDir, "active_keybox.xml")

    fun hasSavedKeybox(): Boolean = activeKeyboxFile.exists() && activeKeyboxFile.length() > 0

    fun getSavedKeyboxFile(): File? = activeKeyboxFile.takeIf { hasSavedKeybox() }

    suspend fun importFromUri(uri: Uri): File = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Gagal membaca file keybox dari penyimpanan.")
        activeKeyboxFile.writeBytes(bytes)
        activeKeyboxFile
    }

    suspend fun downloadAndSaveFromUrl(urlString: String): File = withContext(Dispatchers.IO) {
        val cleanUrl = urlString.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "URL harus diawali http:// atau https://"
        }
        val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            requestMethod = "GET"
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Server merespons HTTP ${conn.responseCode}")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            val preview = String(bytes.take(300).toByteArray())
            require(preview.contains("AndroidAttestation") || preview.contains("Keybox")) {
                "File yang diunduh bukan format keybox.xml yang valid."
            }
            activeKeyboxFile.writeBytes(bytes)
            activeKeyboxFile
        } finally {
            conn.disconnect()
        }
    }
}
