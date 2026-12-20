# AGENTS.md — MP3 Studio

## Projet
MP3 Studio : application Android de conversion locale en MP3 d'un fichier
audio/vidéo autorisé ou d'une URL HTTPS directe. Le tout reste sur l'appareil.

- Version courante : **0.1.0** (voir [`VERSION`](VERSION) et [`README.md`](README.md)).
- Statut : MVP 0.1.0 validé sur émulateur Android 15 (import MP4 local et URL
  HTTPS directe, publication Musique, refus YouTube). **Ne télécharge pas
  YouTube, Spotify ni SoundCloud** : pas de contournement DRM, pas d'extracteur
  de flux. Téléphone ARM64 physique non testé ; voir
  `docs/VALIDATION-0.1.0.md`.
- Stack : Kotlin 2.0.21, Jetpack Compose, WorkManager, MediaStore,
  FFmpegKit Audio 8.1.9 (fork maintenu, `libmp3lame`).
- Minimum : Android 10 (API 29). Cible : API 35.
- Licence : MIT ; FFmpegKit Audio est LGPL-3.0 (voir
  [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)).
- Mainteneur : Dready75.

## Frontières critiques
- Ne jamais ajouter de contournement DRM, de extracteur YouTube/Spotify, ni
  d'aspiration de pages SoundCloud. SoundCloud n'est accepté que sous forme de
  fichier déjà téléchargé avec l'accord de l'auteur.
- Les URL fournies par l'utilisateur restent en HTTPS, sans identifiants, sans
  adresse locale/privée, y compris après redirection. Ne pas affaiblir cette
  politique sans test de non-régression.
- Ne jamais committer : secret, clé de signature, token, `local.properties`,
  `.tooling/`, dossier `build/`, APK/AAB ni fichier compilé du projet. Seule
  exception outillage : le JAR officiel `gradle/wrapper/gradle-wrapper.jar`.
- Ne pas présenter l'application comme un téléchargeur YouTube/Spotify. Toute
  affirmation de compatibilité doit être appuyée par un test reproductible.
- Pas de `git add -A`, `git add .`, `git commit -a`, `--no-verify`, de
  force-push sur `main`, ni de réécriture d'historique.

## Commandes et validation
- Sur un poste correctement outillé : `./gradlew testDebugUnitTest lintDebug assembleDebug`.
- Ici, chaîne locale hors dépôt dans `.tooling/` : `pwsh tools/build-local.ps1`
  (ou `powershell -File tools/build-local.ps1`).
- Hygiène : `python tools/check_no_leaks.py --all` et
  `python tools/check_version.py`.
- Hook : `.githooks/pre-commit` (anti-fuite) ; l'activer avec
  `git config core.hooksPath .githooks`.
- CI : `.github/workflows/ci.yml` rejoue l'anti-fuite, la cohérence de version,
  les tests, lint et la construction de l'APK.
- Release : une version = `VERSION`, `versionName`, README et journal alignés.
  Un correctif ne bump pas la version.

## Conventions
- Langue de travail et de l'interface : français.
- Une cause n'est affirmée qu'après reproduction ; les limites non testées
  sont écrites noir sur blanc.
- Les sources sont dans `app/src/main/java/fr/dready75/mp3studio/` ; les tests
  JVM dans `app/src/test/java/` ; les textes de licence dans `licenses/`.

## Style de travail
- Topo avant de coder (choix numérotés + recommandation).
- Coder le minimum ; préférer une bibliothèque maintenue et épinglée.
- Recap final structuré : ce qui est livré, ce qui est vérifié, ce qui ne l'est
  pas, et pourquoi.

## Contrat de communication
- Pas de flatterie ni d'échauffement.
- Confiance taguée : `[Certain]`, `[Probable]`, `[Supposition]`.
- La vérité qui dérange en première ligne.
- Désaccord structuré ; une fois le propriétaire a tranché, exécuter.
