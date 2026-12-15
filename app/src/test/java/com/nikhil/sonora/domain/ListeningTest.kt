package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningTest {

    private fun song(id: Long, durationMs: Long = 200_000L) =
        Song(id = id, title = "Song $id", artist = null, album = null, durationMs = durationMs)

    private val songsById = (1L..4L).map { song(it) }.associateBy { it.id }

    private fun session(ids: List<Long>, index: Int, positionMs: Long) =
        SavedSession(ids, index, positionMs, shuffleEnabled = false, repeatMode = 0)

    // ---- saved ids ----

    @Test
    fun songIds_roundTrip() {
        val ids = listOf(5L, 1L, 300L)
        assertEquals(ids, decodeSongIds(encodeSongIds(ids)))
    }

    @Test
    fun decodeSongIds_ignoresGarbageAndEmptyText() {
        assertEquals(emptyList<Long>(), decodeSongIds(""))
        assertEquals(listOf(1L, 3L), decodeSongIds("1,x, ,3"))
    }

    // ---- restoring the queue ----

    @Test
    fun restore_allSongsPresent_keepsIndexAndPosition() {
        val result = restoreQueue(session(listOf(1, 2, 3, 4), 2, 50_000L), songsById)!!
        assertEquals(listOf(1L, 2L, 3L, 4L), result.songs.map { it.id })
        assertEquals(2, result.startIndex)
        assertEquals(50_000L, result.positionMs)
    }

    @Test
    fun restore_earlierSongMissing_indexShifts() {
        val without1 = songsById - 1L
        val result = restoreQueue(session(listOf(1, 2, 3, 4), 2, 50_000L), without1)!!
        assertEquals(listOf(2L, 3L, 4L), result.songs.map { it.id })
        assertEquals(1, result.startIndex)
        assertEquals(3L, result.songs[result.startIndex].id)
        assertEquals(50_000L, result.positionMs)
    }

    @Test
    fun restore_currentSongMissing_startsAtNextSurvivorFromTheBeginning() {
        val without3 = songsById - 3L
        val result = restoreQueue(session(listOf(1, 2, 3, 4), 2, 50_000L), without3)!!
        assertEquals(listOf(1L, 2L, 4L), result.songs.map { it.id })
        assertEquals(4L, result.songs[result.startIndex].id)
        assertEquals(0L, result.positionMs)
    }

    @Test
    fun restore_lastSongMissing_startsAtLastSurvivor() {
        val without3 = songsById - 3L
        val result = restoreQueue(session(listOf(1, 2, 3), 2, 10_000L), without3)!!
        assertEquals(listOf(1L, 2L), result.songs.map { it.id })
        assertEquals(1, result.startIndex)
        assertEquals(0L, result.positionMs)
    }

    @Test
    fun restore_nothingLeft_returnsNull() {
        assertNull(restoreQueue(session(listOf(8, 9), 0, 0L), songsById))
    }

    @Test
    fun restore_positionNearTheEnd_restartsTheSong() {
        val result = restoreQueue(session(listOf(1, 2), 0, 199_500L), songsById)!!
        assertEquals(0L, result.positionMs)
    }

    // ---- counting plays ----

    @Test
    fun threshold_isThirtySecondsOrHalfOfAShortSong() {
        assertEquals(30_000L, playThresholdMs(200_000L))
        assertEquals(20_000L, playThresholdMs(40_000L))
        assertEquals(30_000L, playThresholdMs(0L))
    }

    @Test
    fun tracker_countsOnceAfterThreshold() {
        val tracker = PlayTracker()
        tracker.startSong(7L)
        assertNull(tracker.addListening(10_000L, 200_000L))
        assertNull(tracker.addListening(10_000L, 200_000L))
        assertEquals(7L, tracker.addListening(10_000L, 200_000L))
        assertNull(tracker.addListening(10_000L, 200_000L))
    }

    @Test
    fun tracker_startingTheSongAgainCountsAgain() {
        val tracker = PlayTracker()
        tracker.startSong(7L)
        assertEquals(7L, tracker.addListening(30_000L, 200_000L))
        tracker.startSong(7L)
        assertNull(tracker.addListening(29_000L, 200_000L))
        assertEquals(7L, tracker.addListening(1_000L, 200_000L))
    }

    @Test
    fun tracker_skippingEarlyDoesNotCount() {
        val tracker = PlayTracker()
        tracker.startSong(1L)
        assertNull(tracker.addListening(5_000L, 200_000L))
        tracker.startSong(2L)
        assertNull(tracker.addListening(5_000L, 200_000L))
    }

    @Test
    fun tracker_shortSongCountsAtHalf() {
        val tracker = PlayTracker()
        tracker.startSong(3L)
        assertNull(tracker.addListening(10_000L, 40_000L))
        assertEquals(3L, tracker.addListening(10_000L, 40_000L))
    }

    @Test
    fun tracker_withoutASongNeverCounts() {
        val tracker = PlayTracker()
        assertNull(tracker.addListening(60_000L, 200_000L))
        tracker.startSong(null)
        assertNull(tracker.addListening(60_000L, 200_000L))
    }

    // ---- Recently played / Most played ----

    @Test
    fun recentlyPlayed_newestFirst_skippingMissingSongs() {
        val stats = listOf(
            PlayStat(songId = 1, playCount = 9, lastPlayedAt = 100L),
            PlayStat(songId = 2, playCount = 1, lastPlayedAt = 300L),
            PlayStat(songId = 9, playCount = 5, lastPlayedAt = 400L),
            PlayStat(songId = 3, playCount = 2, lastPlayedAt = 200L),
        )
        assertEquals(listOf(2L, 3L, 1L), recentlyPlayed(stats, songsById).map { it.id })
    }

    @Test
    fun mostPlayed_highestCountFirst_tiesGoToMostRecent() {
        val stats = listOf(
            PlayStat(songId = 1, playCount = 3, lastPlayedAt = 100L),
            PlayStat(songId = 2, playCount = 5, lastPlayedAt = 50L),
            PlayStat(songId = 3, playCount = 3, lastPlayedAt = 200L),
            PlayStat(songId = 9, playCount = 99, lastPlayedAt = 10L),
        )
        assertEquals(listOf(2L, 3L, 1L), mostPlayed(stats, songsById).map { it.id })
    }

    @Test
    fun smartLists_respectTheLimit() {
        val stats = (1L..4L).map { PlayStat(it, playCount = 1, lastPlayedAt = it) }
        assertEquals(2, recentlyPlayed(stats, songsById, limit = 2).size)
        assertEquals(2, mostPlayed(stats, songsById, limit = 2).size)
    }
}
