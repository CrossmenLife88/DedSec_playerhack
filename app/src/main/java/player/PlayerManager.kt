package com.example.dedsec_playerhack.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import com.example.dedsec_playerhack.data.CoverArtCache
import com.example.dedsec_playerhack.data.Track
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.*
import androidx.core.graphics.ColorUtils

enum class RepeatMode { OFF, ALL, ONE }

data class PlayerColors(
    val accent: Color,
    val accentDim: Color,
    val active: Color
)

// One entry in the upcoming-queue popup: the track itself, plus the timeline
// window index needed to jump straight to it via MediaController.seekTo(...).
data class UpNextEntry(
    val windowIndex: Int,
    val track: Track
)

class PlayerManager(private val context: Context) {

    private var controller: MediaController? = null
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val trackByMediaId = mutableMapOf<String, Track>()

    var currentTrack by mutableStateOf<Track?>(null)
        private set

    var isPlaying by mutableStateOf(false)
        private set

    var currentPositionMs by mutableLongStateOf(0L)
        private set

    var durationMs by mutableLongStateOf(0L)
        private set

    var repeatMode by mutableStateOf(RepeatMode.OFF)
        private set

    var isShuffleEnabled by mutableStateOf(false)
        private set

    var playerColors by mutableStateOf<PlayerColors?>(null)
        private set

    // Tracks coming up next, in actual playback order (honors shuffle + repeat).
    // Drives the "[>>NEXT] song_name" line + the up-next popup list in the full player.
    var upNextTracks by mutableStateOf<List<UpNextEntry>>(emptyList())
        private set

    init {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener({
            val ctrl = controllerFuture.get()
            controller = ctrl

            ctrl.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = ctrl.duration.coerceAtLeast(0L)
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val track = trackByMediaId[mediaItem?.mediaId]
                    currentTrack = track
                    updatePlayerColors(track)
                    refreshUpNext()
                }

                override fun onRepeatModeChanged(exoRepeatMode: Int) {
                    repeatMode = when (exoRepeatMode) {
                        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                        else -> RepeatMode.OFF
                    }
                    refreshUpNext()
                }

                override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                    isShuffleEnabled = enabled
                    refreshUpNext()
                }

                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    refreshUpNext()
                }
            })

            durationMs = ctrl.duration.coerceAtLeast(0L)
            isPlaying = ctrl.isPlaying

            scope.launch {
                while (isActive) {
                    controller?.let {
                        if (it.isPlaying) {
                            currentPositionMs = it.currentPosition.coerceAtLeast(0L)
                        }
                    }
                    delay(500)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    fun playPlaylist(tracks: List<Track>, startTrack: Track) {
        val ctrl = controller ?: return
        trackByMediaId.clear()

        val mediaItems = tracks.map { track ->
            trackByMediaId[track.id.toString()] = track
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(Uri.parse(track.uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .build()
                )
                .build()
        }

        val startIndex = tracks.indexOf(startTrack).coerceAtLeast(0)
        currentTrack = tracks.getOrNull(startIndex)
        updatePlayerColors(currentTrack)

        ctrl.setMediaItems(mediaItems, startIndex, 0L)
        ctrl.prepare()
        ctrl.play()
        refreshUpNext()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun playNext() = controller?.seekToNext()
    fun playPrevious() = controller?.seekToPrevious()

    // Jump straight to a specific entry from the up-next popup.
    fun playFromQueue(entry: UpNextEntry) {
        val ctrl = controller ?: return
        ctrl.seekTo(entry.windowIndex, 0L)
        ctrl.play()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        currentPositionMs = positionMs
    }

    fun stopPlayback() {
        controller?.stop()
        controller?.clearMediaItems()
        currentTrack = null
        playerColors = null
        upNextTracks = emptyList()
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    // Walks the player's timeline forward from the current window, honoring
    // shuffle order and repeat mode, and resolves each window back to a Track
    // alongside the window index needed to jump to it directly.
    private fun refreshUpNext() {
        val ctrl = controller
        if (ctrl == null) {
            upNextTracks = emptyList()
            return
        }
        val timeline = ctrl.currentTimeline
        if (timeline.isEmpty) {
            upNextTracks = emptyList()
            return
        }

        val upcoming = mutableListOf<UpNextEntry>()
        val window = Timeline.Window()
        var index = ctrl.currentMediaItemIndex
        var guard = 0
        val maxToShow = 20

        while (guard < timeline.windowCount && upcoming.size < maxToShow) {
            index = timeline.getNextWindowIndex(index, ctrl.repeatMode, ctrl.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) break
            val mediaId = timeline.getWindow(index, window).mediaItem.mediaId
            trackByMediaId[mediaId]?.let { upcoming.add(UpNextEntry(index, it)) }
            guard++
        }

        upNextTracks = upcoming
    }

    private fun updatePlayerColors(track: Track?) {
        playerColors = null
        if (track == null || !track.hasCoverArt) return
        scope.launch {
            val bitmap = CoverArtCache.getFull(context, track.uri, track.hasCoverArt) ?: return@launch
            playerColors = withContext(Dispatchers.Default) { extractPlayerColors(bitmap) }
        }
    }

    private fun extractPlayerColors(bitmap: Bitmap): PlayerColors {
        val palette = Palette.from(bitmap).generate()
        val vibrant = palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.dominantSwatch
        val active = palette.darkVibrantSwatch ?: vibrant

        val mutedRaw = palette.mutedSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: vibrant?.rgb
            ?: android.graphics.Color.GRAY
        val dimmed = ColorUtils.blendARGB(mutedRaw, android.graphics.Color.BLACK, 0.35f)

        return PlayerColors(
            accent = Color(vibrant?.rgb ?: android.graphics.Color.WHITE),
            accentDim = Color(dimmed),
            active = Color(active?.rgb ?: (vibrant?.rgb ?: android.graphics.Color.GREEN))
        )
    }

    fun release() {
        scope.cancel()
        controller?.release()
        controller = null
    }
}