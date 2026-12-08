package io.github.ghoshm21.lauschter.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps the last scan on disk so the library shows instantly on start, durations included. */
class LibraryCache(context: Context) {
    private val file = File(context.filesDir, "library.json")

    fun load(): Library? = runCatching {
        if (!file.exists()) return null
        val json = JSONObject(file.readText())
        if (json.optInt("v") != VERSION) return null
        Library(
            root = json.getString("root"),
            categories = json.getJSONArray("categories").objects().map { c ->
                Category(
                    id = c.getString("id"),
                    title = c.getString("title"),
                    coverImages = c.images("cover"),
                    books = c.getJSONArray("books").objects().map { b ->
                        Book(
                            id = b.getString("id"),
                            title = b.getString("title"),
                            categoryId = b.getString("categoryId"),
                            coverImages = b.images("cover"),
                            categoryImages = b.images("categoryCover"),
                            parts = b.getJSONArray("parts").objects().map(::part),
                        )
                    },
                )
            },
        )
    }.getOrNull()

    /**
     * Part lengths from the last saved scan, whatever its format version. Lets a new app version that
     * changed the cache layout keep the lengths it already read (reading 2,000 lengths again is slow).
     */
    fun loadKnownParts(): Map<String, AudioPart> = runCatching {
        if (!file.exists()) return emptyMap()
        JSONObject(file.readText()).getJSONArray("categories").objects()
            .flatMap { it.getJSONArray("books").objects() }
            .flatMap { it.getJSONArray("parts").objects() }
            .map(::part)
            .associateBy { it.path }
    }.getOrDefault(emptyMap())

    private fun part(p: JSONObject) = AudioPart(
        path = p.getString("p"),
        title = p.getString("t"),
        durationMs = p.getLong("d"),
        size = p.getLong("s"),
        modified = p.getLong("m"),
        uri = if (p.has("u")) p.getString("u") else File(p.getString("p")).toURI().toString(),
    )

    /** Synchronized: a rescan and the duration loader may both save; their writes must not interleave. */
    @Synchronized
    fun save(library: Library) {
        val json = JSONObject()
            .put("v", VERSION)
            .put("root", library.root)
            .put("categories", JSONArray(library.categories.map { c ->
                JSONObject()
                    .put("id", c.id)
                    .put("title", c.title)
                    .put("cover", c.coverImages.toJson())
                    .put("books", JSONArray(c.books.map { b ->
                        JSONObject()
                            .put("id", b.id)
                            .put("title", b.title)
                            .put("categoryId", b.categoryId)
                            .put("cover", b.coverImages.toJson())
                            .put("categoryCover", b.categoryImages.toJson())
                            .put("parts", JSONArray(b.parts.map { p ->
                                JSONObject()
                                    .put("p", p.path)
                                    .put("t", p.title)
                                    .put("d", p.durationMs)
                                    .put("s", p.size)
                                    .put("m", p.modified)
                                    .put("u", p.uri)
                            }))
                    }))
            }))
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }

    private fun List<ImageRef>.toJson() = JSONArray(map { JSONObject().put("u", it.uri).put("m", it.modified) })

    private fun JSONObject.images(key: String): List<ImageRef> =
        optJSONArray(key)?.objects()?.map { ImageRef(it.getString("u"), it.getLong("m")) }.orEmpty()

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private companion object {
        /** 2: content:// uris and cover image lists (for the folder picker, v0.5.0). */
        const val VERSION = 2
    }
}

/** Length of an audio file (file:// or content:// uri) in ms, or -1 when it can't be read. */
fun readDurationMs(context: Context, uri: String): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(uri))
        // 0 means "not read yet" in AudioPart, so a file reporting 0 must count as unreadable (-1)
        // or it would be read again on every start.
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 } ?: -1L
    } catch (e: Exception) {
        -1L
    } finally {
        runCatching { retriever.release() }
    }
}
