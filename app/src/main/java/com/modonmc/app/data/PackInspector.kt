package com.modonmc.app.data

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * Reads a pack's own `manifest.json` to find out what it really contains.
 *
 * A `.mcpack` or `.mcaddon` is a zip. Its `manifest.json` declares
 * `modules[].type`, and that is the only reliable way to tell a resource pack
 * (`resources`) from a behaviour pack (`data` / `script`). The file extension
 * cannot: `.mcpack` is used for both, and a `.mcaddon` is normally a bundle of
 * a behaviour pack and a resource pack.
 *
 * Two layouts have to be handled, and packs in the wild use both:
 *  - one `manifest.json` at the root, with several modules;
 *  - a `.mcaddon` that is a zip of folders, each with its own `manifest.json`;
 *  - a `.mcaddon` that is a zip of nested `.mcpack` files.
 *
 * Everything here is best effort. A pack we cannot read is reported as
 * [PackContent.UNKNOWN] and still handed to Minecraft, because the game is the
 * only real authority on what it will accept.
 */
object PackInspector {

    data class Info(
        val content: PackContent,
        val manifestName: String?,
        /** Only for a .mcworld: the name inside levelname.txt, when present. */
        val levelName: String? = null,
        /** Files inside the archive. 0 when it could not be read. */
        val entryCount: Int = 0
    )

    private const val MAX_ENTRIES = 4000
    private const val MAX_MANIFEST_BYTES = 512 * 1024
    private const val MAX_NESTED_PACK_BYTES = 16 * 1024 * 1024
    private const val MAX_LEVELNAME_BYTES = 8 * 1024

    fun inspect(file: File, kind: PackKind): Info {
        if (kind == PackKind.WORLD) return readWorld(file)

        val moduleTypes = mutableSetOf<String>()
        var manifestName: String? = null
        var entryCount = 0

        try {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                var seen = 0
                while (entries.hasMoreElements() && seen < MAX_ENTRIES) {
                    val entry = entries.nextElement()
                    seen += 1
                    if (!entry.isDirectory) entryCount += 1
                    if (entry.isDirectory) continue
                    val name = entry.name

                    if (name.endsWith("manifest.json", ignoreCase = true)) {
                        val text = zip.getInputStream(entry).use { readText(it, MAX_MANIFEST_BYTES) }
                        if (text != null && manifestName == null) {
                            manifestName = parseManifest(text, moduleTypes)
                        }
                    } else if (isNestedPack(name)) {
                        val bytes = zip.getInputStream(entry).use { readBytes(it, MAX_NESTED_PACK_BYTES) }
                        if (bytes != null) readNestedModules(bytes, moduleTypes)
                    }
                }
            }
        } catch (e: Exception) {
            // Not a zip, truncated, or unreadable. Fall through as UNKNOWN.
        }

        return Info(classify(moduleTypes), manifestName, null, entryCount)
    }

    /**
     * A .mcworld is a zip of world files. Two things are worth reading from it:
     * how many files it holds, and the world's own name, which the game keeps in
     * `levelname.txt` next to `level.dat`.
     *
     * The file may sit at the root of the zip or inside a single top folder, so
     * both are looked for. Anything unreadable leaves the name null and the count
     * zero, and the detail screen says the archive could not be read rather than
     * inventing values.
     */
    private fun readWorld(file: File): Info {
        var entryCount = 0
        var levelName: String? = null
        var rootLevelName: String? = null

        try {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                var seen = 0
                while (entries.hasMoreElements() && seen < MAX_ENTRIES) {
                    val entry = entries.nextElement()
                    seen += 1
                    if (entry.isDirectory) continue
                    entryCount += 1

                    val lower = entry.name.lowercase()
                    if (!lower.endsWith("levelname.txt")) continue
                    val text = zip.getInputStream(entry).use { readText(it, MAX_LEVELNAME_BYTES) }
                    val name = text?.trim()?.takeIf { it.isNotEmpty() }
                    if (name == null) continue
                    // A levelname.txt at the root beats one inside a folder.
                    if (entry.name.count { it == '/' } == 0) {
                        if (rootLevelName == null) rootLevelName = name
                    } else if (levelName == null) {
                        levelName = name
                    }
                }
            }
        } catch (e: Exception) {
            // Not a zip, or unreadable. Reported as zero files and no name.
        }

        return Info(
            content = PackContent.WORLD,
            manifestName = null,
            levelName = rootLevelName ?: levelName,
            entryCount = entryCount
        )
    }

    private fun isNestedPack(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".mcpack") || lower.endsWith(".mcaddon")
    }

    /** A `.mcaddon` may contain `.mcpack` files; read one level of them. */
    private fun readNestedModules(bytes: ByteArray, into: MutableSet<String>) {
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { inner ->
                var entry = inner.nextEntry
                var seen = 0
                while (entry != null && seen < MAX_ENTRIES) {
                    seen += 1
                    if (!entry.isDirectory && entry.name.endsWith("manifest.json", ignoreCase = true)) {
                        val text = readText(inner, MAX_MANIFEST_BYTES)
                        if (text != null) parseManifest(text, into)
                    }
                    entry = inner.nextEntry
                }
            }
        } catch (e: Exception) {
            // A nested pack we cannot open adds nothing; the outer one still counts.
        }
    }

    private fun parseManifest(text: String, into: MutableSet<String>): String? {
        val json = try {
            JSONObject(text)
        } catch (e: Exception) {
            return null
        }

        json.optJSONArray("modules")?.let { modules ->
            for (index in 0 until modules.length()) {
                val type = modules.optJSONObject(index)?.optString("type").orEmpty().lowercase()
                if (type.isNotEmpty()) into += type
            }
        }

        val rawName = json.optJSONObject("header")?.optString("name").orEmpty().trim()
        return rawName.takeIf { it.isNotEmpty() && !looksLikeTranslationKey(it) }
    }

    /**
     * Most packs put a translation key such as `pack.name` in header.name and
     * resolve it from a langs file, so the key itself is useless as a label.
     */
    private fun looksLikeTranslationKey(value: String): Boolean =
        value.contains('.') &&
            value.none { it.isWhitespace() } &&
            value.all { it.isLetterOrDigit() || it == '_' || it == '.' }

    private fun classify(types: Set<String>): PackContent {
        if (types.isEmpty()) return PackContent.UNKNOWN

        val hasResources = "resources" in types
        val hasBehaviour = "data" in types || "script" in types
        val hasTemplate = "world_template" in types
        val hasSkin = "skin_pack" in types

        return when {
            hasTemplate -> PackContent.WORLD
            hasResources && hasBehaviour -> PackContent.ADDON_BUNDLE
            hasBehaviour -> PackContent.BEHAVIOR
            hasResources -> PackContent.RESOURCE
            // A skin pack is a resource pack with a different module type.
            hasSkin -> PackContent.RESOURCE
            else -> PackContent.UNKNOWN
        }
    }

    /** Reads at most [cap] bytes. Never closes the stream: callers own it. */
    private fun readText(input: InputStream, cap: Int): String? {
        val bytes = readBytes(input, cap) ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    private fun readBytes(input: InputStream, cap: Int): ByteArray? = try {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        var total = 0
        var over = false
        while (true) {
            val read = input.read(chunk)
            if (read <= 0) break
            total += read
            if (total > cap) {
                over = true
                break
            }
            buffer.write(chunk, 0, read)
        }
        if (over) null else buffer.toByteArray()
    } catch (e: Exception) {
        null
    }
}
