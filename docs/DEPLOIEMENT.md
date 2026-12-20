# Déploiement — Obtainium et F-Droid

Attention : Code généré par IA

Dépôt : https://github.com/mialai-ai/ocelys (renommé depuis
`orbit-touch`, même historique, mêmes secrets CI, même signature
épinglée : installation par-dessus, réglages conservés).

## Obtainium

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

## F-Droid — évaluation honnête

- Licence GPL-3.0, code source public, aucune permission réseau,
  dépendances AndroidX/Compose/Hilt libres : compatible en
  principe.
- Métadonnées Fastlane préparées dans `fastlane/metadata/android/`
  (fr-FR, en-US). Captures d'écran et icône haute résolution
  restent à fournir par Miai depuis son appareil.
- Build reproductible : pas encore prouvé. La signature actuelle
  est la clé épinglée du projet ; F-Droid signe avec sa propre
  clé, donc un APK F-Droid ne s'installerait pas par-dessus
  l'APK GitHub (désinstallation, réglages perdus), sauf build
  reproductible vérifié permettant la signature du développeur.
- Anti-features probables à déclarer : accessibilité et
  superposition sont le cœur de l'app, pas un anti-feature en
  soi, mais la revue F-Droid demandera une justification claire
  (faite dans la description) ; aucun pistage, aucune publicité,
  aucun service non libre connu.
- Reste côté Miai : décider de soumettre, fournir captures,
  répondre à la revue F-Droid (compte GitLab), accepter le délai
  et l'éventuel refus. Aucune acceptation n'est promise.
