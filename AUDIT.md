# Audit du code Ocelys

Date : 2026-12-23 — version de `main` `0afce4c` (1.11.57), dépôt synchronisé (`fetch` + `pull --ff-only`, déjà à jour).
Périmètre : audit statique ciblé de `app/src/main` (640 fichiers Kotlin, ~160 000 lignes), en deux passes :
1. manifest/permissions, persistance, backup/restauration, patterns à risque ;
2. receivers, base d'historique, lancement d'intents/apps, stores JSON, enregistrement des récepteurs (API 33+).
Nature : rapport en lecture seule, aucun code modifié, aucun commit.

## Méthodologie

- Manifest, permissions, composants exportés.
- Persistance : DataStore, backup/restauration JSON, stores.
- Patterns à risque : `!!`, `catch` génériques, `TODO/FIXME`, réseau, `Runtime.exec`, lectures de fichiers non bornées.
- Croisement avec `docs/BUGS-CONNUS.md`.

## Findings

### F1 — Import de sauvegarde sans limite de taille (moyen)

`app/src/main/java/com/agupta07505/smartisland/ui/sections/BackupRestoreSection.kt:336-339`

`readText()` lit l'intégralité du fichier sélectionné sans borne : un fichier volumineux ou corrompu peut provoquer un OOM. Le JSON est en outre conservé dans `rememberSaveable` (`pendingRestoreJson`), ce qui expose à une `TransactionTooLargeException` à la recréation de l'activité si le JSON dépasse ~1 Mo (limite Binder).

Solution : borner la lecture (ex. 1–2 Mo, via la taille du descripteur de fichier ou une lecture tronquée) et ne pas stocker le JSON complet dans l'état saveable (le relire depuis l'URI ou le garder en mémoire non saveable).

### F2 — Restauration partielle silencieuse (moyen)

`BackupRestoreSection.kt:132-200`

Sur confirmation, `repository.restoreSettings(...)` est suivi d'un unique `runCatching` global pour les sections additionnelles (gestes, éléments, outils, profils d applications, gravité, épingles, automatisation visuelle). Toute exception y est avalée et le toast `toast_backup_restored_success` est affiché inconditionnellement : l'utilisateur voit « restauré avec succès » même si une section a échoué.

Solution : traiter chaque section séparément, journaliser les échecs via `AppLogRecorder`, et afficher un toast mitigé (« restauré partiellement : … ») en cas d'échec partiel.

### F3 — Receiver exporté sans contrôle d'expéditeur (faible à moyen)

`app/src/main/java/com/agupta07505/smartisland/service/Integrations.kt:276-290`, `AndroidManifest.xml`

`BreezyWeatherReceiver` est `exported=true` sans permission : toute application peut émettre le broadcast Gadgetbridge avec un JSON météo factice, persisté par `BreezyStore.save` si le panneau Breezy est activé. Le parsing défensif (`runCatching`, bornes de taille et de valeurs) limite l'impact à de la désinformation affichée sur l'île, pas à un crash.

Solution : protéger le broadcast par une permission `signature`, ou vérifier l'expéditeur ; à défaut, documenter explicitement le risque résiduel (contrainte : Gadgetbridge doit pouvoir émettre).

### F4 — `!!` fragiles, bien que gardés (faible, 17 occurrences)

Toutes les occurrences vérifiées sont protégées par une condition, mais le pattern est fragile (pas de smart cast à travers une `var` ou un booléen intermédiaire) :

- `service/NotificationClockReader.kt:282` — `timerViewShownMs!!`
- `service/ScreenshotPinCapture.kt:767-768` — `selection!!` (deux fois, `var` mutable)
- `ui/PulsePeakLayer.kt:412,418` — `artist!!`
- `ui/IslandCardHost.kt:117` — `closingList!!`
- `ui/OverlayTouchLayers.kt:233` — `shell!!, cutout!!` (garde via `swap`)
- `ui/expanded/BluetoothRingExpanded.kt:80` — `batteryLevel!!` (garde via `showBattery`)
- `data/SmartIslandSettings.kt:426` — `notification!!` (nullable implicite via `eventColorFor`)
- `util/AppLogRecorder.kt:186,270` — `timestampFormat.get()!!`
- `util/BatteryDiagnostics.kt:1372` — `autoStart!!`
- `data/FoldProfiles.kt:124` — `b!!` ; `model/ShellSwap.kt:44` — `s.incoming!!`
- `model/StatsStrip.kt:132` — `packageName!!` ; `model/OtpCodes.kt:61,64` — `groups[1]!!`

Solution : extraire dans une variable locale immutable smart-castable (`val s = selection; if (s != null) …`) ou utiliser `?.let`.

### F5 — TODO non résolus identifiant des bugs connus (faible)

- `ui/OverlayTouchLayers.kt:238` — un tap normal fait parfois clignoter les cartes au lieu de les échanger.
- `model/ExternalTorchDetector.kt:73` — détection du torch externe instable (« flaky »).
- `model/SwapBlur.kt:26` — flou au swap désactivé (faux positifs au démarrage à froid).

### F6 — Rétention de l'historique des notifications sans bornage (faible)

`data/SmartIslandSettingsRepository.kt:672-673`

`setNotificationHistoryRetentionHours` utilise `put` sans coercition, contrairement aux autres setters comparables (`putClamped`). Une valeur arbitraire (par exemple via un import de backup) est stockée telle quelle.

Solution : utiliser `putClamped` avec des bornes explicitement définies.

### F7 — `Runtime.exec("logcat")` sans timeout (info)

`util/AppLogRecorder.kt:310`

La capture logcat du processus n'a pas de timeout : si le processus `logcat` bloque, il peut rester vivant. La lecture des logs de son propre PID reste possible sur Android moderne.

Solution : ajouter un `waitFor` avec timeout et détruire le processus en conséquence.

### F8 — Acceptation de backup trop permissive (info)

`BackupRestoreSection.kt:345-350`

La présence de la clé `orbitGestures` suffit à accepter un fichier comme sauvegarde Ocelys actuelle, y compris d'anciens exports Orbit que la documentation dit refusés.

Solution : exiger le marqueur `ocelysBackup == 1` uniquement.

### F9 — Permission `CHANGE_WIFI_STATE` manquante : toggle Wi-Fi cassé sur Android 8/9 (moyen)

`app/src/main/java/com/agupta07505/smartisland/util/UtilityActions.kt` (`toggleWifi`), `app/build.gradle.kts` (`minSdk = 26`), `AndroidManifest.xml`

Sur Android < 10 (API 26–28, encore supportés), `toggleWifi` appelle `WifiManager.setWifiEnabled`, qui exige la permission `android.permission.CHANGE_WIFI_STATE` — absente du manifest. Résultat : `SecurityException` avalée par `runCatchingLogged`, le toggle Wi-Fi échoue silencieusement sur Android 8/9. Sur API 29+ le panneau système est utilisé, donc pas affecté.

Solution : déclarer `CHANGE_WIFI_STATE` (permission « normal », accordée à l'installation), ou ouvrir `Settings.Panel.ACTION_WIFI` sur toutes les versions.

### F10 — « Clear cache » supprime les exports CSV partagés (moyen)

`UtilityActions.kt` (`clearBackground`), `ui/sections/SecretRoadmap.kt:374`, `res/xml/file_paths.xml`

`clearBackground` exécute `context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }` : tout le cache est supprimé, y compris `cacheDir/exports/`, qui est précisément le dossier déclaré dans `file_paths.xml` pour le FileProvider de partage du CSV « écran secret » (DEMANDE-001). Lancer l'utilitaire « Clear cache » pendant qu'un export CSV est partagé invalide l'URI `content://` et détruit le fichier.

Solution : ne purger que les sous-dossiers de cache temporaires connus (ou un dossier dédié), en préservant `exports/` ; idéalement déplacer les exports vers `filesDir` et ne déclarer que ce sous-dossier au FileProvider.

### F11 — Erreurs de parsing JSON avalées sans log dans les stores (faible)

`data/ToolsStore.kt:35-38`, `data/PinsStore.kt` (même pattern), `EdgeGestureStore`, `ElementsStore`, etc.

Les stores font `quietly { XSettings.fromJson(JSONObject(raw)) }?.let { state.value = it }` : si le JSON est corrompu, l'erreur est silencieusement ignorée, l'état reste `Default`, et `loaded = true` empêche toute relecture. La config corrompue apparaît comme « réglages par défaut » sans aucune trace, puis est écrasée au prochain `save`.

Solution : logger l'échec via `runCatchingLogged` et conserver une copie de secours du JSON brut.

### F12 — Parsing en échec des épingles → suppression de toutes les images (moyen)

`data/PinsStore.kt:44-52`, `data/PinImages.kt:84-90`

`PinsStore.load` : si le JSON stocké est illisible, `quietly` renvoie null, l'état reste `PinsSettings.Default` (liste d'épingles vide), puis `PinImages.prune(context, emptySet())` est appelé. Or `prune` supprime **tous** les fichiers de `filesDir/pins` dont le nom n'est pas dans l'ensemble à conserver — donc toutes les images d'épingles existantes sont définitivement effacées, alors que le JSON (corrompu) les référence encore. Un write tronqué (`apply()` asynchrone + crash) peut provoquer ce cas.

Solution : ne lancer `prune` qu'après un parsing réellement réussi (ou ne jamais pruner au `load`) ; logger l'échec de parsing.

### F13 — `NotificationHistoryDbHelper` : migration vide et conventions incohérentes (faible)

`data/NotificationHistoryDbHelper.kt`

- `onUpgrade` est vide : tout changement de schéma sans bump de `DATABASE_VERSION` plantera ; à documenter.
- Conventions de retour incohérentes : `deleteById` renvoie -1 en cas d'échec, `deleteByPackage` et `deleteOlderThan` renvoient 0 (indistinguable de « aucune ligne supprimée »).
- `markAsOpened(notificationKey)` met à jour **toutes** les lignes ayant la même clé : une notification re-postée avec la même clé marque aussi de vieilles entrées comme lues.

Solution : harmoniser les codes de retour, cibler `markAsOpened` sur l'entrée la plus récente, prévoir une migration si le schéma évolue.

### F14 — Récepteurs `EXPORTED` sur actions système `android.media` / `android.net.wifi` (info)

`util/VolumeEventMonitor.kt:354`, `util/HotspotStateMonitor.kt:106`

Les récepteurs de volume et de point d'accès hotspot sont enregistrés avec `RECEIVER_EXPORTED`. Les actions (`android.media.VOLUME_CHANGED_ACTION`, `android.net.wifi.WIFI_AP_STATE_CHANGED`) sont a priori des broadcasts système protégés, donc non usurpables — mais si l'une n'est pas dans la liste des broadcasts protégés, une app tierce pourrait falsifier l'état affiché sur l'île.

Solution : vérifier que ces actions sont bien protégées par le système, ou passer en `RECEIVER_NOT_EXPORTED` après test sur appareil.

## Points positifs constatés

- Aucune permission `INTERNET` ; `GitHubApiService` entièrement stubbé (aucun réseau).
- Pas de WebView, pas de désérialisation Java, pas de preferences en mode monde.
- Les `catch (Exception)` sont systématiques loggés via `AppLogRecorder`.
- Validation des dimensions, couleurs et noms de paquets à la lecture (`data/SettingsValidation.kt`).
- `FileProvider` non exporté, limité à `cache-path/exports/`.
- Receivers d'actions (timer, stopwatch, pense-bête) non exportés.
- Helpers de gestion des exceptions cohérents (`util/LogUtils.kt`), `CancellationException` jamais avalée dans le code suspend.
- **Passe 2** : flags `RECEIVER_NOT_EXPORTED` correctement gérés pour API 33+ aux principaux sites d'enregistrement ; `CardLinks` bloque les schémas dangereux (`intent`, `file`, `content`, `android-app`) ; `SelectionActions` borne les textes partagés/recherchés (20 000 / 500 caractères, anti-`TransactionTooLargeException`) ; `PinImages` valide les noms de fichiers (pas de path traversal) ; requêtes SQL paramétrées dans l'historique des notifications (pas d'injection SQL).

## Rappels : bugs connus documentés (`docs/BUGS-CONNUS.md`)

- Ouvert prioritaire : batterie écran allumé toujours élevée (BUG-020, durcissement 1.11.56 à tester sur appareil).
- Plusieurs familles de correctifs « livrés à tester », verdict device en attente.
- Limites honnêtes : aucun test appareil côté développement, F-Droid/Tesseract via JitPack bloquant probable.

## Maintenance

8 PR Dependabot ouvertes sur `mialai-ai/ocelys` (Kotlin 2.5.0, Compose BOM, AGP 9.5.3, actions GitHub) — à relire séparément de cet audit.
