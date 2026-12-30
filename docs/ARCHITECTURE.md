# Architecture d'Ocelys

Attention : Code généré par IA

## Base

- Clone réel de Smart Island 7.9.2 (GPL-3.0, © Animesh Gupta),
  purgé : aucune permission `INTERNET`, pas de Shizuku ni
  HiddenApiBypass, pas de localisation, pas d'usage-stats, pas de
  `WRITE_SECURE_SETTINGS`, pas de météo/géolocalisation réseau, pas
  de vérification de mise à jour en ligne. Gardes CI contre le
  retour de ces éléments.
- Namespace amont conservé `com.agupta07505.smartisland`, en-têtes
  GPL conservés, modifications marquées dans les fichiers touchés.
- `applicationId` historique `dev.miai.orbittouch`, conservé pour
  installer par-dessus les versions précédentes, réglages inclus.
- Ancienne version 0.9.0 (avant refonte) : tag `v0.9.0`, branche
  `archive/0.9.0`. La refonte est devenue `main` le 2026-12-17.
- Projet indépendant, non affilié aux projets cités pour les
  crédits (Smart Island, Aura Island, Side Dock / Arc, Breezy
  Weather, Tasks.org, Kvaesitso, Tesseract, polices OFL) ; voir
  `THIRD_PARTY_NOTICES.md`.

## Surfaces

Île dynamique (notifications, activités en direct, widgets au
repos), gestes de bord (4 bords × 3 segments, 9 déclencheurs),
éléments flottants (boutons, barres, menu en arc, dock), panneaux
bornés, bande de statistiques fine, épingles par capture d'écran au
premier plan (consentement explicite et révocable, désactivées par
défaut), aperçu des gestes de bord (désactivé par défaut). Chaque
fonctionnalité est activable/désactivable séparément, jamais
imposée. Invariants tactiles : voir `SECURITE-TACTILE.md`.

## Catalogue d'actions mutualisé

Un seul catalogue partagé par gestes, île, éléments, macros,
gestes composés, gestes deux doigts et démos : même sélecteur,
recherche insensible aux accents, catégories, favoris et récents.
La liste des actions ne vit que dans les Démonstrations (pas de
menu Actions séparé). Macros et automatisation visuelle sont
distinctes : l'automatisation réagit à du texte/description à
l'écran, désactivée par défaut, confirmation forcée pour les
libellés sensibles, journal local jamais exporté.

## Réglages

- Réglage global par famille + exceptions par fonctionnalité, puis
  exceptions par application : badges « Global » / « Suit le
  global » / « Exception », valeur effective affichée, retour au
  global évident. Un réglage qui s'enregistre sans effet visible
  est un bug.
- Grandes sections dépliantes : enroulé = titre seul, état
  mémorisé, la recherche retrouve un réglage en section enroulée.
- Noir complet OLED sans dégradé en option (île, options,
  panneaux). Nouvelles chaînes en français uniquement ; les autres
  locales retombent sur l'anglais hérité.

## Accessibilité

`canRetrieveWindowContent=true` est conservé : la détection du
volet de notifications et de l'application au premier plan lit le
package des fenêtres ; le passer à `false` sans réécrire ces
détections casserait l'île. Capacités déclarées mais dormantes
(capture d'écran pour épingles/OCR, gestes injectés pour le
panneau de défilement) : utilisées seulement sur action explicite
de l'utilisateur. Mots de passe jamais lus. Détail :
`PRIVACY.md`.

## Sauvegarde

Export/import manuel JSON, format Ocelys actuel seulement, rien
d'automatique. Les anciennes sauvegardes Orbit/Smart Island sont
refusées sans modifier les réglages. Les consentements sensibles
(capture, OCR) ne sont jamais accordés par un import.

## Intégrations locales (aucun réseau côté Ocelys)

- Breezy Weather : météo via partage local, panneau et carte île,
  opt-in, absence propre si l'app n'est pas installée.
- Tasks.org : carte île en lecture seule ; le panneau dédié et
  l'écriture ont été abandonnés (voir `HISTORIQUE.md`).
- Ocelys Downloader : modèles OCR transmis en local,
  voir `EXTENSION-DOWNLOADER.md`.
- Minuteur : horloge système, aucun minuteur interne concurrent.

## Crédits : ce qui est repris, ce qui ne l'est pas

- **Code repris sous licence** : Smart Island 7.9.2, GPL-3.0,
  en-têtes d'origine conservés, modifications marquées, licence
  complète dans `LICENSE`, source complète dans ce dépôt. Ocelys
  est distribué sous GPL-3.0, compatible avec cette reprise.
- **Idées et inspiration, aucun code repris** : Aura Island (MIT),
  Side Dock / Arc, Kvaesitso, Morphix, Freefall et Halo (MIT, principe de flux tactile du rail de défilement et de la bulle orbitale seulement, aucun code repris).
- **Intégrations locales via interfaces publiques** : Breezy
  Weather (LGPL-3.0, partage local Gadgetbridge) et Tasks.org
  (GPL-3.0, fournisseur de contenu OpenTasks, carte île en lecture
  seule ; panneau et écriture abandonnés). Aucun code de ces
  projets n'est inclus dans Ocelys.
- **Dépendances** : AndroidX/Compose/Hilt/DataStore et Tesseract
  (Apache-2.0), polices Inter/Lora/Poppins (SIL OFL 1.1) ; détail
  dans `DEPENDENCIES.md` et `THIRD_PARTY_NOTICES.md`.
- **Indépendance** : Ocelys est indépendant, non affilié, non
  approuvé et non soutenu par ces projets ni leurs auteurs. Leurs
  noms ne sont cités qu'à titre de crédit et de référence
  factuelle ; aucune marque, aucun logo, aucune capture ni aucun
  texte propriétaire n'est repris.
