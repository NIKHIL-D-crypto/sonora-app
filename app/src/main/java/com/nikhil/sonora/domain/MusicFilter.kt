package com.nikhil.sonora.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicFilterTest {

    @Test
    fun normalSong_isKept() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Album/song.mp3", 200_000))
    }

    @Test
    fun shortClip_isHidden() {
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/clip.mp3", 10_000))
    }

    @Test
    fun whatsappAudio_isHidden() {
        val path = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/PTT.opus"
        assertFalse(MusicFilter.isLikelyMusic(path, 120_000))
    }

    @Test
    fun recordings_areHidden() {
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Recordings/Voice Recorder/rec.m4a", 120_000))
        assertFalse(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Call/call_1.mp3", 120_000))
    }

    @Test
    fun fileNameAlone_doesNotHideASong() {
        assertTrue(MusicFilter.isLikelyMusic("/storage/emulated/0/Music/Call Me Maybe.mp3", 200_000))
    }

    @Test
    fun unknownPath_isKept() {
        assertTrue(MusicFilter.isLikelyMusic(null, 200_000))
    }
}
