package io.github.ghoshm21.lauschter.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * One audio file of a story. [path] is a path-like id (bookmarks and caches are keyed by it);
 * [uri] is what the player opens (file:// on old Android, content:// from the folder picker).
 * [durationMs] is 0 while unknown and -1 when it can't be read.
 */
data class AudioPart(
    val path: String,
    val title: String,
    val durationMs: Long,
    val size: Long,
    val modified: Long,
    val uri: String = File(path).toURI().toString(),
)

/** An image file that can be a cover; [modified] makes a replaced file decode again. */
data class ImageRef(val uri: String, val modified: Long)

/** One audiobook or radio drama: a folder of numbered parts, or a single audio file. */
data class Book(
    val id: String,
    val title: String,
    val categoryId: String,
    /** Cover candidates in the story's own folder, best first (empty for a single-file story). */
    val coverImages: List<ImageRef>,
    /** Cover candidates in the category folder, used when the story has none. */
    val categoryImages: List<ImageRef>,
    val parts: List<AudioPart>,
) {
    /** Total length, or 0 while any part's length is unknown. */
    val totalDurationMs: Long
        get() = if (parts.all { it.durationMs > 0 }) parts.sumOf { it.durationMs } else 0L

    fun elapsedMs(index: Int, positionMs: Long): Long =
        parts.take(index).sumOf { it.durationMs.coerceAtLeast(0) } + positionMs

    /** How far through the story this position is, 0..1. */
    fun fraction(index: Int, positionMs: Long): Float {
        val total = totalDurationMs
        return if (total > 0) (elapsedMs(index, positionMs).toFloat() / total).coerceIn(0f, 1f)
        else index.toFloat() / parts.size.coerceAtLeast(1)
    }
}

data class Category(
    val id: String,
    val title: String,
    val coverImages: List<ImageRef>,
    val books: List<Book>,
)

data class Library(val root: String, val categories: List<Category>) {
    private val booksById by lazy { categories.flatMap { it.books }.associateBy { it.id } }
    private val categoriesById by lazy { categories.associateBy { it.id } }

    fun book(id: String?): Book? = id?.let { booksById[it] }
    fun category(id: String?): Category? = id?.let { categoriesById[it] }
    fun allParts(): Sequence<AudioPart> =
        categories.asSequence().flatMap { it.books }.flatMap { it.parts }

    /** Applies new part lengths, copying only the stories (and categories) they touch. */
    fun withDurations(durations: Map<String, Long>): Library {
        if (durations.isEmpty()) return this
        return copy(
            categories = categories.map { c ->
                if (c.books.none { b -> b.parts.any { it.path in durations } }) return@map c
                c.copy(books = c.books.map { b ->
                    if (b.parts.none { it.path in durations }) b
                    else b.copy(parts = b.parts.map { p -> durations[p.path]?.let { p.copy(durationMs = it) } ?: p })
                })
            },
        )
    }
}

/**
 * A file or folder of the library, from the file system or from Android's folder picker.
 * [id] is path-like and stable (bookmarks are keyed by it); [uri] opens it.
 */
class Node(
    val id: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val uri: String,
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
    val nameWithoutExtension: String get() = if ('.' in name) name.substringBeforeLast('.') else name
}

/** Where the scanner reads folders from. */
interface LibrarySource {
    val root: Node
    fun children(dir: Node): List<Node>
}

/** Folders read by path (Android 10 and older, unit tests). */
class FileSource(private val rootDir: File) : LibrarySource {
    override val root: Node = node(rootDir)

    override fun children(dir: Node): List<Node> =
        File(dir.id).listFiles()?.map(::node).orEmpty()

    private fun node(f: File) = Node(
        id = f.absolutePath,
        name = f.name,
        isDir = f.isDirectory,
        size = if (f.isFile) f.length() else 0L,
        modified = f.lastModified(),
        uri = f.toURI().toString(),
    )
}

/**
 * Turns the chosen folder into categories and stories.
 *
 * - A folder that holds audio files directly is a story. Its sub-folders named like
 *   "CD1", "Disc 2" or "Part 3" are merged into it.
 * - A folder holding only sub-folders is a category. Deeper levels (e.g. "Sunday Suspense/2019/…")
 *   are flattened into that category, with the path in the story title.
 * - Stories and audio files sitting directly in the chosen folder go into "Other stories".
 */
object LibraryScanner {
    const val OTHER_ID = "#other"

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav", "wma", "ape",
    )
    private val DISC_FOLDER = Regex("^(cd|disc|disk|part|vol|volume)[\\s._-]*\\d+.*", RegexOption.IGNORE_CASE)
    private const val MAX_DEPTH = 4
    private val byName = compareBy(NaturalOrder) { n: Node -> n.name }

    fun isAudio(node: Node): Boolean = !node.isDir && node.extension in AUDIO_EXTENSIONS

    /** "03 - In Quest of a Solution" → "In Quest of a Solution". See [Titles]. */
    fun cleanTitle(name: String): String = Titles.tidy(name)

    /** Scan a folder by path. [known] carries parts from the previous scan, so already-read durations are kept. */
    fun scan(root: File, known: Map<String, AudioPart> = emptyMap()): Library = scan(FileSource(root), known)

    fun scan(source: LibrarySource, known: Map<String, AudioPart> = emptyMap()): Library {
        val ls = Listings(source)
        val root = source.root
        val categories = mutableListOf<Category>()
        val loose = mutableListOf<Book>()
        for (child in ls.of(root)) {
            when {
                child.isDir && isStoryDir(child, ls) ->
                    loose += folderBook(child, Titles.tidy(child.name, fallback = child.name), OTHER_ID, emptyList(), known, ls)
                child.isDir -> {
                    val images = CoverFiles.candidates(ls.of(child))
                    val books = collectStories(child, "", child.id, images, child.name, known, depth = 0, ls)
                    if (books.isNotEmpty()) categories += Category(child.id, Titles.tidy(child.name, fallback = child.name), images, books)
                }
                isAudio(child) -> loose += fileBook(child, OTHER_ID, emptyList(), null, known)
            }
        }
        if (loose.isNotEmpty()) categories += Category(OTHER_ID, "Other stories", emptyList(), loose)
        return Library(root.id, categories)
    }

    private fun collectStories(
        dir: Node,
        prefix: String,
        categoryId: String,
        categoryImages: List<ImageRef>,
        categoryName: String,
        known: Map<String, AudioPart>,
        depth: Int,
        ls: Listings,
    ): List<Book> {
        val books = mutableListOf<Book>()
        for (child in ls.of(dir)) {
            if (child.isDir) {
                if (isStoryDir(child, ls)) {
                    val title = prefix + Titles.tidy(child.name, context = categoryName, fallback = child.name)
                    books += folderBook(child, title, categoryId, categoryImages, known, ls)
                } else if (depth < MAX_DEPTH) {
                    val prefixed = "$prefix${Titles.tidy(child.name, context = categoryName, fallback = child.name)} / "
                    books += collectStories(child, prefixed, categoryId, categoryImages, categoryName, known, depth + 1, ls)
                }
            } else if (isAudio(child)) {
                books += fileBook(child, categoryId, categoryImages, categoryName, known)
            }
        }
        return books
    }

    private fun isStoryDir(dir: Node, ls: Listings): Boolean {
        val children = ls.of(dir)
        // Folders without audio (Artwork, Scans, empty ones…) don't count either way.
        val audioDirs = children.filter { it.isDir && containsAudio(it, depth = 0, ls) }
        // Sub-folders (other than CD1/Disc 2…) that hold audio make this a category,
        // even if a stray audio file sits next to them.
        if (audioDirs.any { !DISC_FOLDER.matches(it.name) }) return false
        if (children.any(::isAudio)) return true
        // Only disc folders hold audio (directly or deeper, e.g. CD1/Tracks/01.mp3): one story.
        return audioDirs.isNotEmpty()
    }

    /** All audio files in [dir] and below, in natural order, folder by folder. */
    private fun audioUnder(dir: Node, ls: Listings, depth: Int): List<Node> {
        val children = ls.of(dir)
        return children.filter(::isAudio) +
            if (depth < MAX_DEPTH) children.filter { it.isDir }.flatMap { audioUnder(it, ls, depth + 1) } else emptyList()
    }

    private fun containsAudio(dir: Node, depth: Int, ls: Listings): Boolean {
        val children = ls.of(dir)
        return children.any(::isAudio) ||
            (depth < MAX_DEPTH && children.any { it.isDir && containsAudio(it, depth + 1, ls) })
    }

    private fun folderBook(
        dir: Node,
        title: String,
        categoryId: String,
        categoryImages: List<ImageRef>,
        known: Map<String, AudioPart>,
        ls: Listings,
    ): Book {
        val children = ls.of(dir)
        val files = children.filter(::isAudio) +
            children.filter { it.isDir && DISC_FOLDER.matches(it.name) }
                .flatMap { disc -> audioUnder(disc, ls, depth = 0) }
        return Book(
            id = dir.id,
            title = title,
            categoryId = categoryId,
            coverImages = CoverFiles.candidates(children),
            categoryImages = categoryImages,
            parts = files.map { file ->
                // A one-file story's part is the story: show the story's title, not a fragment of the file name.
                val partTitle = if (files.size == 1) title else Titles.tidy(file.nameWithoutExtension, context = dir.name)
                part(file, known, partTitle)
            },
        )
    }

    private fun fileBook(
        file: Node,
        categoryId: String,
        categoryImages: List<ImageRef>,
        categoryName: String?,
        known: Map<String, AudioPart>,
    ): Book {
        val title = Titles.tidy(file.nameWithoutExtension, context = categoryName, fallback = file.nameWithoutExtension)
        return Book(
            id = file.id,
            title = title,
            categoryId = categoryId,
            coverImages = emptyList(),
            categoryImages = categoryImages,
            parts = listOf(part(file, known, title)),
        )
    }

    private fun part(file: Node, known: Map<String, AudioPart>, title: String): AudioPart {
        val previous = known[file.id]
        val duration = if (previous != null && previous.size == file.size && previous.modified == file.modified) {
            previous.durationMs
        } else {
            0L
        }
        return AudioPart(file.id, title, duration, file.size, file.modified, file.uri)
    }

    /** Each folder is listed (and sorted) once per scan, however many rules look at it. */
    private class Listings(private val source: LibrarySource) {
        private val cache = HashMap<String, List<Node>>()
        fun of(dir: Node): List<Node> = cache.getOrPut(dir.id) {
            source.children(dir).filter { !it.name.startsWith(".") }.sortedWith(byName)
        }
    }
}

/** Sorts "Chapter 2" before "Chapter 10". */
object NaturalOrder : Comparator<String> {
    private val chunk = Regex("\\d+|\\D+")

    override fun compare(a: String, b: String): Int {
        val ca = chunk.findAll(a.lowercase()).map { it.value }.toList()
        val cb = chunk.findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(ca.size, cb.size)) {
            val x = ca[i]
            val y = cb[i]
            val c = if (x[0].isDigit() && y[0].isDigit()) {
                val nx = x.trimStart('0')
                val ny = y.trimStart('0')
                if (nx.length != ny.length) nx.length - ny.length else nx.compareTo(ny)
            } else {
                x.compareTo(y)
            }
            if (c != 0) return c
        }
        return ca.size - cb.size
    }
}

/** Internal storage plus any SD cards, as starting points for the folder picker (Android 10 and older). */
fun storageRoots(context: Context): List<File> {
    val roots = linkedSetOf<File>()
    roots += Environment.getExternalStorageDirectory()
    for (dir in context.getExternalFilesDirs(null).filterNotNull()) {
        val path = dir.absolutePath
        val i = path.indexOf("/Android/")
        if (i > 0) roots += File(path.substring(0, i))
    }
    File("/storage").listFiles()
        ?.filter { it.isDirectory && it.canRead() && it.name != "self" && it.name != "emulated" }
        ?.forEach { roots += it }
    return roots.filter { it.exists() }
}

fun isInternalStorage(dir: File): Boolean =
    dir.absolutePath == Environment.getExternalStorageDirectory().absolutePath
