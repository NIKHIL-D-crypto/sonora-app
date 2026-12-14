package com.nikhil.sonora.domain

enum class SortOrder {
    TITLE,
    ARTIST,
    ALBUM,
    RECENTLY_ADDED,
    DURATION,
}

/**
 * Filters [songs] by [query] (every word must appear in the title, artist or album,
 * ignoring case) and sorts the result by [sortOrder].
 */
fun filterAndSort(songs: List<Song>, query: String, sortOrder: SortOrder): List<Song> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val filtered = if (words.isEmpty()) {
        songs
    } else {
        songs.filter { song ->
            val text = listOfNotNull(song.title, song.artist, song.album)
                .joinToString(" ")
                .lowercase()
            words.all { word -> word in text }
        }
    }

    val comparator: Comparator<Song> = when (sortOrder) {
        SortOrder.TITLE ->
            compareBy<Song> { it.title.lowercase() }

        SortOrder.ARTIST ->
            compareBy<Song>(
                { it.artist == null },
                { it.artist?.lowercase() },
                { it.title.lowercase() },
            )

        SortOrder.ALBUM ->
            compareBy<Song>(
                { it.album == null },
                { it.album?.lowercase() },
                { it.title.lowercase() },
            )

        SortOrder.RECENTLY_ADDED ->
            compareByDescending<Song> { it.dateAddedSec }.thenBy { it.title.lowercase() }

        SortOrder.DURATION ->
            compareByDescending<Song> { it.durationMs }.thenBy { it.title.lowercase() }
    }
    return filtered.sortedWith(comparator)
}
