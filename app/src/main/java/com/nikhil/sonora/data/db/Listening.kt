package com.nikhil.sonora.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** One row per play (a song listened to long enough). Counts are derived from these rows. */
@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val playedAt: Long,
)

/** The last queue, so the app can pick up where you left off. Always a single row with id 0. */
@Entity(tableName = "saved_session")
data class SavedSessionEntity(
    @PrimaryKey val id: Int = 0,
    val songIds: String,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
    val updatedAt: Long,
)

/** Result row of the play statistics query. Not a table. */
data class PlayStatRow(
    val songId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
)

@Dao
interface ListeningDao {

    @Insert
    suspend fun insertPlay(play: PlayHistoryEntity)

    @Query(
        "SELECT songId, COUNT(*) AS playCount, MAX(playedAt) AS lastPlayedAt " +
            "FROM play_history GROUP BY songId",
    )
    fun observeStats(): Flow<List<PlayStatRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: SavedSessionEntity)

    @Query("SELECT * FROM saved_session WHERE id = 0")
    suspend fun loadSession(): SavedSessionEntity?
}
