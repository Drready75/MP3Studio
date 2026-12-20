# Validation 0.1.0 — 2026-12-20

[Certain] Cette fiche consigne uniquement des contrôles exécutés. Les éléments
ignorés par Git (`.tooling/`) ne font pas partie de la livraison.

## Résumé

| Contrôle | Résultat |
|---|---|
| `testDebugUnitTest` | **17 tests, 0 échec, 0 ignoré** |
| `lintDebug` | **0 erreur**, avertissements de version Gradle uniquement |
| `assembleDebug` | **BUILD SUCCESSFUL** ; APK `arm64-v8a` (79 373 822 o), `x86_64` (82 729 317 o), `universal` (104 193 369 o) |
| `zipalign -c -P 16 -v 4` sur l'APK ARM64 | **OK** (alignement 16 Ko des bibliothèques natives) |
| Émulateur Android 15 x86_64 | Installation, import MP4 local, URL HTTPS directe, publication Musique, partage et refus YouTube : **OK** |
| Téléphone physique ARM64 | **Non testé** |

Chaîne utilisée : Windows 11 (10.0.22631), JDK 17.0.21.1, Gradle 8.9, AGP
8.7.3, Kotlin 2.0.21, Android SDK 35 / build-tools 35.0.0, émulateur Android
37.4.4.0 (Android 15, image `default;x86_64`, WHPX).

## Recette sur émulateur

Installation de `app-x86_64-debug.apk` via `adb install -r`, lancement à froid
de `fr.dready75.mp3studio/.MainActivity`.

### 1. Import d'un MP4 local

- Source poussée dans `/sdcard/Download/essai_autorise.mp4` : vidéo synthétique
  MPEG-4 de 4 s (320×240, 25 i/s) avec audio AAC stéréo 48 kHz, générée par
  FFmpeg pour ce test.
- Sélection via le sélecteur DocumentsUI (« Choisir un fichier »).
- Carte d'activité : `essai_autorise`, `Fichier local · 192 kb/s`, `Terminé`.
- Fichier publié : `/sdcard/Music/MP3 Studio/essai_autorise.mp3`, **97 971 octets**.
- `ffprobe` sur le fichier retiré de l'émulateur :
  `codec_name=mp3`, `sample_rate=44100`, `channels=2`, `bit_rate=192000`,
  `format_name=mp3`, `duration=4.010680`, `title=essai_autorise`.
- En-tête du fichier : `ID3\x03` (ID3v2.3).

### 2. URL HTTPS directe

- URL testée dans l'onglet « Lien direct » :
  `https://download.samplelib.com/mp3/sample-3s.mp3`.
- Carte d'activité : `sample-3s`, `Lien direct · 192 kb/s`, `Terminé`.
- Fichier publié : `/sdcard/Music/MP3 Studio/sample-3s.mp3`, **78 432 octets**.
- `ffprobe` : `codec_name=mp3`, `sample_rate=44100`, `channels=2`,
  `bit_rate=192000`, `format_name=mp3`, `duration=3.195646`, `title=sample-3s`.

Le téléchargement a utilisé le chemin réel de l'application (HTTPS, contrôle
du type, fichier temporaire, FFprobe, FFmpeg/libmp3lame, MediaStore). Les deux
tâches sont restées visibles après un arrêt forcé et un redémarrage de
l'application.

Le manifeste fusionné de l'APK déclare `INTERNET`, `ACCESS_NETWORK_STATE`,
`WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` (ces quatre
dernières viennent de WorkManager) et la permission signature AndroidX des
receivers non exportés. Aucune permission de stockage n'est présente.

### 3. Refus d'un lien de streaming et partage

- Intent `ACTION_SEND` `text/plain` avec `https://youtu.be/abc123`.
- L'application reste au premier plan et affiche le message :
  « YouTube n'autorise pas l'extraction de ses flux. Utilisez uniquement un
  fichier que vous possédez ou exporté avec l'accord du titulaire des droits. »
- Aucune tâche supplémentaire n'est créée, aucune requête vers YouTube n'est
  faite.
- Le bouton « Partager » d'une carte terminée ouvre bien le sélecteur de
  partage Android.

## Non couvert par cette recette

- Téléphone physique ARM64, surcouches constructeur, Android 10 à 14.
  L'APK `arm64-v8a` est construit mais son code natif n'a pas été exécuté ici.
- Autres débits (128/256/320), thème sombre, sélection multiple, formats
  d'entrée autres que MP4/AAC et MP3.
- Annulation en cours de conversion, reprise réseau, erreurs de téléchargement,
  limite de 512 Mo, lecture via « Lire ».
- Validation visuelle sur un appareil avec barres système/OEM différentes.

Ces points restent dans la recette manuelle du README.
