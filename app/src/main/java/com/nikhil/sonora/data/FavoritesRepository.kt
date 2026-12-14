package com.nikhil.sonora.data

import com.nikhil.sonora.data.db.FavoriteDao
import com.nikhil.sonora.data.db.FavoriteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoritesRepository(private val dao: FavoriteDao) {

    /** The ids of all favorite songs. Emits again whenever they change. */
    val favoriteIds: Flow<Set<Long>> = dao.observeIds().map { it.toSet() }

    suspend fun setFavorite(songId: Long, favorite: Boolean) {
        if (favorite) {
            dao.add(FavoriteEntity(songId = songId, addedAt = System.currentTimeMillis()))
        } else {
            dao.remove(songId)
        }
    }
}
