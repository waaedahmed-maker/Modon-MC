package com.modonmc.app.data

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Pulls a pack's own `pack_icon.png` out of the archive and keeps it in the
 * app's icon cache.
 *
 * Why a cache and not the zip: the library list is a scrolling list, and opening
 * the archive to read one PNG on every row on every scroll would be wasteful.
 * The icon is extracted once, when the file is imported, and the row reads a
 * small PNG from `filesDir/icons/` afterwards.
 *
 * Why not inside the pack file: the stored `.mcpack` / `.mcaddon` / `.mcworld` is
 * never rewritten. It is handed to Minecraft byte for byte as it arrived, and it
 * is what a world export copies out, so the cached icon can never end up in
 * either. Deleting a library entry deletes its icon with it (LibraryStore.delete).
 *
 * Everything here is best effort: a pack without an icon, or one whose archive
 * cannot be read, simply has no icon and the list draws its type chip instead.
 */
object PackIcon {

    /** Big enough for a real pack icon, small enough to refuse a hostile entry. */
    private const val MAX_ICON_BYTES = 2 * 1024 * 1024

    /** The file name every Bedrock pack uses for its icon. */
    private const val ICON_NAME = "pack_icon.png"

    /**
     * Copies the shallowest `pack_icon.png` in [archive] to [target].
     *
     * A `.mcaddon` that bundles several packs has one icon per inner folder; the
     * shallowest one is the bundle's own icon, so that is the one taken. Returns
     * true only when a usable PNG was written.
     */
    fun extract(archive: File, target: File): Boolean {
        if (!archive.exists() || archive.length() <= 0L) return false
        target.parentFile?.mkdirs()

        return try {
            ZipFile(archive).use { zip ->
                val entries = zip.entries()
                var best: java.util.zip.ZipEntry? = null
                var bestDepth = Int.MAX_VALUE
                var seen = 0
                while (entries.hasMoreElements() && seen < 4000) {
                    val entry = entries.nextElement()
                    seen += 1
                    if (entry.isDirectory) continue
                    val name = entry.name.lowercase()
                    if (!name.endsWith(ICON_NAME)) continue
                    if (entry.size > MAX_ICON_BYTES) continue
                    val depth = entry.name.count { it == '/' }
                    if (depth < bestDepth) {
                        bestDepth = depth
                        best = entry
                    }
                }

                val chosen = best ?: return false
                val bytes = zip.getInputStream(chosen).use { readCapped(it) } ?: return false
                if (!looksLikePng(bytes)) return false

                val temp = File(target.parentFile, target.name + ".tmp")
                temp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.delete()
                    return false
                }
                true
            }
        } catch (e: Exception) {
            // Not a zip, truncated, or the cache directory is not writable.
            runCatching { target.delete() }
            false
        }
    }

    private fun readCapped(input: InputStream): ByteArray? {
        return try {
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read <= 0) break
            total += read
            if (total > MAX_ICON_BYTES) return null
            out.write(chunk, 0, read)
        }
        if (total <= 0) null else out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    /** The 8 byte PNG signature. A file that claims to be an icon must be one. */
    private fun looksLikePng(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        return signature.indices.all { bytes[it] == signature[it] }
    }
}
