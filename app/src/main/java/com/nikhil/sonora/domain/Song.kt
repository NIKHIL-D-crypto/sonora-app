package com.nikhil.sonora.domain

import java.util.Locale

/** A song found on the device. Pure data, no Android types, so it is easy to test. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val dateAddedSec: Long = 0L,
    /** MediaStore album id. 0 when unknown. Used for album art and for grouping albums. */
    val albumId: Long = 0L,
    /** Track number inside the album. 0 when unknown. */
    val track: Int = 0,
    /** Folder that contains the file. Null when MediaStore does not tell us. */
    val folder: String? = null,
)

/** Formats a duration as m:ss, or h:mm:ss for an hour or longer. */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
    } else {
        "%d:%02d".format(Locale.ROOT, minutes, seconds)
    }
}

/** MediaStore uses "<unknown>" for missing tags. Returns null for blank or unknown values. */
fun String?.cleanMetadata(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }
