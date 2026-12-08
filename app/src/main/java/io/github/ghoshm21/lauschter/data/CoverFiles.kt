package io.github.ghoshm21.lauschter.data

import java.io.File

/** Which image files in a folder can be a cover, best first. Kept free of Android classes so it can be unit-tested. */
object CoverFiles {
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    private val PREFERRED_NAMES = listOf("cover", "folder", "front", "poster")

    /** Keep the list short: a story rarely needs more than a couple of fallbacks. */
    private const val MAX_CANDIDATES = 3

    private fun rank(nameWithoutExtension: String): Int =
        PREFERRED_NAMES.indexOf(nameWithoutExtension.lowercase()).let { if (it < 0) PREFERRED_NAMES.size else it }

    /**
     * Visible image files only (macOS "._cover.jpg" AppleDouble files are tiny metadata, not images),
     * ordered: cover, folder, front, poster, then the rest in natural order.
     */
    fun candidates(children: List<Node>): List<ImageRef> =
        children
            .filter { !it.isDir && !it.name.startsWith(".") && it.extension in IMAGE_EXTENSIONS }
            .sortedWith(compareBy<Node> { rank(it.nameWithoutExtension) }.thenBy(NaturalOrder) { it.name })
            .take(MAX_CANDIDATES)
            .map { ImageRef(it.uri, it.modified) }

    /** Same order for a folder on disk (used by tests). */
    fun candidates(dir: File): List<File> {
        val images = dir.listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .orEmpty()
        return images.sortedWith(compareBy<File> { rank(it.nameWithoutExtension) }.thenBy(NaturalOrder) { it.name })
    }
}
