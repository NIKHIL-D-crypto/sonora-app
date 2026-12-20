package com.nikhil.sonora.domain

/** Simple rules for spotting audio that is probably not music (voice notes, recordings, ringtones). */
object MusicFilter {

    const val MIN_DURATION_MS = 30_000L

    // Folder names, compared in lowercase. Any folder in the path that matches counts.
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

    private fun anyExcluded(folderNames: List<String>): Boolean =
        folderNames.any { folder -> folder.startsWith("whatsapp") || folder in excludedFolders }

    fun isLikelyMusic(path: String?, durationMs: Long): Boolean {
        if (durationMs < MIN_DURATION_MS) return false
        if (path.isNullOrBlank()) return true

        // Drop the file name itself: only folder names count.
        return !anyExcluded(path.lowercase().split('/').dropLast(1))
    }

    /** True if [folder] (a folder path, not a file path) looks like voice recordings or chat audio. */
    fun isRecordingFolder(folder: String?): Boolean {
        if (folder.isNullOrBlank()) return false
        return anyExcluded(folder.lowercase().split('/'))
    }
}
