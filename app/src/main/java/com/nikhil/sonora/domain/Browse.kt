package com.nikhil.sonora.domain

/** One album in the Albums list. [title] is null for songs without an album tag. */
data class AlbumSummary(
    val key: String,
    val title: String?,
    /** The artist when all songs share one, otherwise null (see [variousArtists]). */
    val artist: String?,
    val variousArtists: Boolean,
    val songCount: Int,
    val albumId: Long,
    /** A song of this album, used to find the cover picture. */
    val artSongId: Long,
)

/** One artist in the Artists list. [name] is null for songs without an artist tag. */
data class ArtistSummary(
    val key: String,
    val name: String?,
    val songCount: Int,
    val albumCount: Int,
    val albumId: Long,
    val artSongId: Long,
)

data class FolderSummary(val path: String, val name: String, val songCount: Int)

private const val UNKNOWN_KEY = "unknown"

/** MediaStore stores the disc number in the thousands (1003 = disc 1, track 3). */
fun trackNumber(raw: Int): Int = if (raw < 0) 0 else raw % 1000

/** The folder part of a file path, or null if there is none. */
fun folderOf(path: String?): String? =
    path?.substringBeforeLast('/', "")?.takeIf { it.isNotEmpty() }

fun albumKey(song: Song): String {
    val album = song.album
    return when {
        song.albumId > 0L -> "id:${song.albumId}"
        album != null -> "name:${album.lowercase()}"
        else -> UNKNOWN_KEY
    }
}

fun artistKey(artist: String?): String =
    artist?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { "name:$it" } ?: UNKNOWN_KEY

/** Prefers a song that has an album id, because that is the one with a cover picture. */
private fun List<Song>.artSource(): Song = firstOrNull { it.albumId > 0L } ?: first()

private val trackOrder: Comparator<Song> =
    compareBy<Song>({ it.track == 0 }, { it.track }, { it.title.lowercase() })

fun buildAlbums(songs: List<Song>): List<AlbumSummary> =
    songs
        .groupBy { albumKey(it) }
        .map { (key, group) ->
            val artists = group.mapNotNull { it.artist }.distinctBy { it.lowercase() }
            val art = group.artSource()
            AlbumSummary(
                key = key,
                title = group.firstNotNullOfOrNull { it.album },
                artist = artists.singleOrNull(),
                variousArtists = artists.size > 1,
                songCount = group.size,
                albumId = art.albumId,
                artSongId = art.id,
            )
        }
        .sortedWith(
            compareBy<AlbumSummary>(
                { it.title == null },
                { it.title?.lowercase() },
                { it.artist?.lowercase() },
            ),
        )

/** The songs of one album in track order. Songs without a track number come last. */
fun albumSongs(songs: List<Song>, key: String): List<Song> =
    songs.filter { albumKey(it) == key }.sortedWith(trackOrder)

fun buildArtists(songs: List<Song>): List<ArtistSummary> =
    songs
        .groupBy { artistKey(it.artist) }
        .map { (key, group) ->
            val art = group.artSource()
            ArtistSummary(
                key = key,
                name = group.firstNotNullOfOrNull { it.artist },
                songCount = group.size,
                albumCount = group.map { albumKey(it) }.distinct().size,
                albumId = art.albumId,
                artSongId = art.id,
            )
        }
        .sortedWith(compareBy<ArtistSummary>({ it.name == null }, { it.name?.lowercase() }))

/** The songs of one artist, grouped by album and in track order inside each album. */
fun artistSongs(songs: List<Song>, key: String): List<Song> =
    songs
        .filter { artistKey(it.artist) == key }
        .sortedWith(
            compareBy<Song>(
                { it.album == null },
                { it.album?.lowercase() },
                { it.track == 0 },
                { it.track },
                { it.title.lowercase() },
            ),
        )

fun buildFolders(songs: List<Song>): List<FolderSummary> =
    songs
        .mapNotNull { it.folder }
        .groupingBy { it }
        .eachCount()
        .map { (path, count) ->
            FolderSummary(
                path = path,
                name = path.substringAfterLast('/').ifEmpty { path },
                songCount = count,
            )
        }
        .sortedWith(compareBy<FolderSummary>({ it.name.lowercase() }, { it.path.lowercase() }))

fun folderSongs(songs: List<Song>, path: String): List<Song> =
    songs.filter { it.folder == path }.sortedBy { it.title.lowercase() }
