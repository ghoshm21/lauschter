package io.github.ghoshm21.lauschter.data

import android.content.Context

data class BookProgress(
    val fileIndex: Int,
    val positionMs: Long,
    val finished: Boolean,
    val updatedAt: Long,
)

/**
 * Small persistent store. The UI and the playback service run in the same process, so they share
 * the same underlying SharedPreferences instance.
 */
class AppPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("audiobook_prefs", Context.MODE_PRIVATE)

    var libraryRoot: String?
        get() = prefs.getString(KEY_ROOT, null)
        set(value) = prefs.edit().putString(KEY_ROOT, value).apply()

    /** The folder granted through Android's folder picker (Android 11+), as a tree uri. */
    var libraryTreeUri: String?
        get() = prefs.getString(KEY_TREE, null)
        set(value) = prefs.edit().putString(KEY_TREE, value).apply()

    var currentBookId: String?
        get() = prefs.getString(KEY_CURRENT_BOOK, null)
        set(value) = prefs.edit().putString(KEY_CURRENT_BOOK, value).apply()

    var speed: Float
        get() = prefs.getFloat(KEY_SPEED, 1f)
        set(value) = prefs.edit().putFloat(KEY_SPEED, value).apply()

    fun progress(bookId: String): BookProgress? {
        val parts = prefs.getString(KEY_PROGRESS + bookId, null)?.split('|') ?: return null
        if (parts.size < 4) return null
        return BookProgress(
            fileIndex = parts[0].toIntOrNull() ?: return null,
            positionMs = parts[1].toLongOrNull() ?: return null,
            finished = parts[2] == "1",
            updatedAt = parts[3].toLongOrNull() ?: 0L,
        )
    }

    fun saveProgress(bookId: String, progress: BookProgress) {
        val value = with(progress) {
            "$fileIndex|$positionMs|${if (finished) 1 else 0}|$updatedAt"
        }
        prefs.edit().putString(KEY_PROGRESS + bookId, value).apply()
    }

    private companion object {
        const val KEY_ROOT = "library_root"
        const val KEY_TREE = "library_tree_uri"
        const val KEY_CURRENT_BOOK = "current_book"
        const val KEY_SPEED = "speed"
        const val KEY_PROGRESS = "progress:"
    }
}
