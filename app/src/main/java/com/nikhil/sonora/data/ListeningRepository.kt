package com.nikhil.sonora.data

import com.nikhil.sonora.data.db.ListeningDao
import com.nikhil.sonora.data.db.PlayHistoryEntity
import com.nikhil.sonora.data.db.SavedSessionEntity
import com.nikhil.sonora.domain.PlayStat
import com.nikhil.sonora.domain.SavedSession
import com.nikhil.sonora.domain.decodeSongIds
import com.nikhil.sonora.domain.encodeSongIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Play history, play counts and the saved queue. */
class ListeningRepository(private val dao: ListeningDao) {

    val stats: Flow<List<PlayStat>> = dao.observeStats()
        .map { rows -> rows.map { PlayStat(it.songId, it.playCount, it.lastPlayedAt) } }

    suspend fun recordPlay(songId: Long) {
        dao.insertPlay(PlayHistoryEntity(songId = songId, playedAt = System.currentTimeMillis()))
    }

    suspend fun saveSession(session: SavedSession) {
        dao.saveSession(
            SavedSessionEntity(
                songIds = encodeSongIds(session.songIds),
                currentIndex = session.currentIndex,
                positionMs = session.positionMs,
                shuffleEnabled = session.shuffleEnabled,
                repeatMode = session.repeatMode,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun loadSession(): SavedSession? {
        val saved = dao.loadSession() ?: return null
        val ids = decodeSongIds(saved.songIds)
        if (ids.isEmpty()) return null
        return SavedSession(
            songIds = ids,
            currentIndex = saved.currentIndex,
            positionMs = saved.positionMs,
            shuffleEnabled = saved.shuffleEnabled,
            repeatMode = saved.repeatMode,
        )
    }
}
