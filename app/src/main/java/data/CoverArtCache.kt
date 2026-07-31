package com.example.dedsec_playerhack.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TARGET_COVER_PX = 400

object CoverArtCache {
    val cache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
        object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }
    val noCoverKeys = HashSet<String>()

    suspend fun getBitmap(context: Context, uri: String, hasCoverArt: Boolean): Bitmap? {
        cache.get(uri)?.let { return it }
        if (!hasCoverArt || noCoverKeys.contains(uri) || uri.isBlank()) return null

        return withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            val bitmap = try {
                retriever.setDataSource(context, Uri.parse(uri))
                val bytes = retriever.embeddedPicture
                if (bytes == null) {
                    null
                } else {
                    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

                    var sampleSize = 1
                    val maxDim = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
                    while (maxDim / sampleSize > TARGET_COVER_PX) {
                        sampleSize *= 2
                    }

                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                }
            } catch (e: Exception) {
                null
            } finally {
                retriever.release()
            }

            if (bitmap != null) cache.put(uri, bitmap) else noCoverKeys.add(uri)
            bitmap
        }
    }
}