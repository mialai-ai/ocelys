# Crédits open source

> **Attention : Code généré par IA**

## Indépendance du projet

**Ocelys est un projet indépendant, développé par Miai avec l'aide
d'une IA. Il n'est ni affilié à Smart Island, Aura Island ou Side Dock,
ni approuvé ou soutenu par ces projets ou leurs auteurs.** Les crédits
ci-dessous sont une attribution de licence et d'inspiration, pas un
soutien de ces projets envers Ocelys.

## Crédits

- **Smart Island** — © Animesh Gupta (agupta07505), GPL-3.0.
  https://github.com/agupta07505/SmartIsland — le code dérivé de Smart
  Island est utilisé sous licence GPL-3.0 : en-têtes d'origine
  conservés, modifications marquées dans les fichiers touchés, licence
  complète dans `LICENSE`.
- **Aura Island** — pixelpulsegb, MIT. Idées reprises dans Orbit Touch
  0.9.0 (devenu Ocelys) (pilule divisée, règles contextuelles, etc.), créditées comme
  inspiration.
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
