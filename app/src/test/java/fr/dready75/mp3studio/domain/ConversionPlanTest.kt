package fr.dready75.mp3studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversionPlanTest {
    @Test
    fun produitUneCommandeLibmp3lameComplete() {
        val args = ConversionPlan.ffmpegArguments(
            inputPath = "/data/user/0/app/cache/source.download",
            outputPath = "/data/user/0/app/cache/output.mp3",
            bitrateKbps = 192,
            title = "Mon titre",
        )
        assertEquals("-i", args[args.indexOf("-i")])
        assertEquals("/data/user/0/app/cache/source.download", args[args.indexOf("-i") + 1])
        assertEquals("libmp3lame", args[args.indexOf("-c:a") + 1])
        assertEquals("192k", args[args.indexOf("-b:a") + 1])
        assertEquals("44100", args[args.indexOf("-ar") + 1])
        assertEquals("2", args[args.indexOf("-ac") + 1])
        assertTrue(args.contains("-vn"))
        assertEquals("mp3", args[args.indexOf("-f") + 1])
        assertEquals("/data/user/0/app/cache/output.mp3", args.last())
        assertTrue(args.contains("title=Mon titre"))
    }

    @Test
    fun gereTousLesDebitsAutorises() {
        for (bitrate in ConversionPlan.ALLOWED_BITRATES) {
            val args = ConversionPlan.ffmpegArguments("in.mp4", "out.mp3", bitrate, "Titre")
            assertEquals("${bitrate}k", args[args.indexOf("-b:a") + 1])
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun refuseUnDebitNonAutorise() {
        ConversionPlan.ffmpegArguments("in.mp4", "out.mp3", 1411, "Titre")
    }

    @Test
    fun neutraliseLesCaracteresDangereuxDuTitreSansShell() {
        val title = "Titre\n; rm -rf /\u0000"
        val args = ConversionPlan.ffmpegArguments("in.mp4", "out.mp3", 128, title)
        val metadata = args.single { it.startsWith("title=") }
        assertFalse(metadata.contains('\n'))
        assertFalse(metadata.contains('\u0000'))
        assertTrue(args.none { it == ";" || it == "rm" || it == "-rf" || it == "/" })
    }
}

