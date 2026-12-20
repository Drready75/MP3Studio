# Avis sur les composants tiers

MP3 Studio est distribué sous licence MIT (voir [`LICENSE`](LICENSE)).
Ses dépendances conservent leurs propres licences.

| Composant | Version | Licence | Usage |
|---|---|---|---|
| FFmpegKit Audio — fork maintenu `dev.ffmpegkit-maintained` | 8.1.9 | LGPL-3.0 | Démo, décodage et encodage natif via `libmp3lame` |
| FFmpeg et bibliothèques audio associées | inclus dans le paquet ci-dessus | Licences respectives, dont LGPL | Codecs et conteneurs |
| AndroidX (Compose, WorkManager, Lifecycle, Core) | voir `app/build.gradle.kts` | Apache-2.0 | Interface, file de tâches, cycle de vie |
| Kotlin et kotlinx.coroutines | 2.0.21 / 1.9.0 | Apache-2.0 | Langage et asynchronisme |

## FFmpegKit Audio

- Projet : <https://github.com/ffmpegkit-maintained/ffmpeg>
- Paquet : `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.9`
- Source et recompilation : le dépôt du fork maintenu et ses notes de
  construction (`BUILD.md`) permettent de reconstruire la bibliothèque et de
  la remplacer dans l'APK.
- Les textes de licence embarqués dans le paquet sont reproduits dans
  [`licenses/ffmpeg-kit/`](licenses/ffmpeg-kit/), y compris
  [`license.txt`](licenses/ffmpeg-kit/license.txt) (LGPL-3.0) et
  [`license_lame.txt`](licenses/ffmpeg-kit/license_lame.txt).

[Certain] Le paquet Gradle téléchargé est un fork publié sous LGPL-3.0, et non
le paquet historique `com.arthenica`, retiré de Maven Central. Le projet n'est
pas affilié à Google, YouTube, Spotify ou SoundCloud ; ces noms ne sont cités
que pour décrire les limites fonctionnelles de l'application.

