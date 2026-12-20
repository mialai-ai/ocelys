# Clé de signature Ocelys — sauvegarde et restauration

Attention : Code généré par IA

## État

La clé qui signe les APK Ocelys vit dans le cache GitHub Actions
(clé de cache `orbit-touch-debug-keystore-v1`), empreinte SHA-256
épinglée dans `.github/workflows/android.yml` et vérifiée sur le
keystore restauré et sur l'APK produit. Si le cache disparaît, la
CI échoue explicitement au lieu de générer une autre clé.

Le cache n'est pas un coffre : GitHub évince les caches non
utilisés depuis 7 jours. Deux protections :

1. `cache-cle-stable.yml` restaure et vérifie le cache deux fois
   par semaine.
2. `export-sauvegarde-cle.yml` (manuel) produit une sauvegarde
   chiffrée à garder hors GitHub. C'est la protection durable.

## Exporter la sauvegarde chiffrée

Prérequis : le secret de dépôt `SIGNING_BACKUP_PASSPHRASE` existe
(Settings, Secrets and variables, Actions), phrase de passe forte
gardée dans un gestionnaire de mots de passe, jamais dans le dépôt.

1. GitHub, onglet Actions, « Exporter la sauvegarde chiffrée de la
   clé », Run workflow, branche `main`.
2. Le run vérifie l'empreinte, chiffre, re-déchiffre et revérifie,
   puis publie l'artefact `ocelys-signature-sauvegarde-chiffree`
   (rétention 3 jours) et le SHA-256 du fichier chiffré dans le
   résumé du run.
3. Télécharger l'artefact, vérifier son SHA-256, garder le fichier
   `ocelys-cle-signature.keystore.enc` en deux endroits hors GitHub
   (par exemple gestionnaire de mots de passe et disque externe),
   puis supprimer l'artefact du run.

Déchiffrement local, le jour où il faut restaurer :

```sh
openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 \
  -in ocelys-cle-signature.keystore.enc \
  -out debug.keystore
keytool -list -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey
```

L'empreinte affichée doit être celle épinglée dans `android.yml`.

## Ensuite : secret GitHub de signature

Après l'export vérifié, créer dans le dépôt, depuis la sauvegarde
déchiffrée localement et son empreinte vérifiée, les secrets
`OCELYS_SIGNING_KEYSTORE_BASE64`, `OCELYS_SIGNING_STORE_PASSWORD`,
`OCELYS_SIGNING_KEY_ALIAS`, `OCELYS_SIGNING_KEY_PASSWORD`. Le
workflow basculera alors sur le secret d'abord, cache en secours
transitoire, puis le cache sera retiré après une CI verte signée
depuis le secret et un APK vérifié. Ne jamais coller ces valeurs
dans le dépôt.

## Restauration en cas de perte du cache

1. Retrouver la sauvegarde chiffrée et sa phrase de passe.
2. Déchiffrer localement, vérifier l'empreinte épinglée.
3. Recréer les quatre secrets ci-dessus.
4. Lancer la CI, vérifier empreinte du keystore, signature de
   l'APK produit, installation par-dessus et réglages conservés.
5. Sauvegarde et secret perdus tous les deux : rotation volontaire
   uniquement (`ALLOW_NEW_DEBUG_KEY=true`), nouvelle empreinte à
   épingler, désinstallation unique côté appareil. Jamais pour
   débloquer une CI.
