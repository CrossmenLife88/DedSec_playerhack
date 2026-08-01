package com.example.dedsec_playerhack.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.dedsec_playerhack.data.displayTitle
import com.example.dedsec_playerhack.player.AudioVisualizerData
import com.example.dedsec_playerhack.player.PlayerManager
import com.example.dedsec_playerhack.player.RepeatMode
import com.example.dedsec_playerhack.player.UpNextEntry
import java.util.Locale
import java.util.Random

@Composable
fun PixelWaveformSeekBar(
    trackId: Long,
    currentPositionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    barCount: Int = 90,
    waveHeight: Dp = 48.dp,
    playedColor: Color = Color.White,
    unplayedColor: Color = Color(0xFF444444)
) {
    val heights = remember(trackId) {
        val random = Random(trackId)
        List(barCount) {
            val noise = random.nextFloat()
            (noise * 0.85f + 0.15f).coerceIn(0.15f, 1.0f)
        }
    }

    val progress = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(waveHeight)
            .pointerInput(trackId, durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0) {
                        val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((fraction * durationMs).toLong())
                    }
                }
            }
            .pointerInput(trackId, durationMs) {
                detectHorizontalDragGestures { change, _ ->
                    if (durationMs > 0) {
                        val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        onSeek((fraction * durationMs).toLong())
                    }
                }
            }
    ) {
        val width = size.width
        val height = size.height
        val barWidth = width / barCount
        val gap = 1.dp.toPx()

        heights.forEachIndexed { index, heightFactor ->
            val left = index * barWidth + gap / 2
            val barWidthActual = (barWidth - gap).coerceAtLeast(1f)
            val barHeight = height * heightFactor
            val top = (height - barHeight) / 2

            val barProgressFraction = (index.toFloat() + 0.5f) / barCount.toFloat()
            val color = if (barProgressFraction <= progress) playedColor else unplayedColor

            drawRect(color = color, topLeft = Offset(left, top), size = Size(barWidthActual, barHeight))
        }
    }
}

// cava-style reactive bars. Reads the live analysis from AudioVisualizerData;
// when not playing, renders flat (no frozen last-frame ghosting).
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier,
    barHeight: Dp = 28.dp
) {
    val levels by AudioVisualizerData.barLevels

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(Color.Transparent)
    ) {
        val activeLevels = if (isPlaying) levels else FloatArray(levels.size)
        val barCount = activeLevels.size
        if (barCount == 0) return@Canvas

        val width = size.width
        val height = size.height
        val barWidth = width / barCount
        val gap = 2.dp.toPx()

        activeLevels.forEachIndexed { index, level ->
            val left = index * barWidth + gap / 2
            val barWidthActual = (barWidth - gap).coerceAtLeast(1f)
            val barH = (height * level).coerceAtLeast(2f)
            val top = height - barH
            drawRect(color = barColor, topLeft = Offset(left, top), size = Size(barWidthActual, barH))
        }
    }
}

@Composable
fun MiniPlayer(
    playerManager: PlayerManager,
    onExpand: () -> Unit,
    showRemainingTime: Boolean = false,
    showEqualizer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val track = playerManager.currentTrack ?: return
    val duration = playerManager.durationMs.coerceAtLeast(1L)
    val position = playerManager.currentPositionMs.coerceIn(0L, duration)
    val colors = playerManager.playerColors
    val cAccent = colors?.accent ?: Color.White
    val cDim = colors?.accentDim ?: Color.Gray

    Column(modifier = modifier.fillMaxWidth()) {
        if (showEqualizer) {
            EqualizerBars(
                isPlaying = playerManager.isPlaying,
                barColor = cAccent,
                barHeight = 20.dp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .border(1.dp, Color.White)
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount < -15) onExpand()
                    }
                }
                .clickable { onExpand() }
                .padding(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.size(28.dp)) {
                            TrackCoverArt(track = track, modifier = Modifier.fillMaxSize(), compact = true)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = track.displayTitle, style = MaterialTheme.typography.bodyMedium, color = cAccent, maxLines = 1)
                            Text(
                                text = if (track.artist.isNullOrBlank()) "UNKNOWN_ARTIST" else track.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = cDim,
                                maxLines = 1
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (playerManager.isPlaying) "[❚❚]" else "[►]",
                            color = cAccent,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .clickable { playerManager.togglePlayPause() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "[>>]",
                            color = cAccent,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .clickable { playerManager.playNext() }
                                .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                PixelWaveformSeekBar(
                    trackId = track.id,
                    currentPositionMs = position,
                    durationMs = duration,
                    onSeek = { playerManager.seekTo(it) },
                    barCount = 70,
                    waveHeight = 16.dp,
                    playedColor = cAccent
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = formatTime(position), color = cAccent, style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = if (showRemainingTime) formatRemainingTime(duration - position) else formatTime(duration),
                        color = cDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
fun FullPlayerScreen(
    playerManager: PlayerManager,
    showRemainingTime: Boolean,
    onToggleShowRemainingTime: () -> Unit,
    onPropertiesClick: () -> Unit,
    onClose: () -> Unit
) {
    val track = playerManager.currentTrack ?: return
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val colors = playerManager.playerColors
    val cAccent = colors?.accent ?: Color.White
    val cDim = colors?.accentDim ?: Color.Gray

    var showQueuePopup by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount -> if (dragAmount > 20) onClose() }
            }
            .padding(if (isLandscape) 12.dp else 20.dp)
    ) {
        if (isLandscape) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = ">> PLAYER_CONTROL.SYS", style = MaterialTheme.typography.titleMedium, color = cAccent)
                    Text(
                        text = "[X]",
                        style = MaterialTheme.typography.titleMedium,
                        color = cAccent,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Box(
                        modifier = Modifier.size(130.dp).border(1.dp, Color.White).background(Color.DarkGray),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackCoverArt(track = track, modifier = Modifier.fillMaxSize())
                        Text(
                            text = "[...]",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.TopEnd).clickable { onPropertiesClick() }.padding(4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = track.displayTitle, style = MaterialTheme.typography.titleMedium, color = cAccent, maxLines = 1)
                            Text(
                                text = if (track.artist.isNullOrBlank()) "UNKNOWN_ARTIST" else track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = cDim,
                                maxLines = 1
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            val duration = playerManager.durationMs.coerceAtLeast(1L)
                            val position = playerManager.currentPositionMs.coerceIn(0L, duration)

                            PixelWaveformSeekBar(
                                trackId = track.id,
                                currentPositionMs = position,
                                durationMs = duration,
                                onSeek = { playerManager.seekTo(it) },
                                playedColor = cAccent
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = formatTime(position), color = cAccent, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = if (showRemainingTime) formatRemainingTime(duration - position) else formatTime(duration),
                                    color = cDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.clickable { onToggleShowRemainingTime() }.padding(vertical = 2.dp, horizontal = 4.dp)
                                )
                            }
                        }

                        ShuffleRepeatRow(playerManager, cAccent)

                        NextTrackLine(
                            upNext = playerManager.upNextTracks,
                            dimColor = cDim,
                            onClick = { showQueuePopup = true }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "[<<]", style = MaterialTheme.typography.titleLarge, color = cAccent,
                                modifier = Modifier.clickable { playerManager.playPrevious() }.padding(8.dp)
                            )
                            Text(
                                text = if (playerManager.isPlaying) "[❚❚]" else "[►]",
                                style = MaterialTheme.typography.titleLarge, color = cAccent,
                                modifier = Modifier.clickable { playerManager.togglePlayPause() }.padding(8.dp)
                            )
                            Text(
                                text = "[>>]", style = MaterialTheme.typography.titleLarge, color = cAccent,
                                modifier = Modifier.clickable { playerManager.playNext() }.padding(8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        EqualizerBars(
                            isPlaying = playerManager.isPlaying,
                            barColor = cAccent,
                            barHeight = 24.dp
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = ">> PLAYER_CONTROL.SYS", style = MaterialTheme.typography.titleLarge, color = cAccent)
                    Text(
                        text = "[X]", style = MaterialTheme.typography.titleMedium, color = cAccent,
                        modifier = Modifier.clickable { onClose() }.padding(8.dp)
                    )
                }

                Box(
                    modifier = Modifier.size(280.dp).border(1.dp, Color.White).background(Color.DarkGray),
                    contentAlignment = Alignment.Center
                ) {
                    TrackCoverArt(track = track, modifier = Modifier.fillMaxSize())
                    Text(
                        text = "[...]",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).clickable { onPropertiesClick() }.padding(6.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = track.displayTitle, style = MaterialTheme.typography.headlineSmall, color = cAccent, maxLines = 2)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (track.artist.isNullOrBlank()) "UNKNOWN_ARTIST" else track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cDim
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    val duration = playerManager.durationMs.coerceAtLeast(1L)
                    val position = playerManager.currentPositionMs.coerceIn(0L, duration)

                    PixelWaveformSeekBar(
                        trackId = track.id,
                        currentPositionMs = position,
                        durationMs = duration,
                        onSeek = { playerManager.seekTo(it) },
                        playedColor = cAccent
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = formatTime(position), color = cAccent, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = if (showRemainingTime) formatRemainingTime(duration - position) else formatTime(duration),
                            color = cDim,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable { onToggleShowRemainingTime() }.padding(vertical = 2.dp, horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    ShuffleRepeatRow(playerManager, cAccent)

                    Spacer(modifier = Modifier.height(4.dp))
                    NextTrackLine(
                        upNext = playerManager.upNextTracks,
                        dimColor = cDim,
                        onClick = { showQueuePopup = true }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[<<]", style = MaterialTheme.typography.headlineMedium, color = cAccent,
                        modifier = Modifier.clickable { playerManager.playPrevious() }.padding(12.dp)
                    )
                    Text(
                        text = if (playerManager.isPlaying) "[❚❚]" else "[►]",
                        style = MaterialTheme.typography.headlineMedium, color = cAccent,
                        modifier = Modifier.clickable { playerManager.togglePlayPause() }.padding(12.dp)
                    )
                    Text(
                        text = "[>>]", style = MaterialTheme.typography.headlineMedium, color = cAccent,
                        modifier = Modifier.clickable { playerManager.playNext() }.padding(12.dp)
                    )
                }

                EqualizerBars(
                    isPlaying = playerManager.isPlaying,
                    barColor = cAccent,
                    barHeight = 32.dp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }

        if (showQueuePopup) {
            UpNextPopup(
                entries = playerManager.upNextTracks,
                cAccent = cAccent,
                cDim = cDim,
                onSelect = { entry ->
                    playerManager.playFromQueue(entry)
                    showQueuePopup = false
                },
                onDismiss = { showQueuePopup = false }
            )
        }
    }
}

@Composable
private fun ShuffleRepeatRow(playerManager: PlayerManager, activeColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "[⇄]",
            style = MaterialTheme.typography.titleMedium,
            color = if (playerManager.isShuffleEnabled) activeColor else Color.White,
            modifier = Modifier.clickable { playerManager.toggleShuffle() }.padding(8.dp)
        )
        Text(
            text = when (playerManager.repeatMode) {
                RepeatMode.OFF -> "[↻]"
                RepeatMode.ALL -> "[↻]"
                RepeatMode.ONE -> "[↻1]"
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (playerManager.repeatMode == RepeatMode.OFF) Color.White else activeColor,
            modifier = Modifier.clickable { playerManager.cycleRepeatMode() }.padding(8.dp)
        )
    }
}

@Composable
private fun NextTrackLine(
    upNext: List<UpNextEntry>,
    dimColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val next = upNext.firstOrNull() ?: return

    Text(
        text = "[>>NEXT] ${next.track.displayTitle}",
        style = MaterialTheme.typography.labelSmall,
        color = dimColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
private fun UpNextPopup(
    entries: List<UpNextEntry>,
    cAccent: Color,
    cDim: Color,
    onSelect: (UpNextEntry) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDismiss() }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(320.dp)
                .heightIn(max = 520.dp)
                .border(1.dp, cAccent)
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { }
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ">> UP_NEXT.SYS",
                        style = MaterialTheme.typography.titleMedium,
                        color = cAccent
                    )
                    Text(
                        text = "[X]",
                        color = cAccent,
                        modifier = Modifier.clickable { onDismiss() }.padding(4.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (entries.isEmpty()) {
                    Text(
                        text = "[SYSTEM] >> Queue is empty.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cDim
                    )
                } else {
                    LazyColumn {
                        items(entries, key = { it.windowIndex }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(entry) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f))
                                        .background(Color.DarkGray)
                                ) {
                                    TrackCoverArt(track = entry.track, modifier = Modifier.fillMaxSize(), compact = true)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = entry.track.displayTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = cAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

private fun formatRemainingTime(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "-%02d:%02d", minutes, seconds)
}