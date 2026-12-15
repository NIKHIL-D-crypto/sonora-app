package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTest {

    private fun song(id: Long) =
        Song(id = id, title = "Song $id", artist = null, album = null, durationMs = 60_000L)

    @Test
    fun cleanName_trimsAndCollapsesSpaces() {
        assertEquals("My mix", cleanPlaylistName("  My   mix  "))
    }

    @Test
    fun cleanName_rejectsBlank() {
        assertNull(cleanPlaylistName(""))
        assertNull(cleanPlaylistName("    "))
    }

    @Test
    fun cleanName_isCutToMaxLength() {
        val name = cleanPlaylistName("a".repeat(100))!!
        assertEquals(MAX_PLAYLIST_NAME_LENGTH, name.length)
    }

    @Test
    fun cleanName_leavesNoTrailingSpaceAfterCutting() {
        val raw = "a".repeat(MAX_PLAYLIST_NAME_LENGTH - 1) + " b"
        assertEquals("a".repeat(MAX_PLAYLIST_NAME_LENGTH - 1), cleanPlaylistName(raw))
    }

    @Test
    fun songIdsToAppend_skipsExistingAndRepeats() {
        assertEquals(listOf(3L, 4L), songIdsToAppend(listOf(1L, 2L), listOf(2L, 3L, 3L, 4L)))
    }

    @Test
    fun songIdsToAppend_keepsOrderForEmptyPlaylist() {
        assertEquals(listOf(5L, 1L, 3L), songIdsToAppend(emptyList(), listOf(5L, 1L, 5L, 3L)))
    }

    @Test
    fun songsInPlaylist_followsPositionAndSkipsMissingSongs() {
        val entries = listOf(
            PlaylistEntry(playlistId = 1, songId = 10, position = 1),
            PlaylistEntry(playlistId = 1, songId = 11, position = 0),
            PlaylistEntry(playlistId = 2, songId = 12, position = 0),
            PlaylistEntry(playlistId = 1, songId = 13, position = 2),
        )
        val songsById = listOf(song(10), song(11), song(12)).associateBy { it.id }

        val result = songsInPlaylist(entries, playlistId = 1, songsById = songsById)

        assertEquals(listOf(11L, 10L), result.map { it.id })
    }

    @Test
    fun songsInPlaylist_unknownPlaylistIsEmpty() {
        val songsById = listOf(song(10)).associateBy { it.id }
        assertTrue(songsInPlaylist(emptyList(), playlistId = 9, songsById = songsById).isEmpty())
    }

    @Test
    fun summaries_countOnlySongsThatStillExist() {
        val playlists = listOf(Playlist(1, "A"), Playlist(2, "B"), Playlist(3, "C"))
        val entries = listOf(
            PlaylistEntry(playlistId = 1, songId = 10, position = 0),
            PlaylistEntry(playlistId = 1, songId = 11, position = 1),
            PlaylistEntry(playlistId = 1, songId = 13, position = 2),
            PlaylistEntry(playlistId = 2, songId = 12, position = 0),
        )

        val result = buildPlaylistSummaries(playlists, entries, availableSongIds = setOf(10L, 11L, 12L))

        assertEquals(listOf(2, 1, 0), result.map { it.songCount })
        assertEquals(listOf("A", "B", "C"), result.map { it.name })
    }
}
