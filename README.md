# MP3 Studio

Version courante : **0.1.0**

[Certain] MP3 Studio est une application Android de conversion audio **locale** :
elle importe un fichier autorisé (vidéo ou audio) ou télécharge une **URL HTTPS
directe** vers un média, puis produit un vrai fichier MP3 avec `libmp3lame`.
Le fichier est enregistré dans `Musique/MP3 Studio`, lisible et partageable
depuis l'application.

> **Limite assumée, pas un bug.** MP3 Studio **n'extrait pas** YouTube, Spotify
> ni SoundCloud. Spotify est protégé par DRM et ne fournit pas de flux MP3
> téléchargeable ; YouTube interdit l'extraction de ses flux dans ses conditions
> d'utilisation ; SoundCloud ne propose le téléchargement que lorsque l'artiste
> l'a activé. L'application ne contourne aucune de ces restrictions. Pour ces
> services, il faut fournir un fichier déjà téléchargé avec l'accord de
> l'auteur ou dont on détient les droits.

## Ce que fait l'application

| Fonction | Comportement |
|---|---|
| Import local | Sélection d'un ou plusieurs fichiers audio/vidéo via le sélecteur Android. Copie dans un dossier temporaire privé, puis conversion en file d'attente. |
| Lien direct | Téléchargement d'une URL HTTPS qui renvoie directement un média autorisé (par exemple `https://exemple.fr/mon-audio.mp3`). |
| Encodage | FFmpeg décode la première piste audio et encode en **MP3 CBR** : 128, 192, 256 ou 320 kb/s ; 44,1 kHz ; stéréo ; étiquette de titre ID3v2.3. |
| Enregistrement | Publication via MediaStore dans `Musique/MP3 Studio` (aucune permission de stockage demandée sous Android 10+). |
| Suivi | Progression du téléchargement et de l'encodage, annulation, lecture et partage du MP3 terminé. |
| Partage entrant | Le bouton Partager d'une autre application peut envoyer un fichier audio/vidéo ou un texte contenant une URL. Un lien YouTube/Spotify/SoundCloud est refusé avec un message explicite. |
| Préférences | Débit MP3 mémorisé localement. |

Une URL de page web, une playlist, un manifeste HLS/DASH, un flux chiffré ou un
service nécessitant une connexion ne sont pas téléchargés. Le lien doit
aboutir à un fichier média direct.

## Ce que l'application ne fait pas

- Aucun téléchargement, décodage ou contournement des flux YouTube ou Spotify.
- Aucune extraction de page ou de flux SoundCloud. Un fichier téléchargé
  légalement depuis SoundCloud (bouton de téléchargement activé par l'artiste)
  se convertit comme n'importe quel fichier local.
- Aucun compte, aucune publicité, aucun serveur intermédiaire, aucune
  télémétrie. Seule l'URL saisie est contactée par l'application.
- Pas de reprise partielle d'un téléchargement, pas de file de plusieurs URL,
  pas de service de premier plan. WorkManager exécute les tâches ; Android peut
  interrompre un travail très long ou un téléchargement très lent. Un fichier
  issu d'un lien direct est limité à **512 Mo**.
- Pas de sortie WAV/FLAC/OGG : la sortie est du MP3. Les formats d'entrée
  dépendent des décodeurs du paquet audio FFmpegKit et du contenu réel du
  fichier ; les formats courants (MP4, MKV, WebM, M4A, MP3, WAV, FLAC, OGG)
  sont couverts, sans garantie pour chaque variante exotique.

La conversion d'un média sans droit ou autorisation peut enfreindre le droit
d'auteur et les conditions d'utilisation d'une plateforme. L'application est
un outil de conversion de contenus autorisés, pas un outil d'extraction de
catalogue.

## Utilisation

1. **Fichier** : toucher « Choisir un fichier », sélectionner un média autorisé.
2. **Lien direct** : coller une URL HTTPS directe, puis « Télécharger et convertir ».
3. Choisir le débit MP3 avant la conversion (192 kb/s par défaut).
4. Suivre l'activité. Une fois « Terminé », utiliser « Lire » ou « Partager ».
5. Le MP3 est aussi visible dans le gestionnaire de fichiers, sous
   `Musique/MP3 Studio`.

Un import ou un téléchargement qui échoue affiche une erreur dans la carte de
la tâche. Une URL non HTTPS, avec identifiants intégrés, pointant vers une
adresse locale/privée (même après redirection) ou vers un service bloqué est
refusée avant toute conversion.

## Architecture

```
app/src/main/java/fr/dready75/mp3studio/
├── MainActivity.kt            activité Compose, réception des partages
├── MainViewModel.kt           état, import, file WorkManager, lecture/partage
├── domain/
│   ├── MediaUrlPolicy.kt      politique HTTPS et refus des services de streaming
│   ├── NetworkGuards.kt       refus des adresses locales, privées, réservées
│   ├── ConversionPlan.kt      débits et arguments FFmpeg (sans shell)
│   └── FileNames.kt           titres et noms de fichiers sûrs
├── work/
│   ├── Mp3Worker.kt           téléchargement → sonde → encodage → publication
│   ├── HttpsMediaDownloader.kt téléchargement HTTP manuel, redirections vérifiées
│   ├── FfmpegRunner.kt        adaptation asynchrone de FFmpegKit
│   ├── MediaStorePublisher.kt écriture atomique dans Musique/MP3 Studio
│   ├── JobContract.kt         clés WorkManager
│   ├── JobMetaStore.kt        métadonnées des tâches (WorkInfo ne les expose pas)
│   └── JobUi.kt               modèle d'affichage
└── ui/                        thème et écran Material 3
```

Côté données : Jetpack Compose + Material 3, `WorkManager` pour la file
persistante, `MediaStore` pour la sortie, FFmpegKit Audio 8.1.9
(`dev.ffmpegkit-maintained`) pour le décodage et `libmp3lame`. Le fork maintenu
est épinglé ; l'ancien paquet `com.arthenica` a été retiré de Maven Central.
Les licences des composants tiers sont dans
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) et
[`licenses/`](licenses/).

### Garanties de sécurité

- Schéma `https` uniquement ; pas d'identifiants dans l'URL ; longueur maximale
  de 2048 caractères ; fragments retirés.
- Contrôle de chaque redirection (5 maximum) et résolution DNS : une adresse
  locale, privée, lien-local, multicast ou réservée est refusée.
- `usesCleartextTraffic="false"` dans le manifeste.
- Type de contenu vérifié avant d'écrire ; les pages HTML/JSON sont refusées.
- Taille d'un lien direct limitée à 512 Mo ; écriture dans un fichier
  temporaire puis publication `IS_PENDING` pour ne pas exposer un MP3 partiel.
- Aucun shell : les arguments FFmpeg sont passés directement, le titre est
  nettoyé. Aucune donnée n'est journalisée en clair au-delà d'un extrait
  d'erreur FFmpeg dans Logcat.
- `allowBackup="false"` ; sauvegarde cloud désactivée.

### Permissions effectives

Le manifeste propre à MP3 Studio déclare uniquement `INTERNET`. La fusion
Android ajoute les permissions internes de WorkManager (`ACCESS_NETWORK_STATE`,
`WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`) pour planifier et
reprendre les tâches ; l'application n'utilise aucun service de premier plan.
Aucune permission de stockage, localisation, microphone, caméra, contacts ou
notifications n'est demandée. La permission signature
`fr.dready75.mp3studio.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` est générée
par AndroidX.

## Construire

Prérequis : JDK 17, Android SDK avec la plateforme **android-35** et les
build-tools **35.0.0**, connexion réseau pour la première résolution Gradle.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Sous Windows avec la chaîne locale non versionnée présente dans `.tooling/` :

```powershell
powershell -ExecutionPolicy Bypass -File tools/build-local.ps1
```

Les APK de débogage sont produits dans `app/build/outputs/apk/debug/` :
`app-arm64-v8a-debug.apk` (téléphones récents), `app-x86_64-debug.apk`
(émulateurs) et `app-universal-debug.apk` (les deux ABI). Ils sont signés avec
la clé de débogage locale et ne doivent pas être publiés sur un store.
L'installer sur un appareil ARM64 avec :

```bash
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

La chaîne locale `.tooling/` (JDK, SDK, Gradle, Git portables), `local.properties`,
les dossiers `build/` et les APK sont ignorés par Git. Aucun secret ni artefact
compilé n'est suivi. Le hook `pre-commit` s'active par
`git config core.hooksPath .githooks`.

## Tests et validation

- **Tests JVM** (`app/src/test/java/`) : politique d'URL (HTTPS, domaines
  bloqués, domaines homographes autorisés, IP privées/IPv6, extraction depuis
  un texte de partage, titre proposé), noms de fichiers, construction des
  arguments FFmpeg, plages d'adresses réseau.
- **Lint Android** : `lintDebug`.
- **Construction** : `assembleDebug` avec FFmpegKit Audio 8.1.9 (ABI
  `arm64-v8a` et `x86_64`).
- **Recette réelle sur émulateur Android 15 x86_64** : import d'un MP4 AAC
  stéréo 48 kHz, conversion en MP3 192 puis 320 kb/s sur l'APK final,
  publication dans `Musique/MP3 Studio`, téléchargement d'une URL HTTPS
  directe, partage et refus d'un lien YouTube. Les MP3 obtenus ont été
  contrôlés avec `ffprobe` (MP3, 44,1 kHz, stéréo, débit demandé, titre ID3).
- **Résultat du 2026-12-20** : 17 tests JVM réussis, lint sans erreur,
  construction des trois APK. Non testés : téléphone physique ARM64, Android
  10 à 14, débits 128/256, annulation, reprise réseau, lecture via « Lire ».
  Détail des preuves et des limites :
  [`docs/VALIDATION-0.1.0.md`](docs/VALIDATION-0.1.0.md).

### Recette manuelle recommandée

1. Installer l'APK sur un appareil Android 10+ ARM64.
2. Importer une vidéo personnelle courte avec une piste audio et vérifier
   qu'un MP3 apparaît dans `Musique/MP3 Studio`, avec la bonne durée.
3. Vérifier le débit et l'en-tête du fichier (`file`, `ffprobe`) et l'écouter.
4. Importer un WAV ou un M4A, puis tester l'annulation d'une conversion.
5. Partager un lien YouTube, Spotify et SoundCloud : message de refus attendu.
6. Partager un fichier audio depuis une autre application : import attendu.
7. Tester une URL HTTPS directe vers un fichier autorisé ; vérifier le suivi
   puis le MP3. Couper le réseau en cours de téléchargement : une seule
   tentative de reprise est prévue, puis l'erreur s'affiche et le fichier
   temporaire est supprimé.

## Journal des versions

### 0.1.0 — 2026-12-20 — MVP

- Première version : import local multiple, URL HTTPS directe, conversion MP3
  CBR 128/192/256/320 kb/s, file WorkManager persistante, annulation, lecture,
  partage et publication dans `Musique/MP3 Studio`.
- Politique fermée : aucun extracteur YouTube/Spotify/SoundCloud, blocage DNS
  privé et validation des redirections.
- Interface Material 3 claire/sombre, thème « studio » vert et ambre, écran
  d'activité.
- Garde-fous : hook anti-fuite, CI, contrôle de version, tests JVM, avis tiers
  et licences FFmpegKit/LAME.

## Licence

Le code propre à MP3 Studio est publié sous licence MIT — voir [`LICENSE`](LICENSE).
FFmpegKit Audio et les bibliothèques embarquées gardent leurs licences
respectives (LGPL-3.0 notamment) ; voir [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
