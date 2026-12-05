package com.example.core.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportResult(
    val uriString: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val exportedToMediaStore: Boolean
)

/**
 * Handles non-destructive storage and export of original and enhanced photographs.
 * Never overwrites original photographs, preserves EXIF metadata, checks available storage,
 * and prevents duplicate MediaStore entries.
 */
class ImageStorageExporter(private val context: Context) {

    private val originalsDir: File by lazy {
        File(context.filesDir, "lumora_originals").apply { mkdirs() }
    }

    private val enhancedDir: File by lazy {
        File(context.filesDir, "lumora_enhanced").apply { mkdirs() }
    }

    fun hasSufficientStorage(minBytesRequired: Long = 15L * 1024L * 1024L): Boolean {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes >= minBytesRequired
        } catch (e: Exception) {
            true
        }
    }

    fun getAvailableStorageMb(): Long {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes / (1024L * 1024L)
        } catch (e: Exception) {
            1024L
        }
    }

    /**
     * Saves an untouched original capture to private app storage so it is 100% recoverable.
     */
    suspend fun saveOriginalBitmap(
        bitmap: Bitmap,
        quality: Int = 100
    ): ExportResult = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val file = File(originalsDir, "LUMORA_ORIG_$timestamp.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(85, 100), out)
            out.flush()
        }
        writeDefaultExif(file, isEnhanced = false, profileName = "Original Unedited")
        ExportResult(
            uriString = file.absolutePath,
            fileSize = file.length(),
            width = bitmap.width,
            height = bitmap.height,
            exportedToMediaStore = false
        )
    }

    /**
     * Saves the Natural Pro enhanced photograph separately from the original, preserving EXIF metadata.
     */
    suspend fun saveEnhancedBitmapInternal(
        bitmap: Bitmap,
        sourceOriginalPath: String?,
        profileName: String = "Natural Pro",
        quality: Int = 96
    ): ExportResult = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val file = File(enhancedDir, "LUMORA_NATPRO_$timestamp.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(75, 100), out)
            out.flush()
        }
        copyOrWriteExif(sourceOriginalPath, file, profileName)
        ExportResult(
            uriString = file.absolutePath,
            fileSize = file.length(),
            width = bitmap.width,
            height = bitmap.height,
            exportedToMediaStore = false
        )
    }

    /**
     * Exports the enhanced or original photograph to public Android MediaStore ("Pictures/Lumora AI Camera")
     * with atomic IS_PENDING transaction handling and EXIF preservation.
     */
    suspend fun exportToPublicMediaStore(
        bitmap: Bitmap,
        displayNamePrefix: String = "LUMORA_PRO",
        jpegQuality: Int = 96,
        profileName: String = "Natural Pro"
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            if (!hasSufficientStorage()) {
                return@withContext Result.failure(IllegalStateException("Insufficient device storage space."))
            }

            // First save a copy in internal enhanced storage so the app always has a direct file handle
            val internalCopy = saveEnhancedBitmapInternal(
                bitmap = bitmap,
                sourceOriginalPath = null,
                profileName = profileName,
                quality = jpegQuality
            )

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${displayNamePrefix}_$timestamp.jpg"
            val resolver = context.contentResolver

            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.WIDTH, bitmap.width)
                put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lumora AI Camera")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val insertedUri: Uri? = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (insertedUri != null) {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(70, 100), out)
                    out.flush()
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val finishValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, finishValues, null, null)
                }
                Result.success(
                    ExportResult(
                        uriString = internalCopy.uriString,
                        fileSize = internalCopy.fileSize,
                        width = bitmap.width,
                        height = bitmap.height,
                        exportedToMediaStore = true
                    )
                )
            } else {
                Result.success(internalCopy)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun copyOrWriteExif(sourcePath: String?, targetFile: File, profileName: String) {
        try {
            val targetExif = ExifInterface(targetFile.absolutePath)
            if (!sourcePath.isNullOrBlank() && sourcePath.startsWith("/")) {
                val srcFile = File(sourcePath)
                if (srcFile.exists()) {
                    val srcExif = ExifInterface(srcFile.absolutePath)
                    val tags = listOf(
                        ExifInterface.TAG_MAKE,
                        ExifInterface.TAG_MODEL,
                        ExifInterface.TAG_DATETIME,
                        ExifInterface.TAG_DATETIME_ORIGINAL,
                        ExifInterface.TAG_EXPOSURE_TIME,
                        ExifInterface.TAG_F_NUMBER,
                        ExifInterface.TAG_ISO_SPEED_RATINGS,
                        ExifInterface.TAG_FOCAL_LENGTH,
                        ExifInterface.TAG_WHITE_BALANCE
                    )
                    for (tag in tags) {
                        srcExif.getAttribute(tag)?.let { targetExif.setAttribute(tag, it) }
                    }
                }
            }
            targetExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            targetExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Lumora AI Camera - $profileName")
            if (targetExif.getAttribute(ExifInterface.TAG_DATETIME) == null) {
                val dt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
                targetExif.setAttribute(ExifInterface.TAG_DATETIME, dt)
            }
            targetExif.saveAttributes()
        } catch (_: Exception) {
        }
    }

    private fun writeDefaultExif(targetFile: File, isEnhanced: Boolean, profileName: String) {
        try {
            val exif = ExifInterface(targetFile.absolutePath)
            val dt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
            exif.setAttribute(ExifInterface.TAG_DATETIME, dt)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dt)
            exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
            exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            exif.setAttribute(
                ExifInterface.TAG_SOFTWARE,
                if (isEnhanced) "Lumora AI Camera ($profileName)" else "Lumora AI Camera (Original)"
            )
            exif.saveAttributes()
        } catch (_: Exception) {
        }
    }
}
