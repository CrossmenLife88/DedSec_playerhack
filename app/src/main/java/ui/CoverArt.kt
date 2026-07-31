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
    var bitmap by remember(track.uri) { mutableStateOf(CoverArtCache.cache.get(track.uri)) }

    LaunchedEffect(track.uri) {
        if (bitmap == null) {
            bitmap = CoverArtCache.getBitmap(context, track.uri, track.hasCoverArt)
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