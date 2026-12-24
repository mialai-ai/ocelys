<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="108" height="108" alt="Ocelys Logo" />
</p>

<h1 align="center">Ocelys</h1>

<p align="center">
  <strong>Une île dynamique Android lightweight, locale et personnalisable — notifications, gestes de bord, éléments flottants, OCR et plus.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&labelColor=1e1e2e&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/License-GNU%20GPLv3-3b82f6?style=for-the-badge&labelColor=1e1e2e&logo=gnu&logoColor=white" alt="GNU GPLv3" />
  <img src="https://img.shields.io/badge/Code%20generated%20by%20AI-F59E0B?style=for-the-badge&labelColor=1e1e2e&logo=openai&logoColor=white" alt="AI Generated Code" />
  <img src="https://img.shields.io/badge Network-Zero%20Permissions-E11D48?style=for-the-badge&labelColor=1e1e2e&logo=protonvpn&logoColor=white" alt="Zero Network" />
</p>

<p align="center">
  <a href="#quest-ce-que-cest">Qu'est-ce que c'est</a> &bull;
  <a href="#fonctionnalités">Fonctionnalités</a> &bull;
  <a href="#confidentialité--permissions">Confidentialité</a> &bull;
  <a href="#building-from-source">Build</a> &bull;
  <a href="#dépendances">Dépendances</a> &bull;
  <a href="#code-généré-par-ia">Code IA</a>
</p>

---

> **⚠️ Attention : Code généré par IA**
>
> Ocelys est un projet indépendant développé par Miai **avec l'aide d'une IA**. Tout le code a été généré ou assisté par IA.

---

## Qu'est-ce que c'est

Ocelys est une refonte indépendante de **Smart Island** (© Animesh Gupta, GPL-3.0), purgée de toutes les permissions réseau et ré-imaginée avec de nouvelles fonctionnalités : gestes de bord, éléments flottants, OCR local, automatisation visuelle et plus.

Everything happens on your device. **Aucune permission `INTERNET`, aucun compte, aucune analytics, aucun cloud.**

---

## Fonctionnalités

### Île dynamique
Notifications, média, appels et activités en direct autour du cutout caméra. Widgets au repos (horloge, météo locale via Breezy Weather, batterie, prochain réveil, vitesse réseau, DND).

### Gestes de bord
**12 zones** (4 bords × 3 segments), **9 déclencheurs** par zone (swipe, tap, double-tap, maintain, etc.). Chaque zone assigne une action depuis le catalogue mutualisé. Aperçu des gestes avec retour visuel (pilule, halo, rebond, onde). **Désactivés par défaut.**

### Éléments flottants
Boutons flottants, barres, **menu en arc** (inspiré Side Dock/Arc) et **dock escamotable**. Plusieurs exemplaires, formes personnalisables (cercle, arrondi, pilule, carré). **Désactivés par défaut.**

### Catalogue d'actions mutualisé
Un seul catalogue partagé par gestes, île, éléments, macros et démos : recherche insensible aux accents, catégories, favoris et récents.

**Actions disponibles** : navigation (retour, accueil, récents, écran split), système (notifications, paramètres rapides, capture, verrouillage, lampe torche, DND), média (volume, play/pause, suivant/précédent), ouverture d'apps (normale, flottante, split pair, fichier, dossier, paramètres), outils (macros, presse-papiers, panneaux volume/luminosité), île (balayages).

### OCR local (Tesseract)
Reconnaissance de texte **100% locale** via Tesseract 5. Capture d'écran au premier plan sur action explicite, résultat en mémoire dans un panneau borné. Modèles anglais/français téléchargeables via **Ocelys Downloader** (extension séparée avec permission réseau).

### Traduction assistée locale
Dictionnaire embarqué anglais-français (mots et expressions courantes). Couverture affichée, mots inconnus inchangés. Ouverture dans une app de traduction installée sur appui explicite.

### Épingles par capture d'écran
Épingler une zone de l'écran au premier plan avec annotations. **Consentement explicite, désactivé par défaut, révocable.**

### Automatisation visuelle
Réagit à du texte/description à l'écran. **Désactivée par défaut**, confirmation forcée pour les libellés sensibles, journal local jamais exporté.

### Gestes composés & haptiques
Combinaisons de gestes avec motifs haptiques personnalisables. Gestes deux doigts avec retour visuel.

### Icônes personnalisées
Compatibles avec les packs d'icônes Android (type Cuscon). Lecture locale de l'appfilter, aucun code repris.

### Outils intégrés
Boussole, niveau, règle, lampe torche. Raccourcis internes des apps. Bande de statistiques fine.

### Thème & apparence
**Noir complet OLED** sans dégradé en option. Material 3, Material You (Android 12+). Polices personnalisées (Inter, Lora, Poppins embarquées, TTF/OTF supportés). Couleurs et opacité personnalisables.

### Intégrations locales
- **Breezy Weather** : météo via partage local Gadgetbridge (opt-in)
- **Tasks.org** : carte île en lecture seule (opt-in)
- **Ocelys Downloader** : modèles OCR/traduction (extension séparée)

### Sécurité tactile
**Raccourci d'urgence** : `Volume haut → bas → haut → bas` coupe tous les overlays instantanément. Invariants stricts : aucune fenêtre tactile plein écran durable, surfaces bornées à leur surface visible.

### Diagnostic batterie
Rapport intégré : CPU par fil, dessins par couche, cycle de vie des instances, export Markdown/CSV/Texte. **Désactivé par défaut.**

### Langue
**Français** (langue supportée officiellement).

---

## Confidentialité & permissions

Ocelys demande uniquement le strict nécessaire :

- **Overlay & notification access** : dessiner l'île et lire les alertes
- **Foreground service & battery** : garder le service alive
- **Accessibility** : détection du volet de notifications et app au premier plan (`canRetrieveWindowContent=true`, nécessaire au fonctionnement)
- **Calendar, Bluetooth** : uniquement pour les widgets correspondants
- **WRITE_SETTINGS** : slider de luminosité dans les utilitaires
- **Aucune permission `INTERNET`** : l'app ne peut pas accéder au réseau

Détails : [docs/PRIVACY.md](docs/PRIVACY.md)

---

## Building from source

You need the Android SDK (API 26 to 36), JDK 17 and the bundled Gradle wrapper.

```bash
git clone https://github.com/mialai-ai/ocelys.git
cd ocelys
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `gradlew.bat`. Tests and lint run with `./gradlew testDebugUnitTest lintDebug`.

Written in **Kotlin** with **Jetpack Compose** and **Material 3**, uses **Hilt** for injection, settings in **DataStore** and history in **SQLite**.

---

## Dépendances

Toutes open source, aucune propriétaire :

| Dependance | Licence | Usage |
|------------|---------|-------|
| AndroidX Compose BOM 2026.02.01 | Apache-2.0 | UI |
| Hilt 2.60.1 | Apache-2.0 | Injection de dépendances |
| DataStore Preferences 1.2.1 | Apache-2.0 | Réglages |
| Tesseract4Android 4.9.0 | Apache-2.0 | OCR local |
| Profileinstaller 1.4.1 | Apache-2.0 | Baseline profiles |
| Polices Inter/Lora/Poppins | SIL OFL 1.1 | Typographie |

**Retirées de la base Smart Island** : Shizuku, HiddenApiBypass, toute permission réseau.

Détail complet : [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md) et [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## Code généré par IA

> **Attention : Code généré par IA**
>
> Ce projet a été entièrement développé **avec l'aide d'une intelligence artificielle**. Le code, la documentation et les décisions de conception ont été générés ou assistés par IA.

Ocelys est un projet indépendant, non affilié à Smart Island, Aura Island, Side Dock, Breezy Weather, Tasks.org, Kvaesitso ou Cuscon. Voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) pour les crédits complets.

---

## Distribution

- **Obtainium** (canal principal) : `obtainium://add/https://github.com/mialai-ai/ocelys`
- **GitHub Releases** : pré-releases automatiques à chaque mise à jour
- **F-Droid** : métadonnées préparées, pas encore soumis

Extension optionnelle : [Ocelys Downloader](https://github.com/mialai-ai/ocelys-downloader) (seule app du duo avec permission réseau, pour télécharger les modèles OCR/traduction).

---

## Licence

Ocelys est licencié sous **GNU General Public License v3.0** (voir [LICENSE](LICENSE)).

Le code dérivé de **Smart Island** (© Animesh Gupta, agupta07505) est utilisé sous GPL-3.0, avec les en-têtes d'origine conservés et les modifications marquées.

Copyright (C) 2026 **Miai**. Basé sur Smart Island © 2026 Animesh Gupta.
