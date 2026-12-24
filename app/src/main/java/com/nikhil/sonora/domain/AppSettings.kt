package com.nikhil.sonora.domain

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Choices for "hide songs shorter than", in seconds. 0 shows everything. */
val MIN_SONG_SECONDS_OPTIONS = listOf(0, 15, 30, 60)

/** Everything on the Settings screen except the audio effects. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    /** Use the wallpaper colors on Android 12 and newer, instead of Sonora's own colors. */
    val dynamicColor: Boolean = false,
    val minSongSeconds: Int = 30,
    /** Hide folders that look like voice recordings, call recordings or chat audio. */
    val hideRecordings: Boolean = true,
    /** Folders the user chose to show although they would be hidden by default. */
    val shownFolders: Set<String> = emptySet(),
    /** Folders the user chose to hide although they would be shown by default. */
    val hiddenFolders: Set<String> = emptySet(),
)

/** Whether a folder is shown when the user has not decided anything about it. */
fun defaultFolderVisible(folder: String, hideRecordings: Boolean): Boolean =
    !(hideRecordings && MusicFilter.isRecordingFolder(folder))

/** The user's choice for this folder wins, otherwise the default rule decides. */
fun isFolderVisible(folder: String?, settings: AppSettings): Boolean =
    when {
        folder == null -> true
        folder in settings.hiddenFolders -> false
        folder in settings.shownFolders -> true
        else -> defaultFolderVisible(folder, settings.hideRecordings)
    }

/** Whether a song belongs in the library with the current settings. */
fun isSongVisible(song: Song, settings: AppSettings): Boolean =
    song.durationMs >= settings.minSongSeconds * 1000L && isFolderVisible(song.folder, settings)

/**
 * Settings after the user switches [folder] on or off. A choice that equals the default is
 * not stored, so changing the "hide recordings" switch later still works as expected.
 */
fun withFolderVisibility(settings: AppSettings, folder: String, visible: Boolean): AppSettings {
    val default = defaultFolderVisible(folder, settings.hideRecordings)
    val shown = settings.shownFolders - folder
    val hidden = settings.hiddenFolders - folder
    return when {
        visible == default -> settings.copy(shownFolders = shown, hiddenFolders = hidden)
        visible -> settings.copy(shownFolders = shown + folder, hiddenFolders = hidden)
        else -> settings.copy(shownFolders = shown, hiddenFolders = hidden + folder)
    }
}
