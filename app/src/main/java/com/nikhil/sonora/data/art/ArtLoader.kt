package com.nikhil.sonora.data.art

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.nikhil.sonora.domain.imageSampleSize
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Which cover picture to find. [albumId] is the MediaStore album (0 if unknown) and
 * [songId] is any song of it, used when the album has no picture of its own.
 */
data class ArtKey(val albumId: Long, val songId: Long) {
    /** Same for all songs of one album, so they share one cached picture. */
    val id: String get() = if (albumId > 0L) "a$albumId" else "s$songId"
}

/** Loads cover pictures from the phone and keeps recent ones in memory. */
object ArtLoader {

    private val cache = object : LruCache<String, Bitmap>(cacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Pictures that do not exist, so we do not look for them again and again.
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // At most a few pictures are decoded at the same time while scrolling fast.
    private val gate = Semaphore(4)

    private fun cacheBytes(): Int =
        (Runtime.getRuntime().maxMemory() / 16).toInt().coerceIn(4 * 1024 * 1024, 64 * 1024 * 1024)

    private fun cacheKey(key: ArtKey, px: Int) = "${key.id}@$px"

    /** The picture if it is already in memory, otherwise null. Safe to call from the UI thread. */
    fun peek(key: ArtKey, px: Int): Bitmap? = cache.get(cacheKey(key, px))

    suspend fun load(context: Context, key: ArtKey, px: Int): Bitmap? {
        peek(key, px)?.let { return it }
        if (cacheKey(key, px) in missing) return null
        return gate.withPermit {
            withContext(Dispatchers.IO) { loadSync(context, key, px) }
        }
    }

    /** Blocking version. Must not be called on the UI thread. */
    fun loadSync(context: Context, key: ArtKey, px: Int): Bitmap? {
        val ck = cacheKey(key, px)
        cache.get(ck)?.let { return it }
        if (ck in missing) return null

        val bitmap = decode(context.applicationContext, key, px)
        if (bitmap != null) cache.put(ck, bitmap) else missing.add(ck)
        return bitmap
    }

    private fun decode(context: Context, key: ArtKey, px: Int): Bitmap? {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: the system makes thumbnails of embedded and folder pictures.
            val sources = buildList<Uri> {
                if (key.albumId > 0L) {
                    add(ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, key.albumId))
                }
                if (key.songId > 0L) {
                    add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, key.songId))
                }
            }
            for (uri in sources) {
                try {
                    return resolver.loadThumbnail(uri, Size(px, px), null)
                } catch (e: Exception) {
                    // No picture here: try the next source.
                }
            }
            return null
        }

        // Android 8 and 9: the old album art table, then the picture embedded in the file.
        if (key.albumId > 0L) {
            try {
                val albumArt = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    key.albumId,
                )
                resolver.openInputStream(albumArt)?.use { stream ->
                    decodeSampled(stream.readBytes(), px)?.let { return it }
                }
            } catch (e: Exception) {
                // Fall through to the embedded picture.
            }
        }
        if (key.songId > 0L) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(
                    context,
                    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, key.songId),
                )
                val bytes = retriever.embeddedPicture
                if (bytes != null) return decodeSampled(bytes, px)
            } catch (e: Exception) {
                // Unreadable file: no picture.
            } finally {
                retriever.release()
            }
        }
        return null
    }

    private fun decodeSampled(bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = imageSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
