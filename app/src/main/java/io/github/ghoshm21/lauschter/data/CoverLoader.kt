package io.github.ghoshm21.lauschter.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.Collections

/**
 * Cover art, decoded down to the requested size and cached.
 * Story: image in its folder → art embedded in its first file → the category's image.
 * Category: image in its folder → its first story's image or embedded art.
 * Folder images are cached by image file + change time, so 1,000 stories sharing a category cover
 * decode it once, and a replaced image is decoded again.
 */
object CoverLoader {
    private lateinit var appContext: Context

    /** Called once at app start: covers are read through the app's content resolver. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private val cache = object : LruCache<String, Bitmap>(10 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val missing: MutableSet<String> = Collections.synchronizedSet(HashSet())

    /** Bumped after a rescan so covers on screen look again (new or replaced images show up). */
    var generation by mutableIntStateOf(0)
        private set

    /** After a rescan: forget which covers were missing and let visible covers reload (cached ones are instant). */
    suspend fun afterRescan() {
        missing.clear()
        withContext(Dispatchers.Main) { generation++ }
    }

    suspend fun forBook(book: Book, sizePx: Int): Bitmap? =
        images(book.coverImages, sizePx)
            ?: load("e:${book.id}@$sizePx") { embedded(book.parts.firstOrNull()?.uri, sizePx) }
            ?: images(book.categoryImages, sizePx)

    suspend fun forCategory(category: Category, sizePx: Int): Bitmap? =
        images(category.coverImages, sizePx)
            ?: category.books.firstOrNull()?.let { book ->
                images(book.coverImages, sizePx)
                    ?: load("e:${book.id}@$sizePx") { embedded(book.parts.firstOrNull()?.uri, sizePx) }
            }

    /** The first candidate that decodes, cached under that list's best image (shared by every story using it). */
    private suspend fun images(candidates: List<ImageRef>, sizePx: Int): Bitmap? {
        val first = candidates.firstOrNull() ?: return null
        return load("i:${first.uri}@${first.modified}@$sizePx") {
            candidates.firstNotNullOfOrNull { image -> decodeSampled(sizePx) { opts -> decodeUri(image.uri, opts) } }
        }
    }

    /** At most two decodes at a time, so scrolling a long list doesn't swamp the SD card. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    private suspend fun load(key: String, decode: () -> Bitmap?): Bitmap? = withContext(decodeDispatcher) {
        cache.get(key)?.let { return@withContext it }
        if (key in missing) return@withContext null
        val bitmap = runCatching(decode).getOrNull()
        if (bitmap != null) cache.put(key, bitmap) else missing += key
        bitmap
    }

    private fun open(uri: String): InputStream? = appContext.contentResolver.openInputStream(Uri.parse(uri))

    private fun decodeUri(uri: String, opts: BitmapFactory.Options): Bitmap? =
        open(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }

    private fun embedded(uri: String?, sizePx: Int): Bitmap? {
        if (uri == null) return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, Uri.parse(uri))
            val bytes = retriever.embeddedPicture ?: return null
            return decodeSampled(sizePx) { opts -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampled(sizePx: Int, decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2
        }
        return decode(BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
