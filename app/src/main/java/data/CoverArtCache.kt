package com.example.dedsec_playerhack.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val THUMB_TARGET_PX = 120  // list rows, mini player, popups (compact = true)
private const val FULL_TARGET_PX = 400   // full player, big cover art (compact = false)

object CoverArtCache {

    // Split into two caches so small list-row thumbnails don't get evicted by
    // — or waste memory as — full-size decodes, and vice versa. Each gets its
    // own share of the memory budget; because thumbnails are much smaller,
    // the same budget holds far more of them, which is what actually stops
    // list scrolling from constantly re-decoding.
    val thumbCache: LruCache<String, Bitmap> by lazy { buildCache(fraction = 16) }
    val fullCache: LruCache<String, Bitmap> by lazy { buildCache(fraction = 16) }

    private fun buildCache(fraction: Int): LruCache<String, Bitmap> {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / fraction).toInt()
        return object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    // Shared across both caches: once we know a track has no embedded cover,
    // neither tier needs to touch MediaMetadataRetriever for it again.
    val noCoverKeys = HashSet<String>()

    suspend fun getThumb(context: Context, uri: String, hasCoverArt: Boolean): Bitmap? =
        getBitmap(thumbCache, THUMB_TARGET_PX, context, uri, hasCoverArt)

    suspend fun getFull(context: Context, uri: String, hasCoverArt: Boolean): Bitmap? =
        getBitmap(fullCache, FULL_TARGET_PX, context, uri, hasCoverArt)

    private suspend fun getBitmap(
        cache: LruCache<String, Bitmap>,
        targetPx: Int,
        context: Context,
        uri: String,
        hasCoverArt: Boolean
    ): Bitmap? {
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
                    while (maxDim / sampleSize > targetPx) {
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