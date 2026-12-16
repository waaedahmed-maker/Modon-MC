package com.modonmc.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

enum class ExportError {
    /** The app's own copy of the world is gone; nothing to copy out. */
    SOURCE_MISSING,

    /** Android 8 or 9 without the storage permission the write needs. */
    PERMISSION,

    /** The write itself failed. */
    FAILED
}

sealed class ExportResult {
    /** [location] is what the user sees, such as "Downloads/MyWorld.mcworld". */
    data class Saved(val location: String) : ExportResult()
    data class Failed(val error: ExportError) : ExportResult()
}

/**
 * Copies a world out of the app and into the phone's Downloads folder, so it can
 * be moved off the device (a USB cable, a file manager, a cloud app).
 *
 * This is the one write the app makes outside its own storage, and it goes to
 * the public Downloads collection, not to the game's folder, which Android 11+
 * blocks every app from reading or writing. A world copied out this way has to
 * be imported into the game by the user (or by importing the file back into this
 * app and opening it), exactly like any other `.mcworld`.
 *
 * Two routes, because the platform changed:
 *  - Android 10 (API 29) and later: MediaStore. No permission needed, the entry
 *    is written as pending and published when complete, and a name clash is
 *    resolved by the platform.
 *  - Android 8 and 9 (API 26-28): the public Downloads directory directly, which
 *    needs WRITE_EXTERNAL_STORAGE. The caller checks and requests it first; this
 *    reports [ExportError.PERMISSION] when it is still missing.
 */
object WorldExporter {

    /** The MIME type these files are filed under; nothing claims .mcworld. */
    private const val MIME = "application/octet-stream"

    fun export(context: Context, source: File, displayName: String): ExportResult {
        if (!source.exists() || source.length() <= 0L) return ExportResult.Failed(ExportError.SOURCE_MISSING)
        val name = safeName(displayName)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportViaMediaStore(context, source, name)
        } else {
            exportLegacy(source, name)
        }
    }

    private fun exportViaMediaStore(context: Context, source: File, name: String): ExportResult {
        val resolver = context.contentResolver
        val pending = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = try {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, pending)
        } catch (e: Exception) {
            null
        } ?: return ExportResult.Failed(ExportError.FAILED)

        try {
            val out = resolver.openOutputStream(uri) ?: run {
                resolver.delete(uri, null, null)
                return ExportResult.Failed(ExportError.FAILED)
            }
            out.use { sink -> source.inputStream().use { it.copyTo(sink) } }
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            return ExportResult.Failed(ExportError.FAILED)
        }

        val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        try {
            resolver.update(uri, publish, null, null)
        } catch (e: Exception) {
            return ExportResult.Failed(ExportError.FAILED)
        }

        return ExportResult.Saved(Environment.DIRECTORY_DOWNLOADS + "/" + name)
    }

    private fun exportLegacy(source: File, name: String): ExportResult {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists() && !dir.mkdirs()) return ExportResult.Failed(ExportError.FAILED)
        if (!dir.canWrite()) return ExportResult.Failed(ExportError.PERMISSION)

        val target = uniqueFile(dir, name)
        return try {
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            ExportResult.Saved(Environment.DIRECTORY_DOWNLOADS + "/" + target.name)
        } catch (e: SecurityException) {
            ExportResult.Failed(ExportError.PERMISSION)
        } catch (e: Exception) {
            runCatching { target.delete() }
            ExportResult.Failed(ExportError.FAILED)
        }
    }

    /** Keeps the extension, drops anything that could escape Downloads. */
    private fun safeName(raw: String): String {
        val base = raw.substringBeforeLast('.').ifBlank { "world" }
        val cleaned = base.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.') ch else '_'
        }.joinToString("")
        val trimmed = cleaned.take(60).ifBlank { "world" }
        return if (trimmed.endsWith(".mcworld")) trimmed else "$trimmed.mcworld"
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.')
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base-$index.$ext")
            index += 1
        }
        return candidate
    }
}
