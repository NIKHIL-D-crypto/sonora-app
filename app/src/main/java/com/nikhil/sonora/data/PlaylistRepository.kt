package com.nikhil.sonora.data

import androidx.room.withTransaction
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.data.db.PlaylistEntity
import com.nikhil.sonora.data.db.PlaylistSongEntity
import com.nikhil.sonora.domain.Playlist
import com.nikhil.sonora.domain.PlaylistEntry
import com.nikhil.sonora.domain.cleanPlaylistName
import com.nikhil.sonora.domain.songIdsToAppend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlaylistRepository(private val db: AppDatabase) {

    private val dao = db.playlistDao()

    val playlists: Flow<List<Playlist>> = dao.observePlaylists()
        .map { list -> list.map { Playlist(it.id, it.name) } }

    val entries: Flow<List<PlaylistEntry>> = dao.observeEntries()
        .map { list -> list.map { PlaylistEntry(it.playlistId, it.songId, it.position) } }

    /** Creates a playlist, optionally with first songs. Returns its id, or null for a blank name. */
    suspend fun create(name: String, songIds: List<Long> = emptyList()): Long? {
        val cleaned = cleanPlaylistName(name) ?: return null
        return db.withTransaction {
            val id = dao.insertPlaylist(
                PlaylistEntity(name = cleaned, createdAt = System.currentTimeMillis()),
            )
            append(id, songIds)
            id
        }
    }

    suspend fun rename(playlistId: Long, name: String) {
        val cleaned = cleanPlaylistName(name) ?: return
        dao.rename(playlistId, cleaned)
    }

    suspend fun delete(playlistId: Long) = dao.delete(playlistId)

    /** Adds songs at the end. Songs already in the playlist are skipped. Returns how many were added. */
    suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int =
        db.withTransaction { append(playlistId, songIds) }

    suspend fun removeSong(playlistId: Long, songId: Long) = dao.removeSong(playlistId, songId)

    private suspend fun append(playlistId: Long, songIds: List<Long>): Int {
        val toAdd = songIdsToAppend(dao.songIdsIn(playlistId), songIds)
        if (toAdd.isEmpty()) return 0
        val start = dao.maxPosition(playlistId) + 1
        val now = System.currentTimeMillis()
        dao.insertEntries(
            toAdd.mapIndexed { index, songId ->
                PlaylistSongEntity(
                    playlistId = playlistId,
                    songId = songId,
                    position = start + index,
                    addedAt = now,
                )
            },
        )
        return toAdd.size
    }
}
