# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique.
- **Boutons et barres flottants** : raccourcis déplaçables et menus (radial, grille, liste).
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Version 0.5.1 — polissage de la Smart Island après retours sur captures : le poinçon caméra est mesuré via DisplayCutout et réservé dans la mise en page compacte (icône à gauche du trou, valeur à droite, aucun texte dessous), fond « Noir OLED uni » par défaut (noir complet sans dégradé ni bordure, styles Dégradé et Teinté en option, halo désactivable), repos discret sans duplication de l'heure et de la batterie (widgets de repos au choix : discret, horloge, batterie, date, rotation), carte déployée en grille sans chevauchement, dialogue des applications autorisées sans grand vide, boutons du minuteur lisibles. Base 0.5.0 — refonte de la Smart Island, inspirée du design de l'application open source [Smart Island](https://github.com/agupta07505/SmartIsland) d'agupta07505 (GPL-3.0, comme Orbit Touch ; réécriture adaptée, aucune dépendance ajoutée). L'île se transforme selon l'activité : repos discret, activité compacte autour du poinçon caméra, bannière temporaire à l'arrivée d'un événement, carte déployée au toucher et bulle secondaire quand deux activités coexistent. Animations ressort (morphing largeur/hauteur/rayon, fondu et glissement du contenu), aperçu de démonstration dans les réglages, préréglages (poinçon central, coin, pilule compacte, île large), calibration de position et réglages distincts en paysage. Gestes sur l'île : tap déployer/replier, glisser haut masquer/écarter, glisser latéral changer d'activité (ou de piste en carte média déployée), appui long lanceur rapide ou réglages au choix.

Cartes des modules : média (pochette si disponible, titre, artiste, onde animée, progression, contrôles), notification (icône, application, titre, texte, ouvrir/écarter), charge/batterie (pourcentage et anneau), minuteur (anneau, pause/reprise/annulation, alerte vibrante à la fin), torche (état et bascule). File de priorité : minuteur, notification, média, charge, lampe, puis horloge et batterie. Modules désactivables séparément, média et notifications en opt-in filtrés par applications choisies, avec boutons « Tout sélectionner » et « Tout désélectionner ».

La 0.5.0 ajoute aussi : palette de couleurs élargie et sélecteur personnalisé (HSV + hexadécimal) pour l'app, les boutons flottants et l'île (fond, texte, accent, halo séparés), Material You (Android 12+), geste « glissé long » en temps pour les zones et les boutons (glisser puis maintenir, retour visuel qui se remplit, relâcher trop tôt annule), et surbrillance des actions déjà configurées dans les écrans de réglages (teinte et coche, action en cours d'édition en surbrillance forte). Les réglages 0.4.0 sont migrés et la sauvegarde JSON reste compatible.

Les gestes de bord (phase 2) et les boutons/barres flottants (phase 3) restent disponibles : zones personnalisables sur les 4 bords, déclencheurs tap, appui long, glisser, glisser long (distance et temps) et directionnel ; éléments déplaçables au doigt, longueur et largeur séparées, menus radial/grille/liste jusqu'à 6 actions réordonnables.

## Sauvegarde des paramètres

Export et import **manuels, uniquement à la demande** depuis l'écran d'accueil — aucune sauvegarde automatique en arrière-plan. Le fichier est un JSON lisible (`orbit-touch-parametres.json`) choisi via le sélecteur de fichiers du système, sans permission de stockage large. Il contient `schemaVersion`, la version de l'app et la date d'export, puis les réglages des gestes, des boutons flottants, de la Smart Island, des animations et de l'apparence, sous des clés stables.

Compatibilité entre versions : l'import ignore les champs inconnus, remplace les champs manquants ou illisibles par les valeurs par défaut, borne les valeurs numériques et demande confirmation avant de remplacer les réglages actuels. Un fichier invalide ou un schéma plus récent que celui compris par l'app est refusé avec un message clair. Les raccourcis vers un fichier contiennent une URI : après restauration, il peut falloir rechoisir le fichier, car la permission d'accès accordée par le système n'est pas transférable d'un appareil ou d'une installation à l'autre. Le compte à rebours du minuteur en cours n'est pas exporté, seule sa durée l'est.

## Principes

- **Aucune autorisation réseau** : l'application ne déclare pas la permission `INTERNET` et ne contient ni analytics, ni publicité, ni service propriétaire.
- **Dépendances open source uniquement** : chaque dépendance directe et sa licence sont listées dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md). Aucun Google Play Services, aucun Firebase.
- **Permissions minimales et expliquées** : superposition et accessibilité (sans lecture du contenu de l'écran, `canRetrieveWindowContent=false`) pour les gestes et les boutons ; l'accès aux notifications n'est demandé que si un module média/notifications de la Smart Island est activé, en opt-in, chaque module désactivable séparément, notifications filtrées par applications choisies.
- **Optimisation** : fonctionnement événementiel, aucune boucle d'interrogation, overlays créés uniquement quand ils sont visibles.

## Compilation

Le projet se compile avec le JDK 17 et le SDK Android 35 :

```bash
gradle :app:assembleDebug
```

Les APK de débogage sont aussi produits par GitHub Actions à chaque poussée sur `main` (onglet *Actions* du dépôt). La CI vérifie que l'APK est signé avec la clé de débogage épinglée du projet et échoue plutôt que de livrer un APK incompatible avec l'application déjà installée.

## Licence

Orbit Touch est distribué sous licence [GPL-3.0](LICENSE). Les dépendances tierces restent sous leurs licences respectives, toutes open source ; voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
