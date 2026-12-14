package com.modonmc.app.data

/**
 * Which of the two entry points the user tapped.
 *
 * This is only an expectation, never a rule: the picker cannot filter on these
 * extensions (Android has no reliable MIME type for .mcpack/.mcaddon, so
 * filtering would grey out the very files we want), and the file is always
 * routed to Minecraft by what its manifest.json says it contains. The request
 * decides the hint text and whether a mismatch note is worth showing.
 */
enum class PackRequest {
    ADDON,
    RESOURCE,
    WORLD
}
