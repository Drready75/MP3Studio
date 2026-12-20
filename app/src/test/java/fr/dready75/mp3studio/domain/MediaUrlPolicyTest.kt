package fr.dready75.mp3studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUrlPolicyTest {
    @Test
    fun accepteUneUrlHttpsDirecteEtRetireLeFragment() {
        val verdict = MediaUrlPolicy.check(
            "https://media.example.org/audio/track.mp3?dl=1#partie",
        )
        assertEquals(
            UrlVerdict.Allowed("https://media.example.org/audio/track.mp3?dl=1"),
            verdict,
        )
    }

    @Test
    fun refuseHttpEtLesUrlsMalFormees() {
        assertTrue(MediaUrlPolicy.check("http://media.example.org/track.mp3") is UrlVerdict.Rejected)
        assertTrue(MediaUrlPolicy.check("media.example.org/track.mp3") is UrlVerdict.Rejected)
        assertTrue(MediaUrlPolicy.check("https://") is UrlVerdict.Rejected)
        assertTrue(MediaUrlPolicy.check("https://media.example.org/a b.mp3") is UrlVerdict.Rejected)
        assertTrue(MediaUrlPolicy.check("https://user:pass@media.example.org/a.mp3") is UrlVerdict.Rejected)
    }

    @Test
    fun refuseLesServicesDeStreamingAvecUnMessageDedie() {
        val youtube = listOf(
            "https://www.youtube.com/watch?v=abc123",
            "https://youtu.be/abc123",
            "https://music.youtube.com/watch?v=abc123",
            "https://rr1---sn.googlevideo.com/videoplayback?id=1",
        )
        for (url in youtube) {
            val verdict = MediaUrlPolicy.check(url)
            assertTrue(url, verdict is UrlVerdict.Rejected)
            assertTrue((verdict as UrlVerdict.Rejected).message.contains("YouTube"))
        }

        for (url in listOf(
            "https://open.spotify.com/track/abc",
            "https://spoti.fi/abc",
            "https://p.scdn.co/mp3-preview/abc",
        )) {
            val verdict = MediaUrlPolicy.check(url) as UrlVerdict.Rejected
            assertTrue(url, verdict.message.contains("Spotify"))
        }

        for (url in listOf(
            "https://soundcloud.com/artiste/titre",
            "https://m.soundcloud.com/artiste/titre",
            "https://cf-hls-media.sndcdn.com/playlist/abc",
        )) {
            val verdict = MediaUrlPolicy.check(url) as UrlVerdict.Rejected
            assertTrue(url, verdict.message.contains("SoundCloud"))
        }
    }

    @Test
    fun accepteLesDomainesQuiRessemblentSansEtreDesServicesBloques() {
        assertTrue(MediaUrlPolicy.check("https://youtube.com.example.org/audio.mp3") is UrlVerdict.Allowed)
        assertTrue(MediaUrlPolicy.check("https://notyoutube.com/audio.mp3") is UrlVerdict.Allowed)
        assertTrue(MediaUrlPolicy.check("https://spotify.example.net/audio.mp3") is UrlVerdict.Allowed)
    }

    @Test
    fun refuseLesAdressesLocalesEtPrivees() {
        for (url in listOf(
            "https://localhost/audio.mp3",
            "https://printer.local/audio.mp3",
            "https://service.internal/audio.mp3",
            "https://127.0.0.1/audio.mp3",
            "https://10.1.2.3/audio.mp3",
            "https://172.16.5.4/audio.mp3",
            "https://192.168.1.20/audio.mp3",
            "https://169.254.169.254/latest/meta-data",
            "https://100.64.0.1/audio.mp3",
            "https://0.0.0.0/audio.mp3",
            "https://[::1]/audio.mp3",
            "https://[fc00::1]/audio.mp3",
        )) {
            val verdict = MediaUrlPolicy.check(url)
            assertTrue(url, verdict is UrlVerdict.Rejected)
            assertTrue(url, (verdict as UrlVerdict.Rejected).message.contains("locales ou privées"))
        }
    }

    @Test
    fun accepteUneAdressePubliqueLitterale() {
        assertTrue(MediaUrlPolicy.check("https://8.8.8.8/audio.mp3") is UrlVerdict.Allowed)
    }

    @Test
    fun extraitUneUrlDunTexteDePartageSansPonctuationFinale() {
        assertEquals(
            "https://media.example.org/track.mp3",
            MediaUrlPolicy.extractUrl("Écoute ça : (https://media.example.org/track.mp3)."),
        )
        assertEquals(
            "https://media.example.org/a.mp3?x=1&y=2",
            MediaUrlPolicy.extractUrl("https://media.example.org/a.mp3?x=1&y=2)"),
        )
        assertNull(MediaUrlPolicy.extractUrl("aucun lien ici"))
    }

    @Test
    fun proposeUnTitreLisibleDepuisUrl() {
        assertEquals(
            "Mon été (live)",
            MediaUrlPolicy.suggestedTitle("https://media.example.org/dir/Mon%20%C3%A9t%C3%A9%20%28live%29.mp3?x=1"),
        )
        assertEquals("Média en ligne", MediaUrlPolicy.suggestedTitle("https://media.example.org/"))
    }
}

