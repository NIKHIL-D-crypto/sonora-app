package com.nikhil.sonora.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicFilterTest {

    private val longEnough = 200_000L

    @Test
    fun normalSong_isKept() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Artist/song.mp3", longEnough))
    }

    @Test
    fun shortClip_isHidden() {
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/clip.mp3", 29_999L))
    }

    @Test
    fun exactlyThirtySeconds_isKept() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/song.mp3", 30_000L))
    }

    @Test
    fun whatsAppFolders_areHidden() {
        assertFalse(
            MusicFilter.isLikelyMusic(
                "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio/a.mp3",
                longEnough,
            ),
        )
    }

    @Test
    fun recordingFolders_areHidden() {
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Recordings/Voice/x.m4a", longEnough))
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Call/x.m4a", longEnough))
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Ringtones/x.mp3", longEnough))
    }

    @Test
    fun folderNamesAreCaseInsensitive() {
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/RECORDINGS/x.m4a", longEnough))
    }

    @Test
    fun fileNameAloneDoesNotHideASong() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/recordings.mp3", longEnough))
    }

    @Test
    fun foldersThatOnlyContainAKeywordAreKept() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Call Me Maybe/x.mp3", longEnough))
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Recordings of my band/x.mp3", longEnough))
    }

    @Test
    fun missingPath_isKeptWhenLongEnough() {
        assertTrue(MusicFilter.isLikelyMusic(null, longEnough))
        assertTrue(MusicFilter.isLikelyMusic("  ", longEnough))
        assertFalse(MusicFilter.isLikelyMusic(null, 1_000L))
    }
}
