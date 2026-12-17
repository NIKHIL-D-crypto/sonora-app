package com.nikhil.sonora.data

import android.content.Context
import android.provider.MediaStore
import com.nikhil.sonora.domain.MusicFilter
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.cleanMetadata
import com.nikhil.sonora.domain.folderOf
import com.nikhil.sonora.domain.trackNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the device's music library through MediaStore. */
class MusicRepository(context: Context) {

    private val contentResolver = context.applicationContext.contentResolver

    // DATA (the file path) is deprecated on newer Android but still readable.
    // We use it to recognise non-music folders and to group songs by folder.
    @Suppress("DEPRECATION")
    suspend fun loadSongs(): List<Song> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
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
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val trackColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

            while (cursor.moveToNext()) {
                val durationMs = cursor.getLong(durationColumn)
                val path = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                if (!MusicFilter.isLikelyMusic(path, durationMs)) continue

                val fileName = cursor.getString(nameColumn).orEmpty()
                songs += Song(
                    id = cursor.getLong(idColumn),
                    title = cursor.getString(titleColumn).cleanMetadata()
                        ?: fileName.substringBeforeLast('.'),
                    artist = cursor.getString(artistColumn).cleanMetadata(),
                    album = cursor.getString(albumColumn).cleanMetadata(),
                    durationMs = durationMs,
                    dateAddedSec = cursor.getLong(addedColumn),
                    albumId = cursor.getLong(albumIdColumn),
                    track = trackNumber(cursor.getInt(trackColumn)),
                    folder = folderOf(path),
                )
            }
        }
        // Sorting and searching happen in the ViewModel, so return the raw list.
        songs
    }
}
