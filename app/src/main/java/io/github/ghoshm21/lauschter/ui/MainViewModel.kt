package io.github.ghoshm21.lauschter.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import io.github.ghoshm21.lauschter.data.AppPrefs
import io.github.ghoshm21.lauschter.data.AudioPart
import io.github.ghoshm21.lauschter.data.Book
import io.github.ghoshm21.lauschter.data.BookProgress
import io.github.ghoshm21.lauschter.data.Category
import io.github.ghoshm21.lauschter.data.CoverLoader
import io.github.ghoshm21.lauschter.data.Library
import io.github.ghoshm21.lauschter.data.LibraryCache
import io.github.ghoshm21.lauschter.data.LibraryScanner
import io.github.ghoshm21.lauschter.data.LibrarySource
import io.github.ghoshm21.lauschter.data.FileSource
import io.github.ghoshm21.lauschter.data.DocumentSource
import io.github.ghoshm21.lauschter.data.DocumentPaths
import io.github.ghoshm21.lauschter.data.Search
import io.github.ghoshm21.lauschter.data.readDurationMs
import io.github.ghoshm21.lauschter.playback.MediaIds
import io.github.ghoshm21.lauschter.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Route {
    data object Home : Route
    data class CategoryPage(val id: String) : Route
    data class BookPage(val id: String) : Route
    data object NowPlaying : Route
    /** Search all stories, or only one category when [categoryId] is set. */
    data class SearchPage(val categoryId: String?) : Route
    data object Setup : Route
}

data class PlayerUi(
    val bookId: String? = null,
    val playing: Boolean = false,
    val ended: Boolean = false,
    val fileIndex: Int = 0,
    val fileCount: Int = 0,
    val fileTitle: String = "",
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
)

/** A story's state for list rows. [fraction] is null when not started. */
data class BookStatus(val text: String, val fraction: Float?, val finished: Boolean)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = AppPrefs(app)
    private val cache = LibraryCache(app)

    // ---- State ----

    var libraryRoot by mutableStateOf(prefs.libraryRoot)
        private set
    var library by mutableStateOf<Library?>(null)
        private set
    var scanning by mutableStateOf(false)
        private set
    var currentBookId by mutableStateOf(prefs.currentBookId)
        private set
    var player by mutableStateOf(PlayerUi())
        private set
    var sleepEndsAt by mutableLongStateOf(0L)
        private set

    /** A message for the last playback failure (unsupported format, missing file…), or null. */
    var playbackError by mutableStateOf<String?>(null)
        private set

    private var stack by mutableStateOf(listOf(if (prefs.libraryRoot == null || needsFolderAccess()) Route.Setup else Route.Home))
    val route: Route get() = stack.last()

    /** Bumped whenever saved progress may have changed, so screens re-read it. */
    private var progressVersion by mutableIntStateOf(0)

    /** Scroll positions of long lists (by list key), so Back returns to where you were. */
    private val scrollPositions = HashMap<String, Pair<Int, Int>>()

    fun scrollPosition(key: String): Pair<Int, Int> = scrollPositions[key] ?: (0 to 0)

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        scrollPositions[key] = index to offset
    }

    /** The search box text; kept while you open a result and come back. */
    var searchQuery by mutableStateOf("")
        private set
    private var searchIndexVersion = -1

    /** Bumped when the library's stories or titles may have changed (scan, cache load), not for new lengths. */
    private var libraryVersion = 0
    private var searchIndex: List<Search.Entry> = emptyList()

    private var started = false
    private var scanJob: Job? = null
    private var durationJob: Job? = null

    private var controller: MediaController? = null
    private val controllerFuture = MediaController.Builder(
        app,
        SessionToken(app, ComponentName(app, PlaybackService::class.java)),
    ).buildAsync()

    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            requestedBookId = null
            playbackError = describe(error)
        }

        override fun onEvents(p: Player, events: Player.Events) {
            refresh()
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                if (p.isPlaying) playbackError = null
                refreshSleepTimer() // the timer may have fired, or ended while paused
            }
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED, // a story finished
                    Player.EVENT_POSITION_DISCONTINUITY, // a seek, also while paused
                )
            ) {
                progressVersion++
            }
        }
    }

    init {
        controllerFuture.addListener({
            val c = runCatching { controllerFuture.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            refresh()
            refreshSleepTimer()
        }, ContextCompat.getMainExecutor(app))

        // The player reports position changes only on demand, so poll while playing.
        viewModelScope.launch {
            while (isActive) {
                delay(500)
                if (controller?.isPlaying == true) refresh()
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(controllerFuture)
    }

    // ---- Library ----

    /** Shows the cached library at once, then rescans quietly in the background. */
    fun onStorageAccessGranted() {
        if (started) return
        started = true
        if (libraryRoot == null) return
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { cache.load() }
            // The folder may have been changed meanwhile: only use a cache of the current one.
            if (cached != null && cached.root == libraryRoot && library == null) {
                library = cached
                libraryVersion++
            }
            scan()
        }
    }

    fun scan() {
        val root = libraryRoot ?: return
        if (scanning) return
        scanning = true
        durationJob?.cancel()
        scanJob = viewModelScope.launch {
            val scanned = runCatching {
                withContext(Dispatchers.IO) {
                    // Lengths already read (from this scan's library, or a cache written by an older version).
                    val known = library?.allParts()?.associateBy { it.path } ?: cache.loadKnownParts()
                    LibraryScanner.scan(sourceFor(root), known)
                }
            }.getOrElse { e ->
                // The folder picker's access was withdrawn, or the folder/card is gone: ask for the folder again.
                Log.w("Lauschter", "Couldn't scan the library", e)
                scanning = false
                if (needsFolderAccess() || e is SecurityException) stack = listOf(Route.Setup)
                return@launch
            }
            CoverLoader.afterRescan()
            library = scanned
            libraryVersion++
            scanning = false
            saveCache()
            loadDurations()
        }
    }

    /** Reads each part's length in the background, publishing results as they arrive. */
    private fun loadDurations() {
        durationJob?.cancel()
        durationJob = viewModelScope.launch {
            val missing = library?.allParts()?.filter { it.durationMs == 0L }?.toList()
            if (missing.isNullOrEmpty()) return@launch
            // Publish only the newly read lengths, at most every 2 s: each publish copies the
            // affected stories and redraws the screens. Save to the cache every 30 s and when
            // stopped early (app closed), so lengths already read aren't read again next time.
            var batch = HashMap<String, Long>()
            var lastPublish = System.currentTimeMillis()
            var lastSave = lastPublish
            try {
                missing.forEachIndexed { i, part ->
                    batch[part.path] = withContext(Dispatchers.IO) { readDurationMs(getApplication(), part.uri) }
                    val now = System.currentTimeMillis()
                    if (now - lastPublish >= 2_000 || i == missing.lastIndex) {
                        library = library?.withDurations(batch)
                        batch = HashMap()
                        lastPublish = now
                    }
                    if (now - lastSave >= 30_000) {
                        saveCache()
                        lastSave = now
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    if (batch.isNotEmpty()) library = library?.withDurations(batch)
                    saveCache()
                }
            }
        }
    }

    /** Writes the library cache in the background; a failure (e.g. storage full) only costs a slower next start. */
    private suspend fun saveCache() {
        val lib = library ?: return
        withContext(Dispatchers.IO) {
            runCatching { cache.save(lib) }.onFailure { Log.w("Lauschter", "Couldn't save library cache", it) }
        }
    }

    /** Android 11+: the folder may only be read through the folder picker's grant. */
    fun needsFolderAccess(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val tree = prefs.libraryTreeUri ?: return true
        return getApplication<Application>().contentResolver.persistedUriPermissions
            .none { it.uri.toString() == tree && it.isReadPermission }
    }

    private fun sourceFor(root: String): LibrarySource {
        val tree = prefs.libraryTreeUri
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && tree != null) {
            DocumentSource(getApplication(), Uri.parse(tree))
        } else {
            FileSource(File(root))
        }
    }

    /** The folder chosen in Android's folder picker (Android 11+). Keeps the grant across restarts. */
    fun chooseLibraryTree(treeUri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        // Release the old folder's grant, then keep the new one.
        prefs.libraryTreeUri?.let { old ->
            if (old != treeUri.toString()) {
                runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
        }
        resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        prefs.libraryTreeUri = treeUri.toString()
        switchLibraryRoot(DocumentPaths.pathFor(DocumentsContract.getTreeDocumentId(treeUri)))
    }

    /** The folder chosen in the app's own folder list (Android 10 and older). */
    fun chooseLibraryRoot(path: String) {
        prefs.libraryTreeUri = null
        switchLibraryRoot(path)
    }

    private fun switchLibraryRoot(path: String) {
        // A story playing from the old folder would have no mini player or card left to stop it.
        controller?.let { c ->
            val playingId = player.bookId
            // Compare real paths: the same folder can be reached as /sdcard/… or /storage/emulated/0/….
            val newRoot = runCatching { File(path).canonicalPath }.getOrDefault(path).trimEnd('/') + "/"
            val playing = playingId?.let { runCatching { File(it).canonicalPath }.getOrDefault(it) }
            if (playing != null && !playing.startsWith(newRoot)) {
                saveCurrentProgress()
                c.stop()
                c.clearMediaItems()
            }
        }
        prefs.libraryRoot = path
        libraryRoot = path
        library = null
        scanJob?.cancel()
        scanning = false
        started = true
        stack = listOf(Route.Home)
        scan()
    }

    fun book(id: String): Book? = library?.book(id)
    fun category(id: String): Category? = library?.category(id)
    fun categoryOf(book: Book): Category? = library?.category(book.categoryId)

    /**
     * The story just asked to play, until the player reports it: the player screen shows this one
     * instead of the previous story for the moment the switch takes.
     */
    private var requestedBookId by mutableStateOf<String?>(null)

    fun currentBook(): Book? = library?.book(requestedBookId ?: player.bookId ?: currentBookId)

    /** Saved progress, or live player state for the story that's loaded. */
    fun progressOf(book: Book): BookProgress? {
        val p = player
        if (p.bookId == book.id && p.fileCount > 0) {
            return BookProgress(p.fileIndex, p.positionMs, p.ended, System.currentTimeMillis())
        }
        return savedProgress(book)
    }

    private fun savedProgress(book: Book): BookProgress? {
        @Suppress("UNUSED_EXPRESSION")
        progressVersion // read so callers recompose when progress changes
        // Clamp in case files were removed from the story since the bookmark was saved ("Part 5 of 2").
        return prefs.progress(book.id)?.let { it.copy(fileIndex = it.fileIndex.coerceIn(0, book.parts.lastIndex.coerceAtLeast(0))) }
    }

    fun bookStatus(book: Book): BookStatus {
        val saved = savedProgress(book)
        val parts = book.parts.size
        return when {
            saved == null -> BookStatus(if (parts > 1) "$parts parts · not started" else "Not started", null, false)
            saved.finished -> BookStatus("Finished", 1f, true)
            parts > 1 -> BookStatus(
                "Part ${saved.fileIndex + 1} of $parts · ${formatTime(saved.positionMs)} in",
                book.fraction(saved.fileIndex, saved.positionMs),
                false,
            )
            else -> BookStatus("${formatTime(saved.positionMs)} in", book.fraction(0, saved.positionMs), false)
        }
    }

    /** Category tile summaries, recomputed only when progress or the library changes (not on every redraw). */
    private val summaryCache = HashMap<String, String>()
    private var summaryCacheKey = -1 to -1

    fun categorySummary(category: Category): String {
        val key = progressVersion to libraryVersion // reading progressVersion also subscribes the caller
        if (key != summaryCacheKey) {
            summaryCache.clear()
            summaryCacheKey = key
        }
        return summaryCache.getOrPut(category.id) { computeCategorySummary(category) }
    }

    private fun computeCategorySummary(category: Category): String {
        val statuses = category.books.map { prefs.progress(it.id) }
        val finished = statuses.count { it?.finished == true }
        val inProgress = statuses.count { it != null && !it.finished }
        val noun = if (category.books.size == 1) "story" else "stories"
        return buildList {
            add("${category.books.size} $noun")
            if (inProgress > 0) add("$inProgress in progress")
            if (finished > 0) add("$finished finished")
        }.joinToString(" · ")
    }

    // ---- Navigation ----

    fun openCategory(category: Category) = push(Route.CategoryPage(category.id))
    fun openBook(book: Book) = push(Route.BookPage(book.id))
    fun openSetup() = push(Route.Setup)

    fun openSearch(category: Category? = null) {
        searchQuery = ""
        scrollPositions.keys.removeAll { it.startsWith("search:") }
        push(Route.SearchPage(category?.id))
    }

    fun updateSearch(query: String) {
        searchQuery = query
    }

    fun searchResults(query: String, categoryId: String?): List<Book> {
        val lib = library ?: return emptyList()
        if (searchIndexVersion != libraryVersion) {
            searchIndex = Search.index(lib)
            searchIndexVersion = libraryVersion
        }
        val scope = if (categoryId == null) searchIndex else searchIndex.filter { it.book.categoryId == categoryId }
        // The index may hold older copies of the stories (from before lengths were read): return the current ones.
        return Search.filter(scope, query).map { lib.book(it.id) ?: it }
    }

    fun showPlayer() {
        if (route != Route.NowPlaying) push(Route.NowPlaying)
    }

    /** From the player, go to the playing story's chapter list. */
    fun showParts() {
        val book = currentBook() ?: return
        val target = Route.BookPage(book.id)
        if (stack.getOrNull(stack.size - 2) == target) back() else push(target)
    }

    fun canGoBack(): Boolean = stack.size > 1

    fun back() {
        if (!canGoBack()) return
        stack = stack.dropLast(1)
        progressVersion++
    }

    private fun push(route: Route) {
        stack = stack + route
    }

    // ---- Playback ----

    /** Continue where the listener left off (or from the start if new or finished). */
    fun resume(book: Book, navigate: Boolean = true) {
        val c = controller ?: return
        if (isLoaded(book) && player.ended.not()) {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        } else {
            val saved = prefs.progress(book.id)
            if (saved == null || saved.finished) start(book, 0, 0L)
            else start(book, saved.fileIndex.coerceIn(0, book.parts.lastIndex), saved.positionMs)
        }
        if (navigate) showPlayer()
    }

    /** Play one part from its beginning. Tapping the part in progress resumes it instead. */
    fun playPart(book: Book, index: Int) {
        val progress = progressOf(book)
        if (progress != null && !progress.finished && progress.fileIndex == index) {
            resume(book)
        } else {
            start(book, index, 0L)
            showPlayer()
        }
    }

    fun restartPart(book: Book) {
        val index = progressOf(book)?.fileIndex?.coerceIn(0, book.parts.lastIndex) ?: 0
        start(book, index, 0L)
        showPlayer()
    }

    fun restartStory(book: Book) {
        start(book, 0, 0L)
        showPlayer()
    }

    fun togglePlay() {
        val c = controller ?: return
        when {
            c.mediaItemCount == 0 -> currentBook()?.let { resume(it, navigate = false) }
            c.playbackState == Player.STATE_ENDED -> {
                c.seekTo(0, 0)
                c.play()
            }
            c.playWhenReady -> c.pause()
            else -> {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        }
    }

    fun seekBack() = controller?.seekBack() ?: Unit
    fun seekForward() = controller?.seekForward() ?: Unit
    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs) ?: Unit
    fun previousFile() = controller?.seekToPreviousMediaItem() ?: Unit
    fun nextFile() = controller?.seekToNextMediaItem() ?: Unit

    fun setSpeed(speed: Float) {
        prefs.speed = speed
        controller?.setPlaybackSpeed(speed)
    }

    /** 0 cancels the timer. The playback service owns it; the time shown comes from its answer. */
    fun setSleepTimer(minutes: Int) = sleepCommand(minutes)

    /** Ask the service how long the sleep timer has left (e.g. after reopening the app). */
    private fun refreshSleepTimer() = sleepCommand(-1)

    private fun sleepCommand(minutes: Int) {
        val c = controller ?: return
        val args = Bundle().apply { putInt(PlaybackService.ARG_MINUTES, minutes) }
        val answer = c.sendCustomCommand(SessionCommand(PlaybackService.CMD_SLEEP_TIMER, Bundle.EMPTY), args)
        answer.addListener({
            val left = runCatching { answer.get().extras.getLong(PlaybackService.ARG_REMAINING_MS, 0L) }.getOrDefault(0L)
            sleepEndsAt = if (left > 0) System.currentTimeMillis() + left else 0L
        }, ContextCompat.getMainExecutor(getApplication()))
    }

    private fun isLoaded(book: Book): Boolean {
        val c = controller ?: return false
        return player.bookId == book.id && c.mediaItemCount == book.parts.size
    }

    fun dismissError() {
        playbackError = null
    }

    private fun describe(error: PlaybackException): String {
        val part = controller?.currentMediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotEmpty() }
            ?: "this part"
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            -> "Can't play \u201c$part\u201d: this file format isn't supported on this player. Convert it to MP3 or FLAC."
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "Can't find \u201c$part\u201d. It may have been moved or deleted; try rescanning the library."
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "No permission to read \u201c$part\u201d."
            else -> "Can't play \u201c$part\u201d (${error.errorCodeName})."
        }
    }

    /** Load [book] if needed, jump to the given part and position, and play. */
    private fun start(book: Book, index: Int, positionMs: Long) {
        val c = controller ?: return
        playbackError = null
        if (isLoaded(book)) {
            c.seekTo(index, positionMs)
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
        } else {
            saveCurrentProgress()
            requestedBookId = book.id
            c.setMediaItems(book.parts.map { mediaItemFor(book, it) }, index, positionMs)
            c.setPlaybackSpeed(prefs.speed)
            c.prepare()
        }
        c.play()
        // Save right away so a restart sticks even if the app is closed immediately.
        prefs.saveProgress(book.id, BookProgress(index, positionMs, false, System.currentTimeMillis()))
        prefs.currentBookId = book.id
        currentBookId = book.id
        progressVersion++
        refresh() // the player screen shows the new story at once, not the previous one for a moment
    }

    private fun saveCurrentProgress() {
        val c = controller ?: return
        val item = c.currentMediaItem ?: return
        prefs.saveProgress(
            MediaIds.bookId(item.mediaId),
            BookProgress(
                fileIndex = c.currentMediaItemIndex,
                positionMs = c.currentPosition,
                finished = c.playbackState == Player.STATE_ENDED,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun mediaItemFor(book: Book, part: AudioPart): MediaItem =
        MediaItem.Builder()
            .setMediaId(MediaIds.make(book.id, part.uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(part.title)
                    .setArtist(book.title)
                    .setAlbumTitle(book.title)
                    .build(),
            )
            .build()

    private fun refresh() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val state = c.playbackState
        player = PlayerUi(
            bookId = item?.mediaId?.let(MediaIds::bookId),
            playing = c.playWhenReady && state != Player.STATE_ENDED && state != Player.STATE_IDLE,
            ended = state == Player.STATE_ENDED,
            fileIndex = c.currentMediaItemIndex,
            fileCount = c.mediaItemCount,
            fileTitle = item?.mediaMetadata?.title?.toString().orEmpty(),
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0,
            speed = c.playbackParameters.speed,
        )
        if (player.bookId == requestedBookId) requestedBookId = null
    }
}
