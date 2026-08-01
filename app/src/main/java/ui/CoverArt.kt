package com.example.dedsec_playerhack.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.dedsec_playerhack.data.CoverArtCache
import com.example.dedsec_playerhack.data.Track
import androidx.compose.foundation.layout.fillMaxSize

@Composable
fun TrackCoverArt(track: Track, modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current

    // compact rows (list items, mini player, popups) use the small thumb
    // cache; the full player uses the larger one — separate tiers so a
    // scrolling list doesn't evict full-size art, and vice versa.
    var bitmap by remember(track.uri, compact) {
        mutableStateOf(
            if (compact) CoverArtCache.thumbCache.get(track.uri)
            else CoverArtCache.fullCache.get(track.uri)
        )
    }

    LaunchedEffect(track.uri, compact) {
        if (bitmap == null) {
            bitmap = if (compact) {
                CoverArtCache.getThumb(context, track.uri, track.hasCoverArt)
            } else {
                CoverArtCache.getFull(context, track.uri, track.hasCoverArt)
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Album Cover",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (compact) {
            Text(text = "♫", style = MaterialTheme.typography.titleMedium, color = Color.White)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "::DEDSEC_AUDIO::", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                Text(text = "♫", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            }
        }
    }
}