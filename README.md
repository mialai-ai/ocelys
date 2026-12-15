# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique.
- **Boutons et barres flottants** : raccourcis déplaçables, menus radiaux, curseurs et sous-menus.
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Phase 3 — boutons et barres flottants. Éléments déplaçables au doigt par-dessus les applications : forme (cercle, carré arrondi, pilule, barre), icône, taille, opacité, couleur et position réglables, tap et appui long assignables aux mêmes actions que les gestes, masquage automatique et menu jusqu'à 6 actions (radial, grille ou liste). Les gestes de bord de la phase 2 restent disponibles : zones personnalisables sur les 4 bords, trois déclencheurs par zone. La Smart Island arrive dans la phase suivante (voir [docs/PLAN.md](docs/PLAN.md)).

## Principes

- **Aucune autorisation réseau** : l'application ne déclare pas la permission `INTERNET` et ne contient ni analytics, ni publicité, ni service propriétaire.
- **Dépendances open source uniquement** : chaque dépendance directe et sa licence sont listées dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md). Aucun Google Play Services, aucun Firebase.
- **Permissions minimales et expliquées** : superposition et accessibilité (sans lecture du contenu de l'écran, `canRetrieveWindowContent=false`) pour les gestes ; l'accès aux notifications ne sera demandé que pour la Smart Island, chacune désactivable séparément.
- **Optimisation** : fonctionnement événementiel, aucune boucle d'interrogation, overlays créés uniquement quand ils sont visibles.

## Compilation

Le projet se compile avec le JDK 17 et le SDK Android 35 :

```bash
gradle :app:assembleDebug
```

Les APK de débogage sont aussi produits par GitHub Actions à chaque poussée sur `main` (onglet *Actions* du dépôt).

## Licence

Orbit Touch est distribué sous licence [GPL-3.0](LICENSE). Les dépendances tierces restent sous leurs licences respectives, toutes open source ; voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
