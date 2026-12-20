package fr.dready75.mp3studio.domain

/** Paramètres et ligne de commande FFmpeg, sans passer par un shell. */
object ConversionPlan {
    val ALLOWED_BITRATES = listOf(128, 192, 256, 320)
    const val DEFAULT_BITRATE = 192

    fun ffmpegArguments(
        inputPath: String,
        outputPath: String,
        bitrateKbps: Int,
        title: String,
    ): List<String> {
        require(bitrateKbps in ALLOWED_BITRATES) { "Débit MP3 non pris en charge : $bitrateKbps" }
        val safeTitle = FileNames.sanitizeTitle(title)
        return listOf(
            "-hide_banner",
            "-nostdin",
            "-y",
            "-i", inputPath,
            "-map", "0:a:0",
            "-map_metadata", "0",
            "-vn",
            "-sn",
            "-dn",
            "-c:a", "libmp3lame",
            "-b:a", "${bitrateKbps}k",
            "-ar", "44100",
            "-ac", "2",
            "-id3v2_version", "3",
            "-metadata", "title=$safeTitle",
            "-f", "mp3",
            outputPath,
        )
    }
}

