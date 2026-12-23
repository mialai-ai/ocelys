# Documentation de développement Ocelys

Attention : Code généré par IA

Index des documents du dépôt. État au 2026-12-23, version 1.11.58
livrée à tester (pré-release Obtainium), stable v1.10.0. Un correctif
« livré, à tester » n'est pas « corrigé » tant que le test sur
l'appareil de test Android 13 ne l'a pas confirmé.

## Lire d'abord

- `REGLES-PROJET.md` — unique fichier des règles de travail du
  projet dans le dépôt. Le README et les notes de version restent
  neutres et destinés aux utilisateurs.
- `PRINCIPES.md` — fluidité, sécurité, batterie, appliqués à tout
  nouveau code.
- `ARCHITECTURE.md` — base du code, surfaces, catalogue d'actions,
  réglages, sauvegarde.
- `SECURITE-TACTILE.md` — invariants des fenêtres superposées et
  raccourci d'urgence. À relire avant de toucher un overlay.

## Sujets

- `BATTERIE.md` — méthode de diagnostic, mesures, hypothèses
  prouvées / écartées / provisoires. Le problème batterie écran
  allumé n'est pas déclaré réglé.
- `batterie/` — conclusions argumentées transmissibles à un
  relecteur externe, index dans `batterie/README.md`.
- `BUGS-CONNUS.md` — familles de bugs ouvertes ou livrées à tester,
  avec le détail, pas seulement des numéros.
- `HISTORIQUE.md` — grandes étapes, décisions et abandons.
- `IDEES-ET-PRIORITES.md` — idées restantes et idées écartées à ne
  pas reproposer sans demande explicite.
- `EXTENSION-DOWNLOADER.md` — bridge local vers Ocelys Downloader
  (modèles OCR/traduction), côté Ocelys.
- `PRIVACY.md` — confidentialité et permissions.
- `DEPENDENCIES.md` — dépendances open source et licences.

## Distribution

- `DEPLOIEMENT.md` — Obtainium (canal principal) et état F-Droid.
- `FDROID.md` — préparation F-Droid, datée du 2026-12-20, aucune
  demande déposée.
- `SIGNATURE.md` — clé de signature, sauvegarde chiffrée hors
  GitHub, restauration. Aucune valeur secrète ne vit dans le dépôt.

## Ce qui ne va pas dans ce dépôt

Secrets, clés, phrases de passe, jetons, données personnelles,
conversations brutes et règles purement conversationnelles restent
hors GitHub. Les mesures brutes et journaux d'appareil aussi : seuls
les résultats synthétisés et datés sont publiés ici.
