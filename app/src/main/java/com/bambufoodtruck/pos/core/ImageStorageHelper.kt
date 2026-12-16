package com.bambufoodtruck.pos.core

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageHelper {

    fun copyUriToInternalStorage(context: Context, sourceUri: Uri, prefix: String = "img"): String? {
        return try {
            val imagesDir = File(context.filesDir, "bambu_images")
            if (!imagesDir.exists()) {
                imagesDir.mkdirs()
            }
            val destFile = File(imagesDir, "${prefix}_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            Uri.fromFile(destFile).toString()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun clearAllSavedImages(context: Context) {
        try {
            val imagesDir = File(context.filesDir, "bambu_images")
            if (imagesDir.exists()) {
                imagesDir.deleteRecursively()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}