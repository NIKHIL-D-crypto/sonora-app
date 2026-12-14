package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongQueryTest {

    private val songs = listOf(
        Song(id = 1, title = "Beta", artist = "Amy", album = "Alpha Album", durationMs = 100_000, dateAddedSec = 30),
        Song(id = 2, title = "alpha", artist = "Zoe", album = null, durationMs = 300_000, dateAddedSec = 10),
        Song(id = 3, title = "Gamma", artist = null, album = "Greatest Hits", durationMs = 200_000, dateAddedSec = 20),
    )

    private fun ids(query: String, order: SortOrder) =
        filterAndSort(songs, query, order).map { it.id }

    @Test
    fun blankQuery_returnsEverythingSortedByTitle() {
        assertEquals(listOf(2L, 1L, 3L), ids("", SortOrder.TITLE))
        assertEquals(listOf(2L, 1L, 3L), ids("   ", SortOrder.TITLE))
    }

    @Test
    fun search_matchesArtistIgnoringCase() {
        assertEquals(listOf(1L), ids("AMY", SortOrder.TITLE))
    }

    @Test
    fun search_matchesTitleOrAlbum() {
        assertEquals(listOf(2L, 1L), ids("alpha", SortOrder.TITLE))
    }

    @Test
    fun search_requiresEveryWord() {
        assertEquals(listOf(1L), ids("alpha amy", SortOrder.TITLE))
    }

    @Test
    fun search_withNoMatch_returnsEmpty() {
        assertTrue(ids("xyz", SortOrder.TITLE).isEmpty())
    }

    @Test
    fun sortByArtist_putsUnknownArtistLast() {
        assertEquals(listOf(1L, 2L, 3L), ids("", SortOrder.ARTIST))
    }

    @Test
    fun sortByAlbum_putsUnknownAlbumLast() {
        assertEquals(listOf(1L, 3L, 2L), ids("", SortOrder.ALBUM))
    }

    @Test
    fun sortByDuration_showsLongestFirst() {
        assertEquals(listOf(2L, 3L, 1L), ids("", SortOrder.DURATION))
    }

    @Test
    fun sortByRecentlyAdded_showsNewestFirst() {
        assertEquals(listOf(1L, 3L, 2L), ids("", SortOrder.RECENTLY_ADDED))
    }
}
