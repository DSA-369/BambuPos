package com.bambufoodtruck.pos.core

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageHelper {

    private const val IMAGES_FOLDER = "bambu_images"

    fun getImagesDir(context: Context): File {
        val imagesDir = File(context.filesDir, IMAGES_FOLDER)
        if (!imagesDir.exists()) {
            imagesDir.mkdirs()
        }
        return imagesDir
    }

    fun copyUriToInternalStorage(context: Context, sourceUri: Uri, prefix: String = "img"): String? {
        return try {
            val imagesDir = getImagesDir(context)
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

    fun resolveInternalImageFile(context: Context, uriString: String?): File? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) return null
        return try {
            val candidatePath = when {
                uriString.startsWith("file://") -> Uri.parse(uriString).path
                uriString.startsWith("/") -> uriString
                else -> null
            } ?: return null

            val imagesDirCanonical = getImagesDir(context).canonicalPath
            val candidate = File(candidatePath)
            val candidateCanonical = candidate.canonicalPath
            if (candidateCanonical.startsWith(imagesDirCanonical + File.separator)) {
                candidate
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun deleteLocalImageIfInternal(context: Context, uriString: String?): Boolean {
        val file = resolveInternalImageFile(context, uriString) ?: return false
        return try {
            file.exists() && file.delete()
        } catch (_: Exception) {
            false
        }
    }

    fun cleanupUnreferencedImages(context: Context, keepFileNames: Set<String>) {
        try {
            val imagesDir = getImagesDir(context)
            imagesDir.listFiles()?.forEach { file ->
                if (file.isFile && !keepFileNames.contains(file.name)) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun clearAllSavedImages(context: Context) {
        try {
            val imagesDir = File(context.filesDir, IMAGES_FOLDER)
            if (imagesDir.exists()) {
                imagesDir.deleteRecursively()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}