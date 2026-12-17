package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseTest {

    private fun song(
        id: Long,
        title: String = "Song $id",
        artist: String? = null,
        album: String? = null,
        albumId: Long = 0L,
        track: Int = 0,
        folder: String? = null,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = 100_000L,
        albumId = albumId,
        track = track,
        folder = folder,
    )

    // ---- small helpers ----

    @Test
    fun trackNumber_dropsTheDiscNumber() {
        assertEquals(3, trackNumber(3))
        assertEquals(3, trackNumber(1003))
        assertEquals(0, trackNumber(0))
        assertEquals(0, trackNumber(-1))
    }

    @Test
    fun folderOf_returnsTheParentFolder() {
        assertEquals("/storage/emulated/0/Music/Rock", folderOf("/storage/emulated/0/Music/Rock/a.mp3"))
        assertNull(folderOf("a.mp3"))
        assertNull(folderOf("/a.mp3"))
        assertNull(folderOf(null))
    }

    // ---- albums ----

    @Test
    fun albums_groupByAlbumId_evenWithTheSameName() {
        val songs = listOf(
            song(1, album = "Greatest Hits", albumId = 10, artist = "A"),
            song(2, album = "Greatest Hits", albumId = 10, artist = "A"),
            song(3, album = "Greatest Hits", albumId = 11, artist = "B"),
        )
        val albums = buildAlbums(songs)
        assertEquals(2, albums.size)
        assertEquals(listOf(10L, 11L), albums.map { it.albumId })
        assertEquals(listOf(2, 1), albums.map { it.songCount })
    }

    @Test
    fun albums_withoutAlbumId_groupByName_ignoringCase() {
        val songs = listOf(
            song(1, album = "Same"),
            song(2, album = "same"),
        )
        val albums = buildAlbums(songs)
        assertEquals(1, albums.size)
        assertEquals(2, albums[0].songCount)
        assertEquals("Same", albums[0].title)
    }

    @Test
    fun albums_oneArtistIsShown_severalBecomeVariousArtists() {
        val single = buildAlbums(
            listOf(
                song(1, album = "Mix", albumId = 5, artist = "Amy"),
                song(2, album = "Mix", albumId = 5, artist = "amy"),
            ),
        ).single()
        assertEquals("Amy", single.artist)
        assertFalse(single.variousArtists)

        val various = buildAlbums(
            listOf(
                song(1, album = "Mix", albumId = 5, artist = "Amy"),
                song(2, album = "Mix", albumId = 5, artist = "Bob"),
            ),
        ).single()
        assertNull(various.artist)
        assertTrue(various.variousArtists)
    }

    @Test
    fun albums_areSortedByTitle_andUnknownComesLast() {
        val songs = listOf(
            song(1, album = "Zed", albumId = 1),
            song(2, album = null, albumId = 0),
            song(3, album = "alpha", albumId = 2),
        )
        assertEquals(listOf("alpha", "Zed", null), buildAlbums(songs).map { it.title })
    }

    @Test
    fun albumSongs_followTheTrackNumber_andSongsWithoutOneComeLast() {
        val songs = listOf(
            song(1, albumId = 5, track = 2),
            song(2, albumId = 5, track = 0),
            song(3, albumId = 5, track = 1),
            song(4, albumId = 6, track = 1),
        )
        assertEquals(listOf(3L, 1L, 2L), albumSongs(songs, "id:5").map { it.id })
    }

    // ---- artists ----

    @Test
    fun artists_mergeSpellingsOfCase_andCountAlbums() {
        val songs = listOf(
            song(1, artist = "Amy", album = "A1", albumId = 1),
            song(2, artist = "amy", album = "A1", albumId = 1),
            song(3, artist = "Amy", album = "A2", albumId = 2),
            song(4, artist = null),
            song(5, artist = "Bob"),
        )
        val artists = buildArtists(songs)
        assertEquals(listOf("Amy", "Bob", null), artists.map { it.name })
        assertEquals(3, artists[0].songCount)
        assertEquals(2, artists[0].albumCount)
        assertEquals(1, artists[2].songCount)
    }

    @Test
    fun artists_pictureComesFromASongThatHasAnAlbumId() {
        val songs = listOf(
            song(1, artist = "Amy", albumId = 0),
            song(2, artist = "Amy", albumId = 7),
        )
        val amy = buildArtists(songs).single()
        assertEquals(7L, amy.albumId)
        assertEquals(2L, amy.artSongId)
    }

    @Test
    fun artistSongs_areGroupedByAlbumThenTrack() {
        val songs = listOf(
            song(1, artist = "Amy", album = "A1", albumId = 1, track = 2),
            song(2, artist = "Amy", album = "A1", albumId = 1, track = 1),
            song(3, artist = "Amy", album = "A2", albumId = 2, track = 0),
            song(4, artist = "Bob", album = "A1", albumId = 1, track = 3),
        )
        val key = buildArtists(songs).first { it.name == "Amy" }.key
        assertEquals(listOf(2L, 1L, 3L), artistSongs(songs, key).map { it.id })
    }

    // ---- folders ----

    @Test
    fun folders_countSongs_sortByName_andSkipSongsWithoutAFolder() {
        val songs = listOf(
            song(1, folder = "/m/Rock"),
            song(2, folder = "/m/Rock"),
            song(3, folder = "/m/jazz"),
            song(4, folder = null),
        )
        val folders = buildFolders(songs)
        assertEquals(listOf("jazz", "Rock"), folders.map { it.name })
        assertEquals(listOf(1, 2), folders.map { it.songCount })
        assertEquals("/m/Rock", folders[1].path)
    }

    @Test
    fun folderSongs_areSortedByTitle() {
        val songs = listOf(
            song(1, title = "b", folder = "/m/Rock"),
            song(2, title = "A", folder = "/m/Rock"),
            song(3, title = "c", folder = "/m/Jazz"),
        )
        assertEquals(listOf(2L, 1L), folderSongs(songs, "/m/Rock").map { it.id })
    }
}
