package com.nikhil.sonora.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {

    private fun song(durationSec: Int, folder: String?) = Song(
        id = 1L,
        title = "Song",
        artist = null,
        album = null,
        durationMs = durationSec * 1000L,
        folder = folder,
    )

    // ---- recording folders ----

    @Test
    fun recordingFolder_isRecognised() {
        assertTrue(MusicFilter.isRecordingFolder("/storage/emulated/0/Recordings/Voice"))
        assertTrue(MusicFilter.isRecordingFolder("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp Audio"))
        assertTrue(MusicFilter.isRecordingFolder("/storage/emulated/0/RINGTONES"))
    }

    @Test
    fun normalMusicFolder_isNotARecordingFolder() {
        assertFalse(MusicFilter.isRecordingFolder("/storage/emulated/0/Music"))
        assertFalse(MusicFilter.isRecordingFolder("/storage/emulated/0/Music/Call Me Maybe"))
        assertFalse(MusicFilter.isRecordingFolder(null))
        assertFalse(MusicFilter.isRecordingFolder(""))
    }

    // ---- which songs are visible ----

    @Test
    fun shortSongs_areHiddenByTheMinimumLength() {
        val settings = AppSettings(minSongSeconds = 30)
        assertFalse(isSongVisible(song(29, "/m/Music"), settings))
        assertTrue(isSongVisible(song(30, "/m/Music"), settings))
    }

    @Test
    fun minimumLengthZero_showsEverything() {
        val settings = AppSettings(minSongSeconds = 0)
        assertTrue(isSongVisible(song(3, "/m/Music"), settings))
    }

    @Test
    fun recordingFolders_areHiddenByDefault_andShownWhenTheSwitchIsOff() {
        val folder = "/storage/emulated/0/Recordings/Voice"
        assertFalse(isSongVisible(song(120, folder), AppSettings(hideRecordings = true)))
        assertTrue(isSongVisible(song(120, folder), AppSettings(hideRecordings = false)))
    }

    @Test
    fun songsWithoutAFolder_areShown() {
        assertTrue(isSongVisible(song(120, null), AppSettings()))
    }

    @Test
    fun yourChoiceBeatsTheDefault() {
        val recordings = "/storage/emulated/0/Recordings/Voice"
        val music = "/storage/emulated/0/Music/Rock"
        val settings = AppSettings(shownFolders = setOf(recordings), hiddenFolders = setOf(music))
        assertTrue(isSongVisible(song(120, recordings), settings))
        assertFalse(isSongVisible(song(120, music), settings))
    }

    @Test
    fun hiding_winsIfAFolderIsInBothLists() {
        val folder = "/m/Music"
        val settings = AppSettings(shownFolders = setOf(folder), hiddenFolders = setOf(folder))
        assertFalse(isFolderVisible(folder, settings))
    }

    // ---- changing one folder ----

    @Test
    fun hidingANormalFolder_isRemembered_andShowingItAgainForgetsIt() {
        val folder = "/m/Music/Rock"
        val hidden = withFolderVisibility(AppSettings(), folder, visible = false)
        assertEquals(setOf(folder), hidden.hiddenFolders)
        assertFalse(isFolderVisible(folder, hidden))

        val shownAgain = withFolderVisibility(hidden, folder, visible = true)
        assertEquals(emptySet<String>(), shownAgain.hiddenFolders)
        assertEquals(emptySet<String>(), shownAgain.shownFolders)
        assertTrue(isFolderVisible(folder, shownAgain))
    }

    @Test
    fun showingARecordingsFolder_isRemembered_andHidingItAgainForgetsIt() {
        val folder = "/storage/emulated/0/Recordings/Voice"
        val shown = withFolderVisibility(AppSettings(), folder, visible = true)
        assertEquals(setOf(folder), shown.shownFolders)
        assertTrue(isFolderVisible(folder, shown))

        val hiddenAgain = withFolderVisibility(shown, folder, visible = false)
        assertEquals(emptySet<String>(), hiddenAgain.shownFolders)
        assertFalse(isFolderVisible(folder, hiddenAgain))
    }

    @Test
    fun choiceThatMatchesTheDefaultIsNotStored() {
        val folder = "/m/Music/Rock"
        val settings = withFolderVisibility(AppSettings(), folder, visible = true)
        assertEquals(AppSettings(), settings)
    }

    // ---- defaults ----

    @Test
    fun defaults_areTheDarkPremiumLookAndTheOldFilterRules() {
        val settings = AppSettings()
        assertEquals(30, settings.minSongSeconds)
        assertTrue(settings.hideRecordings)
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertFalse(settings.dynamicColor)
    }

    @Test
    fun minimumLengthOptions_areTheExpectedOnes() {
        assertEquals(listOf(0, 15, 30, 60), MIN_SONG_SECONDS_OPTIONS)
    }
}
