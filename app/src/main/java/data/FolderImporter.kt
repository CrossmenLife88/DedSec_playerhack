package com.example.dedsec_playerhack.data

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.documentfile.provider.DocumentFile
import android.net.Uri

private val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "wma", "aiff", "aif", "alac", "ape", "dsf"
)

class FolderImporter(private val context: Context) {

    fun scanFolder(folderUri: Uri): List<ScannedTrack> {
        val rootDoc = DocumentFile.fromTreeUri(context, folderUri) ?: return emptyList()
        val result = mutableListOf<ScannedTrack>()

        val audioFiles = rootDoc.listFiles().filter { file ->
            if (!file.isFile) return@filter false
            val mimeIsAudio = file.type?.startsWith("audio/") == true
            val extension = file.name?.substringAfterLast('.', "")?.lowercase() ?: ""
            mimeIsAudio || extension in AUDIO_EXTENSIONS
        }

        for (file in audioFiles) {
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

            result.add(
                ScannedTrack(
                    uri = file.uri.toString(),
                    title = title,
                    artist = artist,
                    durationMs = durationMs,
                    hasCoverArt = hasCover
                )
            )
        }

        return result
    }
}

data class ScannedTrack(
    val uri: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val hasCoverArt: Boolean
)