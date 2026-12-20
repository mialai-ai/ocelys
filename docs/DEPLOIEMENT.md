# Déploiement — Obtainium et F-Droid

Attention : Code généré par IA

Dépôt : https://github.com/mialai-ai/ocelys (renommé depuis
`orbit-touch`, même historique, mêmes secrets CI, même signature
épinglée : installation par-dessus, réglages conservés).

## Obtainium (canal principal)

Règle permanente de Miai (2026-12-20, pause précédente levée) :
à **chaque mise à jour**, l'APK release signé des Actions est
copié dans une release GitHub en **pré-release**, sauf
contre-indication de sa part. Le workflow
`.github/workflows/prerelease-obtainium.yml` le fait
automatiquement après chaque Android CI verte sur `main` (recopie
manuelle d'un run précis : écrire son identifiant dans
`.github/prerelease-request` et pousser ce fichier) : tag
`vX.Y.Z-pre`, un seul
asset `ocelys-X.Y.Z.apk`, certificat revérifié contre l'empreinte
épinglée avant publication, notes en français. Il ne brûle jamais
le tag stable et n'écrase jamais une pré-release existante de la
même version.

Annonce de livraison à Miai (précision du 2026-12-20) : donner le
lien de la **pré-release** en texte brut copiable, utile à chaque
fois. Ne **pas** redonner le lien d'ajout Obtainium
(`obtainium://add/...`) à chaque livraison : seulement s'il le
demande ou pour un nouveau dépôt.

Une release GitHub stable reste publiée par la CI quand un tag
`vX.Y.Z` est poussé sur `main` : un seul APK release signé,
nommé `ocelys-X.Y.Z.apk`, notes de version jointes. Obtainium
suit les releases du dépôt (activer « Inclure les
pre-releases » pour recevoir les pré-releases) :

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
