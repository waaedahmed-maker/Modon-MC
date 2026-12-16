package com.modonmc.app.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

enum class ImportError {
    WRONG_TYPE,
    COPY_FAILED,

    /** The pasted text is not an http or https link. */
    NOT_A_LINK,

    /** The link answered with a web page, not a pack file. */
    HTML_PAGE,

    /** The download is bigger than [LinkDownloader.MAX_BYTES]. */
    TOO_LARGE,

    /** The network failed, the server refused, or the redirect chain ran away. */
    DOWNLOAD_FAILED,

    /** The user cancelled the download. */
    CANCELLED
}

sealed class HandoffResult {
    object Launched : HandoffResult()

    /** Minecraft is not installed, so there is nothing to hand the pack to. */
    object NotInstalled : HandoffResult()

    /** Minecraft is installed but did not accept this URI. */
    object NoHandler : HandoffResult()

    /** The copy in the library is gone. */
    object FileMissing : HandoffResult()

    data class Failed(val reason: String?) : HandoffResult()
}

sealed class ImportOutcome {
    data class Success(val item: PackItem) : ImportOutcome()
    data class Failure(val error: ImportError) : ImportOutcome()
}

/**
 * Copies a picked document into the app's own files directory and hands it to
 * Minecraft.
 *
 * Why the copy: Android 11+ blocks direct access to the game's folder, so the
 * only supported route is an ACTION_VIEW intent with a content:// URI. That URI
 * must end in the real filename with its extension (for example
 * content://com.modonmc.app.fileprovider/packs/desert.mcaddon) or Minecraft
 * will not recognise the pack. A MediaStore URI does not carry the name that
 * way, which is why this app keeps its own copy and serves it with FileProvider.
 *
 * Minecraft's own ACTION_VIEW filter matches on that path suffix
 * (.*\.mcpack, .*\.mcaddon, .*\.mcworld) and takes any MIME type, so the
 * extension in the URI path is what makes the handoff resolve at all.
 */
object PackImporter {

    const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"

    /** Minecraft's filter accepts any type; this one keeps other apps out. */
    private const val HANDOFF_MIME = "application/octet-stream"

    /**
     * Copies the picked document into app storage and records it in the
     * library. The handoff to Minecraft is deliberately NOT done here: it has
     * to run on the UI thread with a real Activity, so the caller does it once
     * this returns.
     */
    fun import(context: Context, uri: Uri, store: LibraryStore): ImportOutcome {
        val originalName = firstSupportedName(context, uri)
            ?: return ImportOutcome.Failure(ImportError.WRONG_TYPE)
        val kind = PackKind.fromFileName(originalName)
            ?: return ImportOutcome.Failure(ImportError.WRONG_TYPE)

        val target = try {
            val dir = store.packsDir()
            val safeName = sanitizeFileName(originalName, kind)
            uniqueFile(dir, safeName)
        } catch (e: Exception) {
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        }

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return ImportOutcome.Failure(ImportError.COPY_FAILED)
            input.use { source ->
                target.outputStream().use { sink -> source.copyTo(sink) }
            }
        } catch (e: Exception) {
            runCatching { target.delete() }
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        }

        if (target.length() <= 0L) {
            runCatching { target.delete() }
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        }

        return record(target, originalName, kind, store)
    }

    /**
     * Reads the pack's own manifest so the library shows what the file really
     * is, not what its extension guessed, then writes the row.
     */
    private fun record(
        target: File,
        originalName: String,
        kind: PackKind,
        store: LibraryStore
    ): ImportOutcome {
        val info = PackInspector.inspect(target, kind)
        val id = UUID.randomUUID().toString()

        // One unzip at import time, not on every scroll: the icon lands in the
        // app's cache and the row reads it from there. A pack with no icon, or
        // an archive that cannot be read, simply has none.
        val icon = File(store.iconsDir(), id + ".png")
        val hasIcon = PackIcon.extract(target, icon)

        val item = PackItem(
            id = id,
            displayName = info.manifestName
                ?: originalName.substringBeforeLast('.').ifBlank { originalName },
            fileName = target.name,
            kind = kind,
            sizeBytes = target.length(),
            importedAt = System.currentTimeMillis(),
            content = info.content,
            levelName = info.levelName,
            entryCount = info.entryCount,
            hasIcon = hasIcon
        )
        store.add(item)

        return ImportOutcome.Success(item)
    }

    /**
     * Finishes a download: the temp file is moved into the library under a
     * sanitised name that keeps the real extension, inspected, and recorded.
     *
     * This is the same landing place as a picked file, so the handoff to
     * Minecraft is the identical FileProvider route and nothing downstream has
     * to know where the bytes came from.
     */
    fun importDownloaded(
        context: Context,
        tempFile: File,
        downloadedName: String,
        store: LibraryStore
    ): ImportOutcome {
        val kind = PackKind.fromFileName(downloadedName)
            ?: return ImportOutcome.Failure(ImportError.WRONG_TYPE).also {
                runCatching { tempFile.delete() }
            }

        val target = try {
            val dir = store.packsDir()
            uniqueFile(dir, sanitizeFileName(downloadedName, kind))
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        }

        try {
            tempFile.inputStream().use { source ->
                target.outputStream().use { sink -> source.copyTo(sink) }
            }
        } catch (e: Exception) {
            runCatching { target.delete() }
            runCatching { tempFile.delete() }
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        } finally {
            runCatching { tempFile.delete() }
        }

        if (target.length() <= 0L) {
            runCatching { target.delete() }
            return ImportOutcome.Failure(ImportError.COPY_FAILED)
        }

        return record(target, downloadedName, kind, store)
    }

    /** Re-sends an existing library entry to Minecraft. */
    fun openFromLibrary(activity: Activity, store: LibraryStore, item: PackItem): HandoffResult {
        val file = store.fileFor(item)
        if (!file.exists()) return HandoffResult.FileMissing
        val result = handToMinecraft(activity, file)
        if (result is HandoffResult.Launched) store.markDelivered(item.id)
        return result
    }

    /**
     * Hands one file to Minecraft.
     *
     * Must be called on the UI thread with an Activity: an application context
     * cannot start an activity without FLAG_ACTIVITY_NEW_TASK, and the
     * resulting AndroidRuntimeException used to be swallowed by a bare catch,
     * which is why the first build did nothing at all when a pack was imported.
     */
    fun handToMinecraft(activity: Activity, file: File): HandoffResult {
        if (!file.exists() || file.length() <= 0L) return HandoffResult.FileMissing

        val uri: Uri = try {
            FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", file)
        } catch (e: Exception) {
            return HandoffResult.Failed("fileprovider:" + e.javaClass.simpleName)
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, HANDOFF_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // Harmless on an Activity and required if this is ever reached with
            // a non-Activity context, which is exactly what broke before.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // Some OEM pickers only honour the clip data grant.
            clipData = ClipData.newRawUri(file.name, uri)
        }

        val minecraftInstalled = isMinecraftInstalled(activity)

        if (minecraftInstalled) {
            // Grant explicitly as well as via the flag: some OEM builds drop the
            // flag grant when the target is named directly.
            runCatching {
                activity.grantUriPermission(
                    MINECRAFT_PACKAGE,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            // Address Minecraft directly instead of showing a chooser. Several
            // apps claim application/octet-stream, and a resolver in front of
            // the game is the wrong thing to show for "open in Minecraft".
            try {
                activity.startActivity(Intent(intent).setPackage(MINECRAFT_PACKAGE))
                return HandoffResult.Launched
            } catch (e: ActivityNotFoundException) {
                // Minecraft is installed but did not claim this URI; fall through
                // to the unrestricted intent so the user still gets somewhere.
            } catch (e: SecurityException) {
                return HandoffResult.Failed("grant:" + e.javaClass.simpleName)
            } catch (e: Exception) {
                return HandoffResult.Failed(e.javaClass.simpleName)
            }
        }

        return try {
            activity.startActivity(intent)
            HandoffResult.Launched
        } catch (e: ActivityNotFoundException) {
            if (minecraftInstalled) HandoffResult.NoHandler else HandoffResult.NotInstalled
        } catch (e: Exception) {
            HandoffResult.Failed(e.javaClass.simpleName)
        }
    }

    fun isMinecraftInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(MINECRAFT_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Prefers a name with a supported extension: the provider name, then the URI path. */
    private fun firstSupportedName(context: Context, uri: Uri): String? {
        val candidates = listOfNotNull(queryDisplayName(context, uri), uri.lastPathSegment)
        return candidates.firstOrNull { PackKind.fromFileName(it) != null } ?: candidates.firstOrNull()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
    } catch (e: Exception) {
        null
    }

    /**
     * Keeps the real filename (and therefore the extension) but strips anything
     * that could escape the app's packs directory. The extension is preserved
     * because Minecraft matches on it.
     */
    private fun sanitizeFileName(originalName: String, kind: PackKind): String {
        val base = originalName.substringBeforeLast('.').ifBlank { "pack" }
        val cleaned = base.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.') ch else '_'
        }.joinToString("")
        val trimmed = cleaned.take(60).ifBlank { "pack" }
        return trimmed + "." + PackKind.extensionFor(kind)
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.')
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base-$index.$ext")
            index += 1
        }
        return candidate
    }
}
