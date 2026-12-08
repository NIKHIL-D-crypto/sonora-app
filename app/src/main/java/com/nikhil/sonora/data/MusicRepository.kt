package com.nikhil.sonora.data

import android.content.Context
import android.provider.MediaStore
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.cleanMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the device's music library through MediaStore. */
class MusicRepository(context: Context) {

    private val contentResolver = context.applicationContext.contentResolver

    suspend fun loadSongs(): List<Song> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        // IS_MUSIC skips ringtones, alarms and notification sounds.
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        val songs = ArrayList<Song>()
        contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val fileName = cursor.getString(nameColumn).orEmpty()
                songs += Song(
                    id = cursor.getLong(idColumn),
                    title = cursor.getString(titleColumn).cleanMetadata()
                        ?: fileName.substringBeforeLast('.'),
                    artist = cursor.getString(artistColumn).cleanMetadata(),
                    album = cursor.getString(albumColumn).cleanMetadata(),
                    durationMs = cursor.getLong(durationColumn),
                )
            }
        }
        songs.sortedBy { it.title.lowercase() }
    }
}
