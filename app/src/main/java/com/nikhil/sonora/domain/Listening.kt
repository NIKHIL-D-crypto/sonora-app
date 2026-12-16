package com.nikhil.sonora.domain

/** A song counts as played after this much listening (or half the song, if that is shorter). */
const val PLAY_COUNT_THRESHOLD_MS = 15_000L

/** A saved position this close to the end of a song restarts the song instead. */
const val RESTART_IF_WITHIN_END_MS = 1_000L

/** How many songs the Recently played and Most played lists show. */
const val SMART_LIST_LIMIT = 50

data class PlayStat(val songId: Long, val playCount: Int, val lastPlayedAt: Long)

data class SavedSession(
    val songIds: List<Long>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

data class RestoredQueue(val songs: List<Song>, val startIndex: Int, val positionMs: Long)

fun encodeSongIds(ids: List<Long>): String = ids.joinToString(",")

fun decodeSongIds(text: String): List<Long> =
    text.split(",").mapNotNull { it.trim().toLongOrNull() }

/**
 * Rebuilds a saved queue from the songs that still exist. If the saved song is gone,
 * playback starts at the next surviving song from the beginning.
 * Returns null if none of the saved songs exist any more.
 */
fun restoreQueue(session: SavedSession, songsById: Map<Long, Song>): RestoredQueue? {
    val songs = mutableListOf<Song>()
    var exactIndex = -1
    var keptBeforeCurrent = 0
    session.songIds.forEachIndexed { index, id ->
        val song = songsById[id] ?: return@forEachIndexed
        if (index == session.currentIndex) exactIndex = songs.size
        if (index < session.currentIndex) keptBeforeCurrent++
        songs.add(song)
    }
    if (songs.isEmpty()) return null

    if (exactIndex < 0) {
        return RestoredQueue(songs, keptBeforeCurrent.coerceAtMost(songs.lastIndex), 0L)
    }
    val position = session.positionMs
    val usable = position > 0L && position < songs[exactIndex].durationMs - RESTART_IF_WITHIN_END_MS
    return RestoredQueue(songs, exactIndex, if (usable) position else 0L)
}

fun playThresholdMs(durationMs: Long): Long =
    if (durationMs <= 0L) {
        PLAY_COUNT_THRESHOLD_MS
    } else {
        minOf(PLAY_COUNT_THRESHOLD_MS, durationMs / 2).coerceAtLeast(1L)
    }

/** Decides when the current song has been listened to long enough to count as a play. */
class PlayTracker {
    private var songId: Long? = null
    private var listenedMs = 0L
    private var counted = false

    /** Call when the current song changes (or starts again). */
    fun startSong(id: Long?) {
        songId = id
        listenedMs = 0L
        counted = false
    }

    /** Adds listening time. Returns the song id exactly once, when it counts as played. */
    fun addListening(elapsedMs: Long, durationMs: Long): Long? {
        val id = songId ?: return null
        if (counted) return null
        listenedMs += elapsedMs
        if (listenedMs < playThresholdMs(durationMs)) return null
        counted = true
        return id
    }
}

/** Songs that still exist, most recently played first. */
fun recentlyPlayed(
    stats: List<PlayStat>,
    songsById: Map<Long, Song>,
    limit: Int = SMART_LIST_LIMIT,
): List<Song> =
    stats
        .sortedByDescending { it.lastPlayedAt }
        .mapNotNull { songsById[it.songId] }
        .take(limit)

/** Songs that still exist, most plays first. Ties go to the more recently played. */
fun mostPlayed(
    stats: List<PlayStat>,
    songsById: Map<Long, Song>,
    limit: Int = SMART_LIST_LIMIT,
): List<Song> =
    stats
        .sortedWith(
            compareByDescending<PlayStat> { it.playCount }
                .thenByDescending { it.lastPlayedAt },
        )
        .mapNotNull { songsById[it.songId] }
        .take(limit)
