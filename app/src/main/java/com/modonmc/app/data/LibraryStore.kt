package com.modonmc.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Tiny JSON-file backed store. No database: the library is a list of a few
 * dozen entries and a plain file in app storage is enough for this version.
 */
class LibraryStore(private val context: Context) {

    private val libraryFile: File
        get() = File(context.filesDir, "library.json")

    private val queueFile: File
        get() = File(context.filesDir, "handoff-queue.json")

    fun packsDir(): File {
        val dir = File(context.filesDir, "packs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Where extracted pack icons live. One small PNG per row, named after the
     * row's id, so the list never has to open the archive to draw a thumbnail.
     */
    fun iconsDir(): File {
        val dir = File(context.filesDir, "icons")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun iconFileFor(item: PackItem): File = File(iconsDir(), item.id + ".png")

    /**
     * Ids imported in a batch that Minecraft has not been given yet, oldest
     * first.
     *
     * Minecraft takes one file per ACTION_VIEW intent, so a multi-file import
     * sends the first file and leaves the rest here. The queue is a plain JSON
     * array in app storage so it survives a restart: the waiting files are
     * still waiting after the app is closed.
     */
    fun queuedIds(): List<String> = try {
        val file = queueFile
        if (!file.exists()) {
            emptyList()
        } else {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotEmpty() }
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun writeQueue(ids: List<String>) {
        runCatching { queueFile.writeText(JSONArray(ids).toString()) }
    }

    fun enqueue(ids: List<String>) {
        if (ids.isEmpty()) return
        writeQueue((queuedIds() + ids).distinct())
    }

    fun dequeue(id: String) {
        writeQueue(queuedIds().filterNot { it == id })
    }

    fun clearQueue() {
        runCatching { queueFile.delete() }
    }

    fun load(): List<PackItem> {
        val file = libraryFile
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index -> readItem(array.optJSONObject(index)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(items: List<PackItem>) {
        val array = JSONArray()
        items.forEach { array.put(writeItem(it)) }
        libraryFile.writeText(array.toString())
    }

    fun add(item: PackItem): List<PackItem> {
        val items = load().toMutableList()
        items.add(0, item)
        save(items)
        return items
    }

    fun markDelivered(id: String): List<PackItem> {
        val items = load().map { if (it.id == id) it.copy(deliveredAt = System.currentTimeMillis()) else it }
        save(items)
        return items
    }

    /** Removes the entry, its stored copy, and its cached icon. */
    fun delete(item: PackItem): List<PackItem> {
        runCatching { fileFor(item).delete() }
        runCatching { iconFileFor(item).delete() }
        dequeue(item.id)
        val items = load().filterNot { it.id == item.id }
        save(items)
        return items
    }

    /**
     * Deletes every stored copy and keeps the library rows.
     *
     * This is what the Settings copy promises ("clears the saved copies and
     * keeps the list"), so the behaviour follows the words: the space is freed,
     * the record of what was imported stays, and a row whose copy is gone says
     * so and can be imported again. Deleting a single row from the Library menu
     * still removes both.
     */
    fun clearCopies(): List<PackItem> {
        val dir = packsDir()
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        // Nothing is left to hand over, so the waiting queue goes with them.
        clearQueue()
        return load()
    }

    /** Ids of rows whose stored copy is no longer on disk. */
    fun missingFileIds(): Set<String> =
        load().filterNot { fileFor(it).exists() }.map { it.id }.toSet()

    fun fileFor(item: PackItem): File = File(packsDir(), item.fileName)

    fun storageBytes(): Long {
        val dir = packsDir()
        val files = dir.listFiles() ?: return 0L
        return files.filter { it.isFile }.sumOf { it.length() }
    }

    fun storageFileCount(): Int {
        val dir = packsDir()
        val files = dir.listFiles() ?: return 0
        return files.count { it.isFile }
    }

    private fun readItem(json: JSONObject?): PackItem? {
        if (json == null) return null
        val kind = runCatching { PackKind.valueOf(json.optString("kind")) }.getOrNull() ?: return null
        val id = json.optString("id")
        val fileName = json.optString("fileName")
        if (id.isEmpty() || fileName.isEmpty()) return null
        return PackItem(
            id = id,
            displayName = json.optString("displayName", fileName),
            fileName = fileName,
            kind = kind,
            sizeBytes = json.optLong("sizeBytes", 0L),
            importedAt = json.optLong("importedAt", 0L),
            deliveredAt = if (json.has("deliveredAt") && !json.isNull("deliveredAt")) {
                json.optLong("deliveredAt")
            } else {
                null
            },
            // Rows written by 1.0.0 have no "content"; they fall back to UNKNOWN
            // and the UI then labels them from their extension.
            content = runCatching { PackContent.valueOf(json.optString("content")) }
                .getOrNull()
                ?: PackContent.UNKNOWN,
            levelName = json.optString("levelName").takeIf { it.isNotEmpty() },
            entryCount = json.optInt("entryCount", 0),
            // Not stored: the icon cache is the truth, so a cleared cache shows
            // the type chip again instead of a broken image.
            hasIcon = File(iconsDir(), id + ".png").exists()
        )
    }

    private fun writeItem(item: PackItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("displayName", item.displayName)
        put("fileName", item.fileName)
        put("kind", item.kind.name)
        put("sizeBytes", item.sizeBytes)
        put("importedAt", item.importedAt)
        if (item.deliveredAt != null) put("deliveredAt", item.deliveredAt) else put("deliveredAt", JSONObject.NULL)
        put("content", item.content.name)
        item.levelName?.let { put("levelName", it) }
        put("entryCount", item.entryCount)
    }
}
