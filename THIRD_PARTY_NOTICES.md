# Crédits open source

> **Attention : Code généré par IA**

## Indépendance du projet

**Ocelys est un projet indépendant, développé par Mialai avec l'aide
d'une IA. Il n'est ni affilié à Smart Island, Aura Island, Side Dock,
Breezy Weather, Tasks.org, Kvaesitso, Cuscon ou Halo, ni approuvé ou soutenu
par ces projets ou leurs auteurs.** Les crédits ci-dessous sont une
attribution de licence et d'inspiration, pas un soutien de ces projets
envers Ocelys. Leurs noms ne sont cités qu'à titre de crédit et de
référence factuelle ; aucune marque, aucun logo, aucune capture ni
aucun texte propriétaire n'est repris.

## Crédits

- **Smart Island** — © Animesh Gupta (agupta07505), GPL-3.0.
  https://github.com/agupta07505/SmartIsland — le code dérivé de Smart
  Island est utilisé sous licence GPL-3.0 : en-têtes d'origine
  conservés, modifications marquées dans les fichiers touchés, licence
  complète dans `LICENSE`.
- **Aura Island** — pixelpulsegb, MIT. Idées adaptées dans Orbit Touch
  0.9.0 (devenu Ocelys) (pilule divisée, règles contextuelles, etc.) ;
  aucun code repris, crédit d'inspiration uniquement.
- **Side Dock / Arc** — inspiration créditée pour le menu en arc et le
  dock d'Orbit Touch, devenu Ocelys (aucun code repris).
- **Breezy Weather** — LGPL-3.0. Intégration locale opt-in via son
  partage de données Gadgetbridge ; aucun code repris, Ocelys indépendant
  et non affilié.
- **Tasks.org** — GPL-3.0. Lecture locale opt-in via son fournisseur de
  contenu OpenTasks ; aucun code repris, Ocelys indépendant et non affilié.
- **Cuscon et packs d'icônes Android** — compatibilité locale opt-in
  (idée 45) : Ocelys lit l'appfilter du pack installé choisi par
  l'utilisateur, sur place, sans copier ni redistribuer ses images ;
  aucun code repris, Ocelys indépendant et non affilié à Cuscon ni
  aux autres packs.
- **Kvaesitso** — inspiration pour ces intégrations locales ; aucun code
  repris.
- **Morphix et Freefall** (MIT) — étudiés pour la sécurité tactile des
  fenêtres superposées ; aucun code repris.
- **Halo** — Yogesh Paliyal, MIT. https://github.com/yogeshpaliyal/Halo
  Principe de flux tactile seulement : la fenêtre ayant reçu
  ACTION_DOWN garde le geste pendant qu’un menu/curseur est dessiné
  dans une fenêtre non tactile. Réimplémentation indépendante pour
  le rail de défilement et la bulle orbitale Ocelys ; aucun code, texte ou asset repris,
  crédit d’inspiration uniquement, projet non affilié.
- AndroidX / Jetpack Compose / Material 3 / Hilt / DataStore — Apache-2.0.
- Polices Inter Display, Lora, Poppins — SIL OFL 1.1 (voir
  `NOTICE.md` et `THIRD_PARTY_FONTS.md`).

Aucune dépendance propriétaire, aucun Play Services, aucune analytics.
Shizuku et HiddenApiBypass ont été entièrement retirés du code (aucun
stub, aucune carte, aucune chaîne) ; ils ne sont mentionnés ici et dans
le README qu'à titre historique, pour expliquer cette exclusion.

## OCR local (1.11.0)

- Tesseract OCR 5 et Tesseract4Android (Adaptech), Apache-2.0 ;
  Leptonica (BSD), libjpeg et libpng (licences libres respectives),
  embarqués par Tesseract4Android.
- Modèles `tessdata_fast` anglais/français, Apache-2.0, non
  embarqués : téléchargés par l'application séparée Ocelys
  Downloader puis transférés localement, empreintes vérifiées.
