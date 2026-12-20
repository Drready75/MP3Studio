package fr.dready75.mp3studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {
    @Test
    fun nettoieLesCaracteresInterditsEtLesEspaces() {
        assertEquals("Mon Film été", FileNames.sanitizeTitle("  Mon/Film: été ?  "))
        assertEquals("L'été à Paris", FileNames.sanitizeTitle("L'été à Paris"))
        assertEquals("Audio", FileNames.sanitizeTitle(" . . . "))
        assertEquals("Audio", FileNames.sanitizeTitle(""))
    }

    @Test
    fun retireLExtensionAudioOuVideoConnue() {
        assertEquals("Ma chanson", FileNames.titleFromFileName("Ma chanson.MP3"))
        assertEquals("Concert", FileNames.titleFromFileName("Concert.mp4"))
        assertEquals("archive.tar.gz", FileNames.titleFromFileName("archive.tar.gz"))
        assertEquals("Audio", FileNames.titleFromFileName(".mp3"))
    }

    @Test
    fun borneLaLongueurSansProduireDeCaracteresDeControle() {
        val result = FileNames.sanitizeTitle("a".repeat(150) + "\n\t" + "b".repeat(20))
        assertEquals(FileNames.MAX_TITLE_LENGTH, result.length)
        assertFalse(result.any { it.code < 0x20 || it.code == 0x7F })
        assertTrue(result.isNotBlank())
    }
}
