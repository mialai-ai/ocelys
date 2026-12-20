# F-Droid — préparation (non soumis)

> **Attention : Code généré par IA**

État au 2026-12-20, version 1.11.0 (versionCode 53) : métadonnées
préparées, **aucune demande déposée**. Le dépôt de la demande attend
le feu vert explicite de Miai. Obtainium reste le canal principal,
avec pré-release GitHub à chaque mise à jour (règle permanente de
Miai, voir `docs/DEPLOIEMENT.md`).

Dépôt : https://github.com/mialai-ai/ocelys
ApplicationId : `dev.miai.orbittouch` (historique, conservé pour
installer par-dessus). Licence : GPL-3.0 (voir `LICENSE`).

## Métadonnées Fastlane (dans ce dépôt)

`fastlane/metadata/android/fr-FR/` et `en-US/` :

- `title.txt` : Ocelys
- `short_description.txt` : 72 caractères en français, 66 en anglais
  (limite F-Droid : 80)
- `full_description.txt` : fonctionnalités, aucune permission
  réseau, justification accessibilité et superposition, mention
  « Attention : Code généré par IA », indépendance et crédits
- `changelogs/53.txt` : notes de la 1.11.0 (à ajouter à chaque
  version, nommé par versionCode)
- `images/icon.png` : 512 × 512, rendue depuis le vectoriel
  « Pulsar » du lanceur

Manquant : captures d'écran réelles
(`images/phoneScreenshots/1.png`, etc.). À prendre sur l'appareil de
Miai, sans notification personnelle visible ; aucune capture
fabriquée ne sera présentée comme réelle.

## Brouillon de métadonnées fdroiddata

À déposer tel quel, le moment venu, dans
`metadata/dev.miai.orbittouch.yml` du dépôt fdroiddata, après
relecture par Miai :

```yaml
Categories:
  - System
License: GPL-3.0-only
AuthorName: Miai
SourceCode: https://github.com/mialai-ai/ocelys
IssueTracker: https://github.com/mialai-ai/ocelys/issues
Changelog: https://github.com/mialai-ai/ocelys/releases

AutoName: Ocelys

RepoType: git
Repo: https://github.com/mialai-ai/ocelys.git

Builds:
  - versionName: 1.11.0
    versionCode: 53
    commit: v1.11.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 1.11.0
CurrentVersionCode: 53
```

Points à confirmer avant dépôt : la catégorie exacte, le tag
`v1.11.0` sur le commit livré, et `GPL-3.0-only` contre
`GPL-3.0-or-later` selon l'intention de Miai et de l'amont
Smart Island (le fichier `LICENSE` est le texte GPL-3.0).

## Justification accessibilité et superposition

Reprise dans la description complète, en résumé : l'accessibilité
détecte l'application au premier plan et le volet de notifications,
reçoit les gestes de bord, exécute les actions choisies par
l'utilisateur et, avec consentement explicite et révocable
uniquement, capture une zone pour les épingles ou lit le texte
visible pour le copier ou l'OCR local ; les mots de passe ne sont
jamais lus. La superposition dessine l'île et les surfaces
flottantes, bornées à leur surface visible, non focalisables hors
saisie, fermées automatiquement, coupées par la séquence physique
d'urgence Volume haut, bas, haut, bas. Aucune permission
`INTERNET`, aucun pistage, aucune publicité, aucun compte.
`canRetrieveWindowContent=true` est nécessaire aux détections
ci-dessus ; voir `docs/PRIVACY.md`.

Anti-features : aucune connue à déclarer (pas de pistage, pas de
publicité, pas de service non libre, pas de contenu non libre).
L'OCR optionnel dépend de modèles téléchargés par l'application
séparée Ocelys Downloader, jamais par Ocelys ; à signaler à la
revue en toute transparence.

## Build reproductible — état honnête

En place : wrapper Gradle avec `distributionSha256Sum` épinglée,
versions de dépendances toutes épinglées dans les fichiers Gradle,
`dependenciesInfo` exclu de l'APK, aucune permission réseau,
signature de release vérifiée en CI contre l'empreinte épinglée.

Pas encore prouvé, et bloquants probables à la revue :

1. **Tesseract4Android vient de JitPack** et embarque des
   bibliothèques natives précompilées (Tesseract, Leptonica,
   libjpeg, libpng). F-Droid construit depuis les sources et
   refuse en principe les binaires précompilés et les dépôts non
   standards. Pistes : construire Tesseract depuis les sources
   dans la recette, ou un flavor sans OCR pour F-Droid, ou
   renoncer à F-Droid pour garder l'OCR. Décision de Miai.
2. **Chaîne d'outils récente** : AGP 9.1.1, Kotlin 2.3.21,
   compileSdk 36. Le serveur de build F-Droid doit les supporter ;
   à vérifier au moment du dépôt, sans rétrograder au détriment
   du fonctionnement sur l'appareil de Miai.
3. **Signature** : l'APK GitHub/Obtainium est signé par la clé
   épinglée du projet. Un APK F-Droid signé par F-Droid ne
   s'installerait pas par-dessus (désinstallation, réglages
   perdus), sauf build reproductible vérifié permettant la
   signature du développeur — non prouvé à ce jour.
4. Pas de `gradle/verification-metadata.xml` : les empreintes des
   dépendances ne sont pas encore épinglées. À générer avec
   `./gradlew --write-verification-metadata sha256` sur une
   machine avec JDK, puis à relire avant commit.

## Reste à faire avant tout dépôt

1. Feu vert explicite de Miai.
2. Captures d'écran réelles sans données personnelles.
3. Trancher le point Tesseract/JitPack ci-dessus.
4. Tag de version sur le commit livré et notes de version.
5. Compte GitLab et réponses à la revue F-Droid (délai et refus
   possibles, aucune acceptation promise).
