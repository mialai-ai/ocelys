# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique.
- **Boutons et barres flottants** : raccourcis déplaçables, menus radiaux, curseurs et sous-menus.
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Phase 1 — socle de l'application. L'interface de réglages Material 3 est en place ; les moteurs de gestes, d'overlays et de Smart Island arrivent dans les phases suivantes (voir [docs/PLAN.md](docs/PLAN.md)).

## Principes

- **Aucune autorisation réseau** : l'application ne déclare pas la permission `INTERNET` et ne contient ni analytics, ni publicité, ni service propriétaire.
- **Dépendances open source uniquement** : chaque dépendance directe et sa licence sont listées dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md). Aucun Google Play Services, aucun Firebase.
- **Permissions minimales et expliquées** : superposition, accessibilité (sans lecture du contenu de l'écran) et accès aux notifications ne seront demandés que pour les fonctions qui en ont besoin, chacune désactivable séparément.
- **Optimisation** : fonctionnement événementiel, aucune boucle d'interrogation, overlays créés uniquement quand ils sont visibles.

## Compilation

Le projet se compile avec le JDK 17 et le SDK Android 35 :

```bash
gradle :app:assembleDebug
```

Les APK de débogage sont aussi produits par GitHub Actions à chaque poussée sur `main` (onglet *Actions* du dépôt).

## Licence

Orbit Touch est distribué sous licence [GPL-3.0](LICENSE). Les dépendances tierces restent sous leurs licences respectives, toutes open source ; voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
