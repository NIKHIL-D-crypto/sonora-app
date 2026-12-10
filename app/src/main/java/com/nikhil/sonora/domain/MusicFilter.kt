package com.nikhil.sonora.domain

/** Simple rules for hiding audio that is probably not music (voice notes, recordings, ringtones). */
object MusicFilter {

    const val MIN_DURATION_MS = 30_000L

    // Folder names, compared in lowercase. Any folder in the file's path that matches hides it.
    private val excludedFolders = setOf(
        "recordings",
        "recorder",
        "voice recorder",
        "voicerecorder",
        "sound_recorder",
        "call",
        "calls",
        "call recordings",
        "callrecordings",
        "notifications",
        "ringtones",
        "alarms",
    )

    fun isLikelyMusic(path: String?, durationMs: Long): Boolean {
        if (durationMs < MIN_DURATION_MS) return false
        if (path.isNullOrBlank()) return true

        // Drop the file name itself: only folder names count.
        val folders = path.lowercase().split('/').dropLast(1)
        return folders.none { folder ->
            folder.startsWith("whatsapp") || folder in excludedFolders
        }
    }
}
