package io.github.ghoshm21.lauschter.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.ghoshm21.lauschter.data.AppPrefs
import io.github.ghoshm21.lauschter.data.BookProgress
import java.io.File

/** A media item's id carries both the book it belongs to and the file to play. */
object MediaIds {
    private const val SEPARATOR = '\u001F'
    /** [location] is the part's uri (file:// or content://); older ids carried a plain file path. */
    fun make(bookId: String, location: String) = "$bookId$SEPARATOR$location"
    fun bookId(mediaId: String) = mediaId.substringBefore(SEPARATOR)
    fun filePath(mediaId: String) = mediaId.substringAfter(SEPARATOR)
}

/**
 * Plays in the background, shows the media notification, answers the player's hardware
 * buttons (via the media session), saves listening position and runs the sleep timer.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var prefs: AppPrefs
    private val handler = Handler(Looper.getMainLooper())

    private val periodicSave = object : Runnable {
        override fun run() {
            saveProgress()
            handler.postDelayed(this, SAVE_INTERVAL_MS)
        }
    }
    /**
     * Sleep timer deadline on the [SystemClock.elapsedRealtime] clock (keeps counting while the
     * device sleeps), 0 when off. The service owns the timer; the app only asks for the time left.
     * Handler delays stop while the CPU sleeps, so the runnable re-checks the real deadline.
     */
    private val sleep = SleepTimer { SystemClock.elapsedRealtime() }
    private val sleepTimer = Runnable { checkSleepTimer() }

    @OptIn(UnstableApi::class) // seek increments
    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(SEEK_BACK_MS)
            .setSeekForwardIncrementMs(SEEK_FORWARD_MS)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                saveProgress()
                handler.removeCallbacks(periodicSave)
                if (isPlaying) handler.postDelayed(periodicSave, SAVE_INTERVAL_MS)
                // A timer that ran out while paused is simply over; don't pause the playback just resumed.
                if (isPlaying && sleep.isSet) {
                    sleep.onPlaybackStarted()
                    rescheduleSleepTimer()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = saveProgress()

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) saveProgress()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) = saveProgress()
        })

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        val openApp = PendingIntent.getActivity(
            this, 0, launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(SessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // playWhenReady stays true after the last part ends, so check for the end too.
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        saveProgress()
        handler.removeCallbacksAndMessages(null)
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun setSleepTimer(minutes: Int) {
        sleep.set(minutes)
        rescheduleSleepTimer()
    }

    private fun rescheduleSleepTimer() {
        handler.removeCallbacks(sleepTimer)
        if (sleep.isSet) handler.postDelayed(sleepTimer, sleep.remainingMs())
    }

    private fun checkSleepTimer() {
        if (sleep.onAlarm()) session?.player?.pause() else rescheduleSleepTimer()
    }

    private fun saveProgress() {
        val player = session?.player ?: return
        val item = player.currentMediaItem ?: return
        prefs.saveProgress(
            MediaIds.bookId(item.mediaId),
            BookProgress(
                fileIndex = player.currentMediaItemIndex,
                positionMs = player.currentPosition,
                finished = player.playbackState == Player.STATE_ENDED,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val base = super.onConnect(session, controller)
            val commands = base.availableSessionCommands.buildUpon()
                .add(SessionCommand(CMD_SLEEP_TIMER, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.accept(commands, base.availablePlayerCommands)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != CMD_SLEEP_TIMER) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            // minutes > 0 sets the timer, 0 cancels it, -1 only asks how long is left
            val minutes = args.getInt(ARG_MINUTES, -1)
            if (minutes >= 0) setSleepTimer(minutes)
            val result = Bundle().apply { putLong(ARG_REMAINING_MS, sleep.remainingMs()) }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, result))
        }

        // Items sent from the UI arrive without their URI, so rebuild it from the media id.
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
            mediaItems.map { item ->
                item.buildUpon()
                    .setUri(MediaIds.filePath(item.mediaId).let { loc ->
                        if (loc.startsWith("content:") || loc.startsWith("file:")) Uri.parse(loc) else Uri.fromFile(File(loc))
                    })
                    .build()
            }.toMutableList(),
        )
    }

    companion object {
        const val CMD_SLEEP_TIMER = "io.github.ghoshm21.lauschter.SLEEP_TIMER"
        const val ARG_MINUTES = "minutes"
        const val ARG_REMAINING_MS = "remainingMs"
        const val SEEK_BACK_MS = 15_000L
        const val SEEK_FORWARD_MS = 30_000L
        private const val SAVE_INTERVAL_MS = 10_000L
    }
}
