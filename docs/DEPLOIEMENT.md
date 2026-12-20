# Déploiement — Obtainium et F-Droid

Attention : Code généré par IA

Dépôt : https://github.com/mialai-ai/ocelys (renommé depuis
`orbit-touch`, même historique, mêmes secrets CI, même signature
épinglée : installation par-dessus, réglages conservés).

## Obtainium (canal principal)

Les pré-releases GitHub automatiques sont **en pause** : un push
sur `main` ne publie que les artefacts des Actions. Seul un tag
`vX.Y.Z` publie une release stable pour Obtainium.

Une release GitHub stable est publiée par la CI quand un tag
`vX.Y.Z` est poussé sur `main` : un seul APK release signé,
nommé `ocelys-X.Y.Z.apk`, notes de version jointes. Obtainium
suit alors les releases du dépôt :

```
https://github.com/mialai-ai/ocelys
```

Dans Obtainium : Ajouter une application, coller cette adresse,
source GitHub. L'APK de release est signé par la même clé
épinglée que les builds CI : mise à jour par-dessus, réglages
conservés.

## F-Droid — préparé, non soumis

Métadonnées Fastlane complètes (fr-FR, en-US : titre, descriptions,
changelog par versionCode, icône 512) et brouillon fdroiddata dans
`docs/FDROID.md`, avec justification accessibilité/superposition,
licences et crédits, et l'état honnête du build reproductible
(bloquant probable : Tesseract4Android via JitPack avec natives
précompilées). Captures d'écran réelles restantes à fournir.
**Aucune demande déposée** : le dépôt attend le feu vert explicite
de Miai. Obtainium reste le canal principal.
