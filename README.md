# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique.
- **Boutons et barres flottants** : raccourcis déplaçables et menus (radial, grille, liste).
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Phase 4 — Smart Island, version 0.4.0. Pilule en superposition en haut de l'écran, états compact et déployé au toucher, alignement sur le poinçon caméra quand il est détecté, position, taille et opacité réglables. File de priorité : minuteur, notification, média, charge, lampe torche, puis horloge et batterie au repos. Modules désactivables séparément : batterie/charge, lampe torche (état et bascule depuis l'île déployée), minuteur (durée, démarrage, pause, réinitialisation), média et notifications filtrées en opt-in.

La 0.4.0 intègre aussi les retours sur la 0.3.1 : écran de configuration du menu des boutons refait (déclencheurs en grille lisible, entrées pleine largeur), masquage automatique rétractable **et** semi-transparent combinables (délai et opacité réglables), choix de l'animation d'activation (aucune, classique — l'ancienne pilule des glissements —, halo ou rebond, avec aperçu), et sauvegarde manuelle des paramètres.

Les gestes de bord (phase 2) et les boutons/barres flottants (phase 3) restent disponibles : zones personnalisables sur les 4 bords, déclencheurs tap, appui long, glisser, glisser long et directionnel ; éléments déplaçables au doigt, longueur et largeur séparées, menus radial/grille/liste jusqu'à 6 actions réordonnables.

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
