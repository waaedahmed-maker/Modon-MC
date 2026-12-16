package com.modonmc.app.data

/** What kind of Minecraft file a library entry came from. Stored in library.json. */
enum class PackKind {
    WORLD,
    ADDON,
    PACK;

    companion object {
        fun fromFileName(fileName: String): PackKind? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "mcworld" -> WORLD
                "mcaddon" -> ADDON
                "mcpack" -> PACK
                else -> null
            }
        }

        fun extensionFor(kind: PackKind): String = when (kind) {
            WORLD -> "mcworld"
            ADDON -> "mcaddon"
            PACK -> "mcpack"
        }
    }
}

/**
 * What the file actually contains, read from the manifest.json inside the zip.
 *
 * The extension alone cannot tell you this: a `.mcpack` is used both for a
 * resource pack and for a single behaviour pack, and a `.mcaddon` is a bundle
 * that normally carries a behaviour pack and a resource pack together.
 */
enum class PackContent {
    WORLD,
    /** Behaviour and resources together (the usual .mcaddon). */
    ADDON_BUNDLE,
    /** Behaviour only: data or script modules. */
    BEHAVIOR,
    /** Resources only: textures, sounds, UI. */
    RESOURCE,
    /** Could not be read; the extension is the only hint. */
    UNKNOWN
}

/**
 * One row in the library. This is the app's own record of a pack it imported;
 * it is not a mirror of what Minecraft has installed, because Android does not
 * let us read the game's folder.
 */
data class PackItem(
    val id: String,
    val displayName: String,
    val fileName: String,
    val kind: PackKind,
    val sizeBytes: Long,
    val importedAt: Long,
    val deliveredAt: Long? = null,
    val content: PackContent = PackContent.UNKNOWN,
    /** The world's own name, read from levelname.txt inside a .mcworld. */
    val levelName: String? = null,
    /** Files inside the archive. 0 when the archive could not be read. */
    val entryCount: Int = 0,
    /**
     * True when a pack_icon.png was extracted into the app's icon cache for
     * this row. Computed from disk when the library is loaded, never stored in
     * library.json.
     */
    val hasIcon: Boolean = false
) {
    val isDelivered: Boolean get() = deliveredAt != null

    val isWorld: Boolean get() = kind == PackKind.WORLD

    /** What the row calls the item: the world's own name wins when there is one. */
    val title: String get() = levelName?.takeIf { it.isNotBlank() } ?: displayName
}
