package io.github.ghoshm21.lauschter.data

/**
 * Turns the folder picker's document ids into the same path-like ids the app used before
 * ("primary:Audiobooks/X" → "/storage/emulated/0/Audiobooks/X"), so bookmarks saved by
 * older versions still match after switching to the folder picker. Pure Kotlin: unit-tested.
 */
object DocumentPaths {
    private const val INTERNAL = "/storage/emulated/0"

    fun pathFor(documentId: String): String {
        val colon = documentId.indexOf(':')
        if (colon < 0) return "doc:$documentId"
        val volume = documentId.substring(0, colon)
        val rest = documentId.substring(colon + 1).trim('/')
        val base = when {
            volume == "primary" -> INTERNAL
            volume == "raw" -> return rest.let { if (it.startsWith("/")) it else "/$it" }   // Downloads provider
            SD_CARD.matches(volume) -> "/storage/$volume"                                    // e.g. 1A2B-3C4D
            else -> return "doc:$documentId"                                                 // other providers
        }
        return if (rest.isEmpty()) base else "$base/$rest"
    }

    /** A short name for the chosen folder, for display ("Internal storage › Audiobooks"). */
    fun displayName(documentId: String): String {
        val path = pathFor(documentId)
        return when {
            path == INTERNAL -> "Internal storage"
            path.startsWith("$INTERNAL/") -> "Internal storage › " + path.removePrefix("$INTERNAL/").replace("/", " › ")
            path.startsWith("/storage/") -> "SD card › " + path.removePrefix("/storage/").substringAfter('/', "").replace("/", " › ")
            else -> path.substringAfterLast('/').ifEmpty { path }
        }
    }

    private val SD_CARD = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")
}
