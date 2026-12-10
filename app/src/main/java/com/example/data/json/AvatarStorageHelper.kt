package com.example.data.json

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AvatarStorageHelper(private val context: Context) {

    private val avatarsDir: File
        get() = File(context.filesDir, "avatars").apply {
            if (!exists()) mkdirs()
        }

    suspend fun saveAvatarFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            saveScaledJpegBytes(inputBytes)
        }.getOrNull()
    }

    suspend fun saveAvatarFromBase64(base64String: String): String? = withContext(Dispatchers.IO) {
        if (base64String.isBlank()) return@withContext null
        runCatching {
            val bytes = Base64.decode(base64String, Base64.DEFAULT)
            saveScaledJpegBytes(bytes)
        }.getOrNull()
    }

    suspend fun encodeAvatarToBase64(avatarPath: String?): String? = withContext(Dispatchers.IO) {
        if (avatarPath.isNullOrBlank()) return@withContext null
        val file = File(avatarPath)
        if (!file.exists()) return@withContext null
        runCatching {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun deleteAvatarFile(avatarPath: String?) {
        if (avatarPath.isNullOrBlank()) return
        runCatching {
            val file = File(avatarPath)
            if (file.exists() && file.parentFile?.absolutePath == avatarsDir.absolutePath) {
                file.delete()
            }
        }
    }

    private fun saveScaledJpegBytes(rawBytes: ByteArray): String? {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val maxDimension = 512
        val width = decoded.width
        val height = decoded.height
        val scaledBitmap = if (width > maxDimension || height > maxDimension) {
            val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val outFile = File(avatarsDir, "avatar_${UUID.randomUUID()}.jpg")
        val baos = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 86, baos)
        scaledBitmap.recycle()

        FileOutputStream(outFile).use { fos ->
            fos.write(baos.toByteArray())
        }
        return outFile.absolutePath
    }
}
