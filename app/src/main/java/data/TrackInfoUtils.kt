package com.example.dedsec_playerhack.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

data class ExtendedTrackInfo(
    val fileName: String?,
    val fileSizeBytes: Long?,
    val album: String?,
    val genre: String?,
    val year: String?,
    val composer: String?,
    val bitrate: String?,
    val mimeType: String?
)

fun getExtendedTrackInfo(context: Context, uriString: String): ExtendedTrackInfo {
    val uri = Uri.parse(uriString)
    var album: String? = null
    var genre: String? = null
    var year: String? = null
    var composer: String? = null
    var bitrate: String? = null
    var mime: String? = null

    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
        genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
        year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
        composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
        mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        val bitrateRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
        bitrate = bitrateRaw?.toLongOrNull()?.let { "${it / 1000} kbps" }
    } catch (e: Exception) {
        // не критично — покажем то, что смогли достать
    } finally {
        retriever.release()
    }

    var fileName: String? = null
    var fileSize: Long? = null
    try {
        val doc = DocumentFile.fromSingleUri(context, uri)
        fileName = doc?.name
        fileSize = doc?.length()
    } catch (e: Exception) {
        // не критично
    }

    return ExtendedTrackInfo(fileName, fileSize, album, genre, year, composer, bitrate, mime)
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null) return "UNKNOWN"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format("%.2f MB", mb)
}