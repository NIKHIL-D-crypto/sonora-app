package com.nikhil.sonora.data.art

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Hands cover pictures to the "now playing" notification and the lock screen.
 * Only this app can use it (it is not exported). Address: content://<AUTHORITY>/<albumId>/<songId>
 */
class ArtProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val context = context ?: throw FileNotFoundException("No context")
        val albumId = uri.pathSegments.getOrNull(0)?.toLongOrNull() ?: 0L
        val songId = uri.pathSegments.getOrNull(1)?.toLongOrNull() ?: 0L
        if (albumId <= 0L && songId <= 0L) throw FileNotFoundException("Bad picture address: $uri")

        val key = ArtKey(albumId, songId)
        val file = File(File(context.cacheDir, "art"), "${key.id}.jpg")
        if (!file.exists()) {
            val bitmap = ArtLoader.loadSync(context, key, NOTIFICATION_ART_PX)
                ?: throw FileNotFoundException("No picture for $uri")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = "image/jpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        const val AUTHORITY = "com.nikhil.sonora.art"
        private const val NOTIFICATION_ART_PX = 640

        fun uriFor(albumId: Long, songId: Long): Uri =
            Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(albumId.toString())
                .appendPath(songId.toString())
                .build()
    }
}
