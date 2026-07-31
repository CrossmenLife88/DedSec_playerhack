package com.example.dedsec_playerhack.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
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
                }

                override fun onRepeatModeChanged(exoRepeatMode: Int) {
                    repeatMode = when (exoRepeatMode) {
                        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                        else -> RepeatMode.OFF
                    }
                }

                override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                    isShuffleEnabled = enabled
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
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun playNext() = controller?.seekToNext()
    fun playPrevious() = controller?.seekToPrevious()

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        currentPositionMs = positionMs
    }

    fun stopPlayback() {
        controller?.stop()
        controller?.clearMediaItems()
        currentTrack = null
        playerColors = null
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

    private fun updatePlayerColors(track: Track?) {
        playerColors = null
        if (track == null || !track.hasCoverArt) return
        scope.launch {
            val bitmap = CoverArtCache.getBitmap(context, track.uri, track.hasCoverArt) ?: return@launch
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