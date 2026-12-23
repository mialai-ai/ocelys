# Historique et décisions

Attention : Code généré par IA

Synthèse datée ; le détail version par version vit dans les notes
de pré-release GitHub. « Livré à tester » ne vaut pas « corrigé ».

## Étapes

- 2026-12-13 : demande initiale (Orbit Touch), Kotlin/Compose,
  gestes de bord, boutons flottants, île maison.
- 2026-12-16 : île maison jugée insuffisante ; audit puis clone
  réel de Smart Island 7.9.2 purgé (réseau, Shizuku,
  HiddenApiBypass, permissions sensibles retirés), réintégration
  par étapes testables, renommage Ocelys, logo « Pulsar ».
  Blocage tactile total le soir même : garde-fous et raccourci
  d'urgence, voir `SECURITE-TACTILE.md`.
- 2026-12-17 : la refonte devient `main` (1.0.0-refonte.16 puis
  1.1.0) ; panneaux discrets très arrondis animés ; réglages
  globaux + exceptions ; personnalisation par application ;
  automatisation visuelle ; épingles d'abord en texte, rejetées,
  refaites en vraies captures au premier plan (1.3.0, consentement
  explicite, désactivées par défaut).
- 2026-12-18 : batterie et volet de notifications en priorité
  (quiescence écran éteint, découplage dessin/tactile) ;
  traduction d'écran par dictionnaire local livrée honnêtement
  nommée, aucun moteur neuronal léger sans réseau (voir
  `PRINCIPES.md`).
- 2026-12-19 : « tout sauf le non prioritaire » (1.5.0) ; gestes
  composés, motifs haptiques, tiroir d'applications (1.6.0) ;
  gestes deux doigts, retour visuel, icônes personnalisées
  compatibles packs d'icônes type Cuscon (1.7.0) ; build release
  R8 signé même clé pour les mesures batterie (1.7.1).
- 2026-12-20 : refonte batterie de fond (1.8.0) ; masquage
  intelligent par contexte (1.9.0) ; épingles zone libre dessinée
  + annotations, raccourcis internes des apps, outils
  boussole/niveau/règle/lampe (1.10.0, stable Obtainium) ; OCR
  local Tesseract via Ocelys Downloader (1.11.0) ; signature
  stable de l'extension épinglée (1.11.1) ; pré-release Obtainium
  automatique à chaque mise à jour ; métadonnées F-Droid préparées,
  rien déposé.
- 2026-12-21 : rafales de correctifs île/notifications/gestes ;
  aperçu et exploration des gestes de bord livré à tester
  (1.11.37, désactivé par défaut), crash d'attachement de fenêtre
  corrigé à tester (1.11.39) ; veille hebdomadaire des releases
  Smart Island (samedi matin, signaler seulement un correctif
  pertinent, jamais intégrer du code amont sans accord).
- 2026-12-22/23 : traque batterie instrumentée (coûts CPU par
  ligne, bissection, traces), voir `BATTERIE.md` ; durcissement
  1.11.56 livré à tester.

## Abandons assumés (ne pas reproposer sans demande explicite)

- Panneau Tasks.org et écriture Tasks.org : panneau jugé
  décoratif, abandonné le 2026-12-19 ; reste la carte île en
  lecture seule. Remplacé par l'action « ouvrir une app en fenêtre
  flottante » (limite honnête : le système peut ouvrir en plein
  écran).
- Menu bêta d'édition visuelle commune : « ne marche pas du
  tout », retiré le 2026-12-20, garde CI anti-réapparition.
- Épingles texte (substitut sans capture) : abandonnées, vraies
  captures seulement, ou rien.
- Support des anciennes sauvegardes Orbit/Smart Island, zones
  libres, gestes multi-doigts tout écran, mode île sans
  accessibilité, compagnon animal, API de cartes personnalisées,
  QR codes (partage/transfert), verrouillage biométrie,
  accessibilité renforcée, gravité par accéléromètre permanent.
- Anciennes options appréciées restent proposées à côté des
  nouvelles quand elles fonctionnent ; un abandon se fait
  proprement, code mort retiré, sans casser les réglages.
