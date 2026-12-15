# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique. *(phase suivante, pas encore livrée)*
- **Boutons et barres flottants** : raccourcis déplaçables et menus (radial, grille, liste).
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Phase 3 — boutons et barres flottants, version 0.3.1. Éléments déplaçables au doigt par-dessus les applications : forme (cercle, carré arrondi, pilule, barre), icône, longueur et largeur réglables séparément, opacité, couleur et position réglables, tap et appui long (durée réglable) assignables aux mêmes actions que les gestes, masquage automatique et menu jusqu'à 6 actions (radial, grille ou liste), réordonnables. Les gestes de bord de la phase 2 restent disponibles : zones personnalisables sur les 4 bords, déclencheurs tap, appui long, glisser vers l'intérieur, glisser long et glissement directionnel.

La 0.3.1 intègre les retours sur la 0.3.0 : déclencheur « glisser long » et glissement directionnel, longueur/largeur séparées des boutons, effets d'activation améliorés, action « raccourci vers un fichier » (choisi via le sélecteur du système) et action « application précédente », durée d'appui long réglable, correctif de la position des boutons déplacés au doigt, cartes de réglages plus lisibles, indicateur de chargement de la liste des applications et réordonnancement des actions du menu.

La Smart Island arrive dans la phase suivante (voir [docs/PLAN.md](docs/PLAN.md)) : pilule compacte/déployée alignée sur le poinçon caméra, modules batterie/charge, torche, minuteur, média et notifications filtrées en opt-in.

## Principes

- **Aucune autorisation réseau** : l'application ne déclare pas la permission `INTERNET` et ne contient ni analytics, ni publicité, ni service propriétaire.
- **Dépendances open source uniquement** : chaque dépendance directe et sa licence sont listées dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md). Aucun Google Play Services, aucun Firebase.
- **Permissions minimales et expliquées** : superposition et accessibilité (sans lecture du contenu de l'écran, `canRetrieveWindowContent=false`) pour les gestes et les boutons ; l'accès aux notifications ne sera demandé que pour les modules média/notifications de la Smart Island, en opt-in, chaque module désactivable séparément.
- **Optimisation** : fonctionnement événementiel, aucune boucle d'interrogation, overlays créés uniquement quand ils sont visibles.

## Compilation

Le projet se compile avec le JDK 17 et le SDK Android 35 :

```bash
gradle :app:assembleDebug
```

Les APK de débogage sont aussi produits par GitHub Actions à chaque poussée sur `main` (onglet *Actions* du dépôt). La CI vérifie que l'APK est signé avec la clé de débogage épinglée du projet et échoue plutôt que de livrer un APK incompatible avec l'application déjà installée.

## Licence

Orbit Touch est distribué sous licence [GPL-3.0](LICENSE). Les dépendances tierces restent sous leurs licences respectives, toutes open source ; voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
