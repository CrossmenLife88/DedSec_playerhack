package com.example.dedsec_playerhack.data

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.documentfile.provider.DocumentFile
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "wma", "aiff", "aif", "alac", "ape", "dsf"
)

// How many files get their metadata read in parallel. Metadata reads are I/O
// bound (opening the file, seeking to tags), so running several at once is a
// big win — but too many at once thrashes the disk/content provider instead
// of helping, so it's capped rather than unbounded.
private const val PARALLEL_METADATA_READS = 6

class FolderImporter(private val context: Context) {

    // Now suspend + runs entirely off the main thread, with metadata reads
    // for individual files happening concurrently (bounded by a semaphore)
    // instead of one-by-one.
    suspend fun scanFolder(folderUri: Uri): List<ScannedTrack> = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, folderUri) ?: return@withContext emptyList()

        val audioFiles = rootDoc.listFiles().filter { file ->
            if (!file.isFile) return@filter false
            val mimeIsAudio = file.type?.startsWith("audio/") == true
            val extension = file.name?.substringAfterLast('.', "")?.lowercase() ?: ""
            mimeIsAudio || extension in AUDIO_EXTENSIONS
        }

        val semaphore = Semaphore(PARALLEL_METADATA_READS)

        coroutineScope {
            audioFiles.map { file ->
                async {
                    semaphore.withPermit { readTrackMetadata(file) }
                }
            }.awaitAll()
        }
    }

    private fun readTrackMetadata(file: DocumentFile): ScannedTrack {
        val fallbackTitle = file.name?.substringBeforeLast(".") ?: "Unknown"
        var title = fallbackTitle
        var artist: String? = null
        var durationMs = 0L
        var hasCover = false

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, file.uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            hasCover = retriever.embeddedPicture != null
        } catch (e: Exception) {
            // Метаданные не прочитались — трек всё равно добавляем, просто с именем файла вместо тегов
        } finally {
            retriever.release()
        }

        return ScannedTrack(
            uri = file.uri.toString(),
            title = title,
            artist = artist,
            durationMs = durationMs,
            hasCoverArt = hasCover
        )
    }
}

data class ScannedTrack(
    val uri: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val hasCoverArt: Boolean
)