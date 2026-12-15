package com.nikhil.sonora.domain

const val MAX_PLAYLIST_NAME_LENGTH = 60

data class Playlist(val id: Long, val name: String)

/** One song inside a playlist. [position] decides the order within that playlist. */
data class PlaylistEntry(val playlistId: Long, val songId: Long, val position: Int)

data class PlaylistSummary(val id: Long, val name: String, val songCount: Int)

/** Trims, collapses repeated spaces and limits the length. Returns null for a blank name. */
fun cleanPlaylistName(raw: String): String? {
    val cleaned = raw.trim()
        .replace(Regex("\\s+"), " ")
        .take(MAX_PLAYLIST_NAME_LENGTH)
        .trimEnd()
    return cleaned.takeIf { it.isNotEmpty() }
}

/** The ids from [requested] that are not already in the playlist, without repeats, in order. */
fun songIdsToAppend(existing: Collection<Long>, requested: List<Long>): List<Long> {
    val known = existing.toSet()
    return requested.distinct().filter { it !in known }
}

/** The songs of one playlist in playlist order. Songs no longer on the device are skipped. */
fun songsInPlaylist(
    entries: List<PlaylistEntry>,
    playlistId: Long,
    songsById: Map<Long, Song>,
): List<Song> =
    entries
        .filter { it.playlistId == playlistId }
        .sortedBy { it.position }
        .mapNotNull { songsById[it.songId] }

/** Playlist rows for the list screen. Only songs that still exist are counted. */
fun buildPlaylistSummaries(
    playlists: List<Playlist>,
    entries: List<PlaylistEntry>,
    availableSongIds: Set<Long>,
): List<PlaylistSummary> {
    val counts = entries
        .filter { it.songId in availableSongIds }
        .groupingBy { it.playlistId }
        .eachCount()
    return playlists.map { PlaylistSummary(it.id, it.name, counts[it.id] ?: 0) }
}
