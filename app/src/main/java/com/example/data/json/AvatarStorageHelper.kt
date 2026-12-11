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

    private fun subDir(name: String): File = File(context.filesDir, name).apply {
        if (!exists()) mkdirs()
    }

    suspend fun saveAvatarFromUri(uri: Uri): String? =
        saveImageFromUri(uri, folder = "avatars", maxDim = 768)

    suspend fun saveUserAvatarFromUri(uri: Uri): String? =
        saveImageFromUri(uri, folder = "user_avatars", maxDim = 512)

    suspend fun saveWallpaperFromUri(uri: Uri): String? =
        saveImageFromUri(uri, folder = "wallpapers", maxDim = 2048)

    suspend fun saveAvatarFromBase64(base64String: String): String? =
        saveImageFromBase64(base64String, folder = "avatars", maxDim = 768)

    suspend fun saveGeneratedPortraitBase64(base64String: String): String? =
        saveImageFromBase64(base64String, folder = "avatars", maxDim = 1024)

    suspend fun saveGachaCardImageBase64(base64String: String): String? =
        saveImageFromBase64(base64String, folder = "gacha_cards", maxDim = 1024)

    suspend fun saveGachaPoolCardFromUri(uri: Uri): String? =
        saveImageFromUri(uri, folder = "gacha_pool", maxDim = 1024)

    suspend fun saveGachaPoolCardBase64(base64String: String): String? =
        saveImageFromBase64(base64String, folder = "gacha_pool", maxDim = 1024)

    suspend fun saveChatImageFromUri(uri: Uri): String? =
        saveImageFromUri(uri, folder = "chat_images", maxDim = 1024)

    suspend fun saveChatImageBase64(base64String: String): String? =
        saveImageFromBase64(base64String, folder = "chat_images", maxDim = 1024)

    fun createChatVideoFile(): File =
        File(subDir("chat_videos"), "chat_videos_${UUID.randomUUID()}.mp4")

    suspend fun copyPoolCardToUnlockedCollection(sourcePath: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(sourcePath)
                if (!src.exists()) return@withContext null
                val outFile = File(subDir("gacha_cards"), "gacha_cards_${UUID.randomUUID()}.jpg")
                src.copyTo(outFile, overwrite = true)
                outFile.absolutePath
            }.getOrNull()
        }

    private suspend fun saveImageFromUri(uri: Uri, folder: String, maxDim: Int): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                saveScaledJpegBytes(inputBytes, folder = folder, maxDimension = maxDim)
            }.getOrNull()
        }

    private suspend fun saveImageFromBase64(
        base64String: String,
        folder: String,
        maxDim: Int
    ): String? = withContext(Dispatchers.IO) {
        if (base64String.isBlank()) return@withContext null
        runCatching {
            val bytes = Base64.decode(base64String, Base64.DEFAULT)
            saveScaledJpegBytes(bytes, folder = folder, maxDimension = maxDim)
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

    fun deleteManagedFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            val parentName = file.parentFile?.name
            if (
                file.exists() &&
                parentName in setOf(
                    "avatars",
                    "user_avatars",
                    "wallpapers",
                    "gacha_cards",
                    "gacha_pool",
                    "chat_images",
                    "chat_videos"
                )
            ) {
                file.delete()
            }
        }
    }

    fun deleteAvatarFile(avatarPath: String?) = deleteManagedFile(avatarPath)

    private fun saveScaledJpegBytes(
        rawBytes: ByteArray,
        folder: String,
        maxDimension: Int
    ): String? {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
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

        val outFile = File(subDir(folder), "${folder}_${UUID.randomUUID()}.jpg")
        val baos = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
        scaledBitmap.recycle()

        FileOutputStream(outFile).use { fos ->
            fos.write(baos.toByteArray())
        }
        return outFile.absolutePath
    }
}
