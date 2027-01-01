#!/usr/bin/env python3
"""Attention : Code généré par IA.

Contrôles refonte Ocelys (CI) : permissions en liste blanche,
aucune permission INTERNET, aucun code réseau/Shizuku/HiddenApiBypass,
crédits présents.
"""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
errors = []
ALLOWED = {
 "android.permission.SYSTEM_ALERT_WINDOW","android.permission.FOREGROUND_SERVICE",
 "android.permission.FOREGROUND_SERVICE_SPECIAL_USE","android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
 "android.permission.RECEIVE_BOOT_COMPLETED","android.permission.VIBRATE","android.permission.POST_NOTIFICATIONS",
 "android.permission.WRITE_SETTINGS","android.permission.KILL_BACKGROUND_PROCESSES",
 "android.permission.ACCESS_NOTIFICATION_POLICY",
 "android.permission.READ_CALENDAR","android.permission.ACCESS_NETWORK_STATE","android.permission.ACCESS_WIFI_STATE",
 "android.permission.BLUETOOTH","android.permission.BLUETOOTH_CONNECT",
 # Tasks.org lecture opt-in (intégration locale, aucun réseau)
 "org.tasks.permission.READ_TASKS",
 # Compteur de pas (#29) : demandée seulement à l'activation
 "android.permission.ACTIVITY_RECOGNITION",
}
manifest=(ROOT/"app/src/main/AndroidManifest.xml").read_text()
for p in re.findall(r'uses-permission[^>]*android:name="([^"]+)"',manifest):
    if p not in ALLOWED: errors.append(f"Permission non autorisée : {p}")
BANNED=["rikka.shizuku","hiddenapibypass","HttpURLConnection","open-meteo","lrclib.net","ipwho.is","ipapi.co","firebase","play-services","crashlytics"]
for f in list((ROOT/"app/src/main/java").rglob("*.kt"))+[ROOT/"app/build.gradle.kts",ROOT/"build.gradle.kts"]:
    t=f.read_text(errors="ignore")
    for b in BANNED:
        if b.lower() in t.lower(): errors.append(f"{b} détecté dans {f.relative_to(ROOT)}")
# Shizuku retiré complètement (1.0.0-refonte.3) : aucune référence, insensible à la
# casse, dans le code source, le manifeste, les ressources, les dépendances ni le
# baseline profile. Seules les mentions historiques qui expliquent l'exclusion sont
# tolérées : README.md, THIRD_PARTY_NOTICES.md, docs/ et ce script.
SHIZUKU_ALLOWED = {"README.md", "THIRD_PARTY_NOTICES.md", "scripts/check_project.py"}
TEXT_SUFFIXES = {".kt", ".kts", ".xml", ".properties", ".pro", ".txt", ".md",
                 ".yml", ".yaml", ".json", ".gradle"}
for f in ROOT.rglob("*"):
    if not f.is_file() or ".git" in f.parts:
        continue
    rel = f.relative_to(ROOT).as_posix()
    if rel in SHIZUKU_ALLOWED or rel.startswith("docs/"):
        continue
    if "shizuku" in f.name.lower():
        errors.append(f"shizuku détecté dans le nom de fichier {rel}")
    if f.suffix.lower() in TEXT_SUFFIXES and "shizuku" in f.read_text(errors="ignore").lower():
        errors.append(f"shizuku détecté dans {rel}")
for doc in ["README.md","THIRD_PARTY_NOTICES.md"]:
    t=(ROOT/doc).read_text()
    if "Animesh Gupta" not in t or "Attention : Code généré par IA" not in t:
        errors.append(f"Crédits/mention manquants dans {doc}")
# Épingles capture (1.3.0) : capacité déclarée mais dormante.
# Le consentement doit rester faux par défaut et la capture doit le
# vérifier ; sinon la CI échoue plutôt que de livrer une capture
# silencieuse. Gravité : désactivée par défaut, secousse opt-in.
acc_config=(ROOT/"app/src/main/res/xml/accessibility_service_config.xml").read_text()
if 'android:canTakeScreenshot="true"' not in acc_config:
    errors.append("canTakeScreenshot absent de la config d'accessibilité (épingles capture)")
pins_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/Pins.kt").read_text()
if "val consentGiven: Boolean = false" not in pins_model:
    errors.append("Consentement épingles capture non désactivé par défaut")
capture_code=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ScreenshotPinCapture.kt").read_text()
if "consentGiven" not in capture_code or "captureAllowed" not in pins_model:
    errors.append("Capture épingles sans vérification du consentement")
gravity_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/Gravity.kt").read_text()
if "val enabled: Boolean = false" not in gravity_model or "val shakeEnabled: Boolean = false" not in gravity_model:
    errors.append("Gravité ou secousse non désactivée par défaut")
# DEMANDE-005 : panneau Tasks.org abandonné. Plus aucune écriture
# Tasks.org : ni permission WRITE_TASKS, ni code d'écriture, ni
# suppression. La lecture reste pour la carte île (opt-in).
tools_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/Tools.kt").read_text()
integrations=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/Integrations.kt").read_text()
if "WRITE_TASKS" in manifest or "TasksOrgWriter" in integrations:
    errors.append("Écriture Tasks.org revenue alors que le panneau est abandonné")
if "contentResolver.delete" in integrations or ".delete(" in integrations:
    errors.append("Suppression Tasks.org interdite détectée dans Integrations.kt")
# Phase 2 : pense-bête et panneau historique opt-in désactivés par
# défaut, et sauvegarde des outils sans contenu sensible.
if "val reminderEnabled: Boolean = false" not in tools_model:
    errors.append("Pense-bête non désactivé par défaut")
if "val historyPanelEnabled: Boolean = false" not in tools_model:
    errors.append("Panneau historique non désactivé par défaut")
if "fun toBackupJson" not in tools_model or "fromBackupJson" not in tools_model:
    errors.append("Sauvegarde outils sans exclusion du contenu sensible")
# BUG-048 : plus de service de premier plan ni de notification
# permanente héritée du clone. Le service d'accessibilité lié par
# Android suffit ; la réapparition doit faire échouer la CI.
overlay_fg=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/OverlayForeground.kt").read_text()
if "startForeground" in overlay_fg or "Smart Island is active" in overlay_fg:
    errors.append("Notification permanente de premier plan réapparue (BUG-048)")
if "FOREGROUND_SERVICE" in manifest or "foregroundServiceType" in manifest:
    errors.append("Service de premier plan réapparu dans le manifeste (BUG-048)")
# Phase 3 : panneau bas et enregistrement opt-in désactivés par
# défaut, capture sans mot de passe/saisie dans le moteur.
if "val islandControlPanelEnabled: Boolean = false" not in tools_model:
    errors.append("Panneau bas de contrôle non désactivé par défaut")
# 1.6.0 : gestes composés, motifs haptiques et tiroir opt-in
# désactivés par défaut ; aucune permission nouvelle (liste blanche).
for field in ["compoundGesturesEnabled", "hapticPatternsEnabled", "appDrawerEnabled"]:
    if f"val {field}: Boolean = false" not in tools_model:
        errors.append(f"{field} non désactivé par défaut (1.6.0)")
visual_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/VisualAutomation.kt").read_text()
if "val recorderEnabled: Boolean = false" not in visual_model:
    errors.append("Enregistrement de séquences non désactivé par défaut")
visual_engine=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/VisualAutomation.kt").read_text()
if "node.isPassword" not in visual_engine or "node.isEditable" not in visual_engine:
    errors.append("Capture de séquence sans refus mot de passe/saisie")
if "needsRunConfirmation" not in visual_model:
    errors.append("Rejeu de séquence sans confirmation du sensible")
# Idée 45 : icônes personnalisées opt-in désactivées par défaut,
# compatibilité packs standard (Cuscon) sans permission nouvelle
# (liste blanche ci-dessus) ni QUERY_ALL_PACKAGES ; export noms
# seulement, jamais les images du pack.
if "val customIconsEnabled: Boolean = false" not in tools_model:
    errors.append("Icônes personnalisées non désactivées par défaut (idée 45)")
if "QUERY_ALL_PACKAGES" in manifest:
    errors.append("QUERY_ALL_PACKAGES interdit (icônes personnalisées, idée 45)")
if "com.froxot.cuscon" not in manifest:
    errors.append("Visibilité Cuscon absente du manifeste (idée 45)")
icon_packs=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/IconPacks.kt").read_text()
if "appfilter" not in icon_packs or "MAX_APPFILTER_ENTRIES" not in icon_packs:
    errors.append("Lecture appfilter bornée absente (idée 45)")
# DEMANDE-008 : deux coches vibrations distinctes et combinables
# (Ne pas déranger / silencieux). Silencieux coché par défaut
# (choix 1.3.0 préservé), Ne pas déranger décoché par défaut
# (rien d'imposé à la migration) ; la porte unique doit lire les
# deux, export/import compris via le JSON des outils.
if "val noVibrationInSilentMode: Boolean = true" not in tools_model:
    errors.append("Coche vibrations silencieux plus cochée par défaut (DEMANDE-008)")
if "val noVibrationInDndMode: Boolean = false" not in tools_model:
    errors.append("Coche vibrations Ne pas déranger non décochée par défaut (DEMANDE-008)")
for key in ["noVibrationInSilentMode", "noVibrationInDndMode"]:
    if tools_model.count(key) < 3:
        errors.append(f"{key} absent du modèle ou de l'export/import (DEMANDE-008)")
vibration_gate=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/VibrationGate.kt").read_text()
if "noVibrationInSilentMode" not in vibration_gate or "noVibrationInDndMode" not in vibration_gate:
    errors.append("VibrationGate ne lit pas les deux coches vibrations (DEMANDE-008)")
if "RINGER_MODE_SILENT" not in vibration_gate or "DndModes.filterActive" not in vibration_gate:
    errors.append("VibrationGate sans contrôle silencieux + Ne pas déranger (DEMANDE-008)")
# DEMANDE-009 : panneau Applications unique (récentes + tiroir
# fusionnés), migration sans perte des anciens réglages/actions,
# et plus de pavé d'explication en haut des panneaux (bouton « i »).
catalog=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/ActionCatalog.kt").read_text()
if "gesture(GestureAction.RECENTS_PANEL" in catalog:
    errors.append("Ancienne action récentes encore proposée au catalogue (DEMANDE-009)")
if "gesture(GestureAction.APP_DRAWER_PANEL" not in catalog:
    errors.append("Action panneau Applications absente du catalogue (DEMANDE-009)")
if "recentsPanelEnabled || appDrawerEnabled" not in tools_model:
    errors.append("Migration panneau Applications sans OU des anciens interrupteurs (DEMANDE-009)")
if "fun canonical()" not in tools_model:
    errors.append("Alias panneau récentes sans canonicalisation (DEMANDE-009)")
overlay=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ToolsOverlay.kt").read_text()
if "panelExplanation" not in overlay or "tools_panel_info" not in overlay:
    errors.append("Explications des panneaux sans bouton info replié (DEMANDE-009)")
# Traduction retirée (moteur abandonné, décision de Miai) : ni
# action, ni panneau, ni dictionnaire ; migration des anciens
# réglages par repli « Aucune » ; copier le texte, OCR et
# ouverture externe générique conservés.
edge_gestures=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/EdgeGestures.kt").read_text()
if "TRANSLATE_SCREEN_TEXT" in edge_gestures or "TRANSLATE_SCREEN_TEXT" in catalog:
    errors.append("Action traduction encore présente (retrait traduction)")
if "action == GestureAction.NONE" not in edge_gestures:
    errors.append("Migration action retirée sans repli Aucune (retrait traduction)")
if "PanelKind.ScreenTranslate" in tools_model or "val translateScreenEnabled" in tools_model:
    errors.append("Panneau/réglage traduction encore présents (retrait traduction)")
if "buildScreenTranslate" in overlay or "ScreenTranslator" in overlay:
    errors.append("Panneau traduction encore présent (retrait traduction)")
if "openTextInExternalApp" not in overlay or "ACTION_PROCESS_TEXT" not in overlay:
    errors.append("Ouverture externe générique perdue (retrait traduction)")
if (ROOT/"app/src/main/java/com/agupta07505/smartisland/model/ScreenTranslate.kt").exists():
    errors.append("ScreenTranslate.kt encore présent (retrait traduction)")
for intro in ["label(context.getString(R.string.app_drawer_desc))",
              "label(context.getString(R.string.pins_panel_intro))",
              "label(context.getString(R.string.copy_screen_intro))"]:
    if intro in overlay:
        errors.append(f"Pavé d'explication revenu en haut d'un panneau : {intro} (DEMANDE-009)")
# DEMANDE-011 : bande de statistiques opt-in désactivée par
# défaut, fenêtre jamais tactile, minuteur arrêté au retrait
# (urgence/écran éteint via l'hôte), export/import via le JSON
# des outils, aucune permission nouvelle (liste blanche).
stats_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/StatsStrip.kt").read_text()
if "val enabled: Boolean = false" not in stats_model:
    errors.append("Bande de statistiques non désactivée par défaut (DEMANDE-011)")
if stats_model.count("StatsStripSettings") < 3 or "statsStrip" not in tools_model:
    errors.append("Bande de statistiques absente du modèle ou de l'export/import (DEMANDE-011)")
if tools_model.count("statsStrip") < 3:
    errors.append("statsStrip absent de l'export/import des outils (DEMANDE-011)")
stats_overlay=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/StatsStripOverlay.kt").read_text()
if "FLAG_NOT_TOUCHABLE" not in stats_overlay or "FLAG_NOT_FOCUSABLE" not in stats_overlay:
    errors.append("Bande de statistiques tactile ou focalisable (DEMANDE-011)")
if "removeCallbacks(tick)" not in stats_overlay or "isInteractive" not in stats_overlay:
    errors.append("Bande de statistiques sans arrêt du minuteur écran éteint (DEMANDE-011)")
host=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureHost.kt").read_text()
# Déplacement au doigt : mode explicite seulement, retour au
# traversant et délai de sécurité obligatoires.
for token in ["startMoveMode", "finishMoveMode(save = true)",
              "MOVE_MODE_TIMEOUT_MS", "freeXPercent", "hasFreePosition"]:
    if token not in stats_overlay and token not in stats_model:
        errors.append(f"Bande de statistiques déplaçable incomplète : {token} (DEMANDE-011)")
if stats_overlay.count("FLAG_NOT_TOUCHABLE") < 2:
    errors.append("Bande de statistiques sans retour au non-tactile après déplacement (DEMANDE-011)")
# DEMANDE-016 : double clic, colonne, position par application.
for token in ["doubleTapMove", "perAppPosition", "appPositions",
              "StatsStripOrientation", "positionFor", "MAX_APP_POSITIONS"]:
    if token not in stats_model:
        errors.append(f"Bande de statistiques DEMANDE-016 incomplète : {token}")
for token in ["onBandTouch", "DOUBLE_TAP_MS", "setForegroundPackage"]:
    if token not in stats_overlay:
        errors.append(f"Bande de statistiques DEMANDE-016 incomplète : {token}")
if "statsStrip.setForegroundPackage" not in host:
    errors.append("Bande de statistiques : paquet périmé possible (DEMANDE-016)")
gesture_release=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/IslandGestureRelease.kt").read_text()
for token in ["BUG-069", "settings.idleWidgetsEnabled", "wiring.actions.idle.dotTap()"]:
    if token not in gesture_release:
        errors.append(f"Pilule caméra bascule widgets incomplète : {token} (BUG-069)")
pins_capture=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ScreenshotPinCapture.kt").read_text()
for token in ["BUG-068", "actionsBottom", "weighted = true"]:
    if token not in pins_capture:
        errors.append(f"Capture épingles boutons rognés : {token} (BUG-068)")
overlay_src=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ToolsOverlay.kt").read_text()
for token in ["BUG-067", "island_control_close", "minLines = lines"]:
    if token not in overlay_src:
        errors.append(f"Contrôle de l'île boutons fixes incomplet : {token} (BUG-067)")
if host.count("statsStrip.removeAll()") < 4:
    errors.append("Bande de statistiques non coupée par urgence/écran éteint/arrêt (DEMANDE-011)")
for loc in ["values", "values-fr"]:
    s = (ROOT / f"app/src/main/res/{loc}/strings.xml").read_text()
    if '<string name="app_name">Ocelys</string>' not in s:
        errors.append(f"Nom affiché Ocelys manquant dans {loc}/strings.xml")

# F-Droid préparé (non soumis) : métadonnées Fastlane complètes et
# dans les limites, changelog du versionCode courant, icône 512.
import struct
_gradle=(ROOT/"app/build.gradle.kts").read_text()
_vc=re.search(r"versionCode = (\d+)",_gradle).group(1)
for _loc in ["fr-FR","en-US"]:
    _d=ROOT/f"fastlane/metadata/android/{_loc}"
    for _f in ["title.txt","short_description.txt","full_description.txt",f"changelogs/{_vc}.txt","images/icon.png"]:
        if not (_d/_f).is_file(): errors.append(f"Fastlane {_loc} manquant : {_f}")
    if (_d/"short_description.txt").is_file() and len((_d/"short_description.txt").read_text().strip())>80:
        errors.append(f"Fastlane {_loc} description courte > 80 caractères")
    if (_d/"full_description.txt").is_file():
        _full=(_d/"full_description.txt").read_text()
        if len(_full)>4000: errors.append(f"Fastlane {_loc} description longue > 4000 caractères")
        if "Code généré par IA" not in _full and "AI-generated code" not in _full:
            errors.append(f"Fastlane {_loc} mention code IA manquante")
    if (_d/"images/icon.png").is_file():
        _png=(_d/"images/icon.png").read_bytes()
        if _png[:8]!=b"\x89PNG\r\n\x1a\n" or struct.unpack(">II",_png[16:24])!=(512,512):
            errors.append(f"Fastlane {_loc} icône pas un PNG 512x512")
# Certificat Downloader stable épinglé (0.2.1+) : plus aucune
# confiance au premier usage côté Ocelys.
_ocr=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/OcrModels.kt").read_text()
if "b0eb1f24d2adf41eed080fa67a556f25a7115c349b87cf4770cbc276774089a4" not in _ocr:
    errors.append("Certificat stable Downloader non épinglé dans OcrModels.kt")
if "NeedsTrust" in _ocr or "ocrTrustedCertSha256" in tools_model:
    errors.append("Confiance au premier usage Downloader revenue")
# BUG-062 : rien d'armé île coupée (récepteur système, watcher
# média, traitement des notifications), aucun appel Bluetooth.
_overlay=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/SmartIslandOverlayService.kt").read_text()
_listener=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/SmartIslandNotificationListenerService.kt").read_text()
if "reconcileSystemEventReceiver" not in _overlay or "settings.enabled &&" not in _overlay:
    errors.append("Récepteur système non conditionné à l'île activée (BUG-062)")
if "reconcileMediaWatcher" not in _listener:
    errors.append("Watcher média non conditionné à l'île activée (BUG-062)")
if "settingsLoaded && !currentSettings.enabled" not in _listener:
    errors.append("Notifications traitées île coupée (BUG-062)")
for _f in (ROOT/"app/src/main/java").rglob("*.kt"):
    _t=_f.read_text(errors="ignore")
    for _bad in ["BluetoothAdapter", "startBluetoothSco", "requestAudioFocus"]:
        if _bad in _t:
            errors.append(f"{_bad} détecté dans {_f.relative_to(ROOT)} (BUG-062)")
# BUG-065 : reconnexion accessibilité reconstruit gestes/éléments,
# déliaison purge les caches de fenêtres mortes.
_host=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureHost.kt").read_text()
if "fun onServiceReconnected()" not in _host or "edgeGestures?.onServiceReconnected()" not in _overlay:
    errors.append("Reconstruction gestes à la reconnexion absente (BUG-065)")
if "fun onServiceUnbound()" not in _host or "edgeGestures?.onServiceUnbound()" not in _overlay:
    errors.append("Purge des caches à la déliaison absente (BUG-065)")
# BUG-070 : aucun service système avant onCreate. Le watcher d'écran
# ne lit pas le contexte à sa construction (un service n'est attaché
# qu'après son constructeur) et le service overlay le crée en lazy.
_watcher=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/ScreenPowerState.kt").read_text()
if "var interactive: Boolean = ScreenPowerState" in _watcher:
    errors.append("ScreenPowerWatcher lit le contexte à la construction (BUG-070)")
if "private val screenPowerWatcher by lazy" not in _overlay:
    errors.append("screenPowerWatcher du service overlay non lazy (BUG-070)")

# BUG-071 : les pense-bêtes persistants sont admis même en cours
# et synchronisés, en restant silencieux à leur juste importance
# (pas promus, pas d'ouverture automatique), sans toucher aux
# autres notifications silencieuses.
_mode_rules=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/NotificationModeRules.kt").read_text()
_admission=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/NotificationAdmission.kt").read_text()
_filter=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/NotificationFilter.kt").read_text()
if "isStickyNote" not in _mode_rules or "pl.revanmj.notinotes" not in _mode_rules:
    errors.append("Admission des pense-bêtes absente (BUG-071)")
if "isStickyNote" not in _admission:
    errors.append("Juste importance des pense-bêtes absente (BUG-071)")
if "isStickyNote" not in _filter:
    errors.append("Pense-bête persistant encore exclu de l'île (BUG-071)")
# DEMANDE-014 : menu bêta édition visuelle abandonné, retiré.
for _f in (ROOT/"app/src/main/java").rglob("*.kt"):
    if "VisualEditorBeta" in _f.read_text(errors="ignore"):
        errors.append(f"Menu bêta édition visuelle revenu dans {_f.relative_to(ROOT)} (DEMANDE-014)")

# DEMANDE-015 : un seul menu Applications (île et accueil), fiche
# app en titres dépliants, personnalisation fusionnée dedans.
for _f in (ROOT/"app/src/main/java").rglob("*.kt"):
    _t=_f.read_text(errors="ignore")
    if "FeatureDetailSection.AppProfiles" in _t or "AppProfilesSection(" in _t:
        errors.append(f"Second menu applications revenu dans {_f.relative_to(ROOT)} (DEMANDE-015)")
_apps=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/sections/AppsSection.kt").read_text()
if "CollapsibleCard" not in _apps or "AppProfileOverrides" not in _apps:
    errors.append("Fiche application sans titres dépliants fusionnés (DEMANDE-015)")

# BUG-067 retour : texte du contrôle de l'île lisible en entier
# dans une zone défilante à hauteur fixe, boutons immobiles.
_tools=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ToolsOverlay.kt").read_text()
if "fun textZone" not in _tools or "ScrollView" not in _tools:
    errors.append("Zone texte défilante du contrôle absente (BUG-067)")

# BUG-072 : bascule widget -> notification immédiate (fondu snap
# depuis le repos, cas RevealStoredCards explicite avant les zones
# glyphe/valeur, île-widget fermée au lieu de manger l'appui).
_layout=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/IslandLayout.kt").read_text()
_feed=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/IslandCardFeed.kt").read_text()
if "BUG-072" not in _layout or "wasEmpty" not in _layout:
    errors.append("Fondu widget -> notification non immédiat (BUG-072)")
if "WidgetTapAction.RevealStoredCards" not in gesture_release:
    errors.append("Révélation cartes rangées non explicite (BUG-072)")
if "closeWidgetIsland()" not in _feed:
    errors.append("Île-widget non fermée à la révélation (BUG-072)")

# BUG-073 : pense-bête Ocelys admis (seul son canal, catégorie
# rappel), pense-bête persistant jamais rangé par le délai idle.
if "isOwnReminder" not in _mode_rules or "ReminderNotifications.CHANNEL_ID" not in _mode_rules:
    errors.append("Pense-bête Ocelys non admis dans l'île (BUG-073)")
if "isOwnReminder" not in _listener:
    errors.append("Écouteur exclut encore le pense-bête Ocelys (BUG-073)")
_priority=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/IslandPriority.kt").read_text()
if "!n.isStickyNote" not in _priority:
    errors.append("Pense-bête rangé par le délai idle (BUG-073)")

# DEMANDE-017 : option nouvelle notification -> mode notifications,
# désactivée par défaut, export/import JSON des compléments île.
_extras=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/OcelysIslandExtras.kt").read_text()
if _extras.count("idleWidgetsSwitchToNotificationsOnNew") < 3:
    errors.append("Option DEMANDE-017 absente du modèle ou de l'export/import")
if "val idleWidgetsSwitchToNotificationsOnNew: Boolean = false" not in _extras:
    errors.append("Option DEMANDE-017 non désactivée par défaut")
if "revealForNewNotification" not in _feed:
    errors.append("Bascule DEMANDE-017 absente du flux de cartes")

# BUG-074 : pager aligné en haut, réserve compteur hors mesure,
# une seule icône d'état d'appareil, libellés français.
_pager=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/expanded/ExpandedPager.kt").read_text()
if "verticalAlignment = Alignment.Top" not in _pager:
    errors.append("Pager non aligné en haut, page courte décalée (BUG-074)")
_expanded=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/expanded/IslandExpandedContent.kt").read_text()
if "counterReserve" not in _expanded:
    errors.append("Réserve compteur absente (BUG-074)")
_device_states=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/DeviceStates.kt").read_text()
if '"Airplane mode"' in _device_states or '"Mode avion"' not in _device_states:
    errors.append("Libellé mode avion non français (BUG-074)")

# BUG-075 : coin haut exclu réglable (défaut 0), panneau de
# défilement opt-in (vraie barre essayée d'abord par glissement
# injecté au bord, repli proportionnel, position approximative),
# pause des gestes 10 s transitoire avec compte à rebours non tactile.
_edge_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/EdgeGestures.kt").read_text()
if "val topCornerExclusionDp: Float = 0f" not in _edge_model or _edge_model.count("topCornerExclusionDp") < 3:
    errors.append("Coin haut exclu absent ou non désactivé par défaut (BUG-075)")
_edge_overlay=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureOverlay.kt").read_text()
if "topCornerExclusionPx" not in _edge_overlay:
    errors.append("Rognage du coin haut absent des zones (BUG-075)")
_scroll=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ScrollPanelOverlay.kt").read_text()
for _token in ["dispatchGesture", "fallbackProportional", "estimatePosition", "SCROLL_PANEL" ]:
    if _token == "SCROLL_PANEL":
        if _token not in _edge_model:
            errors.append("Action panneau de défilement absente (BUG-075)")
    elif _token not in _scroll:
        errors.append(f"Panneau de défilement incomplet : {_token} (BUG-075)")
if "val scrollPanelEnabled: Boolean = false" not in tools_model:
    errors.append("Panneau de défilement non désactivé par défaut (BUG-075)")
_pause=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/GesturePauseFeedback.kt").read_text()
if "FLAG_NOT_TOUCHABLE" not in _pause:
    errors.append("Compte à rebours pause des gestes tactile (BUG-075)")
_host_pause=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureHost.kt").read_text()
if "gesturesPaused" not in _host_pause or "PAUSE_GESTURES_10S" not in _edge_model:
    errors.append("Pause des gestes 10 s absente (BUG-075)")
_acc=(ROOT/"app/src/main/res/xml/accessibility_service_config.xml").read_text()
if 'android:canPerformGestures="true"' not in _acc:
    errors.append("canPerformGestures absent pour le panneau de défilement (BUG-075)")

# Chaînes Android : une apostrophe non échappée casse aapt
# (CI 1.11.17 rouge, scroll_panel_desc). Garde permanente.
import re as _re
for _loc in ["values", "values-fr"]:
    _xml = (ROOT / f"app/src/main/res/{_loc}/strings.xml").read_text()
    for _m in _re.finditer(r"<string[^>]*>(.*?)</string>", _xml):
        if _re.search(r"(?<!\\)'", _m.group(1)):
            errors.append(f"Apostrophe non échappée dans {_loc}/strings.xml : {_m.group(1)[:60]}")
            break

# BUG-076 : diagnostic batterie persistant (état + durée choisie,
# reprise après redémarrage du processus, rapport honnête) et
# fenêtre île jamais ajoutée avant connexion du service
# (BadTokenException TYPE_ACCESSIBILITY_OVERLAY).
_diag=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/BatteryDiagnostics.kt").read_text()
for _token in ["fun restore(context: Context)", "plannedDurationMinutes",
               "processRestarts", "checkExpiry"]:
    if _token not in _diag:
        errors.append(f"Diagnostic batterie non persistant : {_token} (BUG-076)")
_overlay_svc=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/SmartIslandOverlayService.kt").read_text()
if "if (!isSystemConnected) return" not in _overlay_svc:
    errors.append("Garde BadToken avant connexion absente (BUG-076)")
if "BatteryDiagnostics.restore(this)" not in _overlay_svc:
    errors.append("Reprise diagnostic au service absente (BUG-076)")


# DEMANDE-018 : pense-bêtes restaurés après redémarrage (boot,
# connexion du service, ouverture), idempotent même tag/id.
_rem=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ReminderNotifications.kt").read_text()
if "manager.notify(reminder.id, NOTIFICATION_ID" not in _rem:
    errors.append("Pense-bête sans tag stable anti-doublon (DEMANDE-018)")
if "ReminderNotifications.postAll(this)" not in _overlay_svc:
    errors.append("Restauration pense-bêtes à la connexion absente (DEMANDE-018)")
_main=(ROOT/"app/src/main/java/com/agupta07505/smartisland/MainActivity.kt").read_text()
if "ReminderNotifications.postAll(this)" not in _main:
    errors.append("Restauration pense-bêtes à l'ouverture absente (DEMANDE-018)")

# BUG-020 (consommation batterie élevée) : aucune boucle vsync
# non enregistrée. Mesure 1.11.22 : 2 661 dessins/min d'île, source
# vsync dominante hors registre — la garde couvre donc toutes les
# formes connues, commentaires retirés avant scan (une mention en
# commentaire n'est pas du code, plus d'exemption de fichier).
def _code_only(_src):
    """Retire commentaires Kotlin (bloc imbriqués, ligne) et chaînes."""
    _out = []
    _i, _n = 0, len(_src)
    while _i < _n:
        _c = _src[_i]
        _two = _src[_i:_i + 2]
        if _two == "//":
            _j = _src.find("\n", _i)
            _i = _n if _j < 0 else _j
        elif _two == "/*":
            _depth, _i = 1, _i + 2
            while _i < _n and _depth:
                if _src[_i:_i + 2] == "/*":
                    _depth, _i = _depth + 1, _i + 2
                elif _src[_i:_i + 2] == "*/":
                    _depth, _i = _depth - 1, _i + 2
                else:
                    _i += 1
            _out.append(" ")
        elif _src[_i:_i + 3] == '\"\"\"':
            _j = _src.find('\"\"\"', _i + 3)
            _i = _n if _j < 0 else _j + 3
            _out.append('""')
        elif _c in "\"'":
            _quote, _i = _c, _i + 1
            while _i < _n:
                if _src[_i] == "\\":
                    _i += 2
                elif _src[_i] == _quote or _src[_i] == "\n":
                    _i += 1
                    break
                else:
                    _i += 1
            _out.append('""')
        else:
            _out.append(_c)
            _i += 1
    return "".join(_out)

_kt_files = sorted((ROOT/"app/src/main/java").rglob("*.kt"))
_code = {_f: _code_only(_f.read_text(errors="ignore")) for _f in _kt_files}
for _f, _t in _code.items():
    _rel = _f.relative_to(ROOT)
    if "rememberInfiniteTransition" in _t:
        errors.append(f"Transition infinie interdite partout : {_rel} (BUG-020)")
    if "basicMarquee" in _t:
        errors.append(f"basicMarquee interdit (vsync non enregistré) : {_rel} (BUG-020)")
    # BUG-090 : barre de défilement native interdite, le thème
    # du contexte service peut ne fournir aucun drawable et
    # View.onDrawScrollBars plante sur mutate() null.
    if "isVerticalScrollBarEnabled = true" in _t or \
            "isHorizontalScrollBarEnabled = true" in _t:
        errors.append(f"Barre de défilement native activée : {_rel} (BUG-090)")
    if "infiniteRepeatable" in _t and _f.name != "FaceIdCutoutLayer.kt":
        errors.append(f"infiniteRepeatable hors FaceIdCutoutLayer : {_rel} (BUG-020)")
    if "REPEAT_INFINITE" in _t and not (
            "LocalCardShown" in _t and "LocalAmbientAnimationsEnabled" in _t):
        errors.append(f"REPEAT_INFINITE sans gates carte+surface : {_rel} (BUG-020)")
# Registre exhaustif : chaque nom d'enum référencé hors du fichier
# d'enum (sinon boucle non enregistrée ou nom mort), cadence
# stepMs >= 50 ms sauf exceptions vsync justifiées en commentaire.
_ambient_path = ROOT/"app/src/main/java/com/agupta07505/smartisland/util/AmbientAnimations.kt"
_ambient_lines = _ambient_path.read_text().splitlines()
_in_enum = False
for _idx, _line in enumerate(_ambient_lines):
    if _line.startswith("enum class AmbientAnimationName"):
        _in_enum = True
        continue
    if _in_enum and _line == "}":
        break
    if not _in_enum:
        continue
    _m = re.match(r'\s+(\w+)\(".*",\s*([\d_]+)L\)', _line)
    if not _m:
        continue
    _name, _step = _m.group(1), int(_m.group(2).replace("_", ""))
    if not any(f"AmbientAnimationName.{_name}" in _t
               for _f, _t in _code.items() if _f != _ambient_path):
        errors.append(f"Animation ambiante non référencée hors enum : {_name} (BUG-020)")
    if _step < 50:
        _before = "\n".join(_ambient_lines[max(0, _idx - 4):_idx + 1]).lower()
        if _name not in ("FlashlightPattern", "DownloadIndeterminate",
                    "ExpandedMarquee", "PulseTextScroll") or \
                "vsync" not in _before or "justifi" not in _before:
            errors.append(
                f"stepMs {_step} < 50 sans justification vsync : {_name} (BUG-020)")
_ambient=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/AmbientAnimations.kt").read_text()
for _token in ["enum class AmbientAnimationName", "class AmbientAnimationRegistry",
               "object SteppedPhaseMath"]:
    if _token not in _ambient:
        errors.append(f"Registre ambient incomplet : {_token} (BUG-020)")
_stepped=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/SteppedPulse.kt").read_text()
for _token in ["LocalAmbientAnimationsEnabled", "fun rememberSteppedPhase",
               "fun AmbientGate"]:
    if _token not in _stepped:
        errors.append(f"Gate/escalier ambient incomplet : {_token} (BUG-020)")
_overlay_island=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/OverlayIsland.kt").read_text()
if "LocalAmbientAnimationsEnabled provides ambientAnimationsEnabled" not in _overlay_island:
    errors.append("Gate central ambient non fourni par l'île (BUG-020)")
if "appendAmbientSection" not in _diag:
    errors.append("Section animations ambiantes absente du rapport (BUG-020)")

# DEMANDE-019 : texte long de la pilule développée défilant,
# gaté carte montrée + surface visible + animations système.
_marquee=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/ExpandedTextMarquee.kt").read_text()
for _token in ["fun Modifier.expandedTextMarquee", "LocalCardShown.current",
               "LocalAmbientAnimationsEnabled.current", "SystemAnimScale.animationsOff()", "Animatable"]:
    if _token not in _marquee:
        errors.append(f"Marquee texte développé non gaté : {_token} (DEMANDE-019)")
_music=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/expanded/MusicExpanded.kt").read_text()
if _music.count("expandedTextMarquee(") < 2:
    errors.append("Titre/artiste musique sans défilement (DEMANDE-019)")

# BUG-077 : barre stats collable au bord, aucun libellé/marge de
# déplacement dans la bande, poignée temporaire hors barre.
_stats=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/StatsStripOverlay.kt").read_text()
if "stats_strip_move_label" in _stats:
    errors.append("Libellé Déplacer revenu dans la bande stats (BUG-077)")
for _token in ["fun showHandle()", "fun snapToEdge(", "FLAG_NOT_TOUCHABLE"]:
    if _token not in _stats:
        errors.append(f"Poignée/aimantation stats absente : {_token} (BUG-077)")

# DEMANDE-019 rouverte / BUG-078 : texte pilule pulse défilant
# branché et gaté, progression sans redéveloppement en boucle.
_peak=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/PulsePeakLayer.kt").read_text()
if "modifier.pulseScrollOnce(shown)" not in _peak:
    errors.append("Texte pilule pulse sans défilement (DEMANDE-019)")
_scroll=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/PulseScrollOnce.kt").read_text()
for _token in ["LocalAmbientAnimationsEnabled.current", "SystemAnimScale.animationsOff()", "Animatable"]:
    if _token not in _scroll:
        errors.append(f"Défilement pilule non gaté : {_token} (DEMANDE-019)")
_repo=(ROOT/"app/src/main/java/com/agupta07505/smartisland/data/SmartIslandNotificationRepository.kt").read_text()
for _token in ["progressOngoing", "AUTO_EXPAND_SAME_KEY_MIN_MS"]:
    if _token not in _repo:
        errors.append(f"Progression/temporisation absente : {_token} (BUG-078)")

# BUG-079 : appel télécom classique présent pendant tout l'appel.
_detector=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/VoipCallDetector.kt").read_text()
if "AudioManager.MODE_IN_CALL" not in _detector:
    errors.append("Mode audio télécom non écouté (BUG-079)")
_coord=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/VoipCardCoordinator.kt").read_text()
if "VoipCallSignal.telecomCall" not in _coord:
    errors.append("Carte appel télécom absente (BUG-079)")

# BUG-080 : barre musique revendique le toucher dès l'appui.
_seek=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/WavyMusicSeekBar.kt").read_text()
for _token in ["awaitFirstDown(requireUnconsumed = false)", "down.consume()"]:
    if _token not in _seek:
        errors.append(f"Barre musique sans revendication tactile : {_token} (BUG-080)")

# BUG-081 : musique en pause présente sauf ignorer explicite.
_watcher=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/MediaSessionWatcher.kt").read_text()
if "snapshot.isSessionInactive || snapshot.title.isNullOrBlank()" not in _watcher:
    errors.append("Carte musique pause non créée (BUG-081)")
_priority=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/IslandPriority.kt").read_text()
if "IslandMode.Music -> false // BUG-081" not in _priority:
    errors.append("Musique pause rangée en idle (BUG-081)")

# BUG-020 (1.11.35) : coalescence stepped/visualiseur sur grille
# commune, gate fini alpha 0, diagnostic écran/réconciliation.
_stepped35=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/SteppedPulse.kt").read_text()
for _token in ["CoalescedTickerMath.firstDueMs", "finiteSpec", "GatedCrossfade",
               "rememberDelayedBoolean", "ReportFiniteAnimation"]:
    if _token not in _stepped35:
        errors.append(f"Coalescence/gate fini absent : {_token} (BUG-020)")
_seg=(ROOT/"app/src/main/java/com/agupta07505/smartisland/util/DiagnosticSegments.kt").read_text()
for _token in ["object CoalescedTickerMath", "class ScreenSegmentAccumulator",
               "data class DrawReconciliation", "enum class FiniteAnimationName"]:
    if _token not in _seg:
        errors.append(f"Segments diagnostic absents : {_token} (BUG-020)")
for _token in ["restoredDraws", "retiredOverflow", "appendScreenSection",
               "appendFiniteSection", "ScreenPowerWatcher", "drawsScreenOff"]:
    if _token not in _diag:
        errors.append(f"Diagnostic écran/réconciliation absent : {_token} (BUG-020)")
_secondary=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/IslandSecondary.kt").read_text()
if "delayMillis" in _secondary:
    errors.append("Tween différé revenu dans IslandSecondary (BUG-020)")
_pastilles=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/IslandStackPastilles.kt").read_text()
if "AmbientGate(enabled = shown)" not in _pastilles:
    errors.append("Pastilles empilées sans AmbientGate (BUG-020)")
_driver=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/CollapsedPulseDriver.kt").read_text()
if "Triple(timeMillis" in _driver:
    errors.append("Jeton pulse avec timeMillis revenu (BUG-020)")

# BUG-082 : propriétaires de cycle de vie sur la racine de la
# fenêtre de suivi des gestes, pas seulement sur la bulle Compose
# enfant (le recomposeur de fenêtre les cherche sur la racine).
_edge=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureOverlay.kt").read_text()
for _token in ["BUG-082", "setViewTreeLifecycleOwner(owners)",
               "setViewTreeViewModelStoreOwner(owners)",
               "setViewTreeSavedStateRegistryOwner(owners)"]:
    if _token not in _edge:
        errors.append(f"Propriétaires racine fenêtre suivi absents : {_token} (BUG-082)")
if "bubbleView.setViewTreeLifecycleOwner" in _edge:
    errors.append("Propriétaire seulement sur la bulle enfant revenu (BUG-082)")

# BUG-020 (1.11.61) : collecteurs snapshotFlow permanents gatés
# pendant un gel au repos strict, émissions comptées en
# diagnostic (piste externe vérifiée, pas crue).
_effects=(ROOT/"app/src/main/java/com/agupta07505/smartisland/ui/OverlayEffects.kt").read_text()
if _effects.count("if (!frozenMinimal) LaunchedEffect(Unit)") != 2:
    errors.append("Collecteurs snapshotFlow non gatés pendant le gel (BUG-020)")
for _token in ["SnapshotFlowProbe", "onSnapshotFlowEmission",
               "émissions snapshotFlow"]:
    if _token not in _diag:
        errors.append(f"Compteur émissions snapshotFlow absent : {_token} (BUG-020)")

# Lot C (#19/#20/#53/#32) : aperçu éléments/deux doigts et mémo
# désactivés par défaut, site web http/https seulement revalidé à
# l'exécution et à l'import, aucun réseau, OCR tableaux avec repli
# sur le texte brut.
_elements_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/Elements.kt").read_text()
if "val previewEnabled: Boolean = false" not in _elements_model or _elements_model.count("previewEnabled") < 3:
    errors.append("Aperçu éléments absent ou non désactivé par défaut (#19)")
if "val twoFingerPreviewEnabled: Boolean = false" not in tools_model or tools_model.count("twoFingerPreviewEnabled") < 3:
    errors.append("Aperçu deux doigts absent ou non désactivé par défaut (#19)")
if "val gestureMemoPanelEnabled: Boolean = false" not in tools_model or tools_model.count("gestureMemoPanelEnabled") < 3:
    errors.append("Panneau mémo absent ou non désactivé par défaut (#20)")
_website=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/WebsiteUrl.kt").read_text()
for _token in ["hasForeignScheme", "userInfo", "https://"]:
    if _token not in _website:
        errors.append(f"Validation site web incomplète : {_token} (#53)")
_executor=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureExecutor.kt").read_text()
if "WebsiteUrl" not in _executor or "normalize" not in _executor or "CATEGORY_BROWSABLE" not in _executor:
    errors.append("Site web sans revalidation à l'exécution (#53)")
if "OPEN_WEBSITE" not in catalog or "GESTURE_MEMO_PANEL" not in catalog:
    errors.append("Actions site web / mémo absentes du catalogue (#53/#20)")
_visual_policy=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/VisualAutomation.kt").read_text()
if "GestureAction.OPEN_WEBSITE" not in _visual_policy:
    errors.append("Site web possible depuis une règle automatique (#53)")
_ocr_table=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/OcrTableText.kt").read_text()
if "return fallback" not in _ocr_table or "MIN_GAP_ROW_RATIO" not in _ocr_table:
    errors.append("OCR tableaux sans repli texte brut (#32)")
if "OcrTableText" not in _ocr:
    errors.append("OCR tableaux non branché dans OcrModels (#32)")
_memo=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/GestureMemo.kt").read_text()
if "MAX_ENTRIES" not in _memo or "GestureMemoBuilder" not in _memo:
    errors.append("Mémo Mes gestes absent ou non borné (#20)")
_two_finger=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/TwoFingerTouch.kt").read_text()
if "previewEnabled" not in _two_finger or "closePreview" not in _two_finger:
    errors.append("Aperçu deux doigts absent du détecteur (#19)")

# Lot E (#13/#14/#29) : filtre d'écran opt-in désactivé par défaut,
# voile plein écran mais FLAG_NOT_TOUCHABLE en permanence (BUG-005),
# aucun enregistreur maison (pas de MediaProjection, #14 = tuile
# système), aucune permission activité/santé imposée (#29 en spec).
_filter_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/ScreenFilter.kt").read_text()
if "val enabled: Boolean = false" not in _filter_model or "val active: Boolean = false" not in _filter_model:
    errors.append("Filtre d'écran non désactivé par défaut (#13)")
if "MAX_INTENSITY_PERCENT = 80f" not in _filter_model:
    errors.append("Intensité du filtre d'écran non plafonnée (#13)")
_filter_overlay=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/ScreenFilterOverlay.kt").read_text()
if "FLAG_NOT_TOUCHABLE" not in _filter_overlay:
    errors.append("Voile du filtre d'écran tactile (#13, BUG-005)")
if "setOnTouchListener" in _filter_overlay:
    errors.append("Écouteur tactile sur le voile du filtre d'écran (#13)")
for _rel in ["app/src/main/AndroidManifest.xml"]:
    _t=(ROOT/_rel).read_text()
    for _perm in ["BODY_SENSORS", "RECORD_AUDIO", "FOREGROUND_SERVICE_MEDIA_PROJECTION"]:
        if _perm in _t:
            errors.append(f"Permission {_perm} imposée sans décision (lot E)")
for _f in (ROOT/"app/src/main/java").rglob("*.kt"):
    _src=_f.read_text(errors="ignore")
    if "android.media.projection" in _src or "createVirtualDisplay" in _src:
        errors.append(f"MediaProjection maison détecté dans {_f.relative_to(ROOT)} (#14)")

# Compteur de pas (#29, décision 2026-12-27) : désactivé par
# défaut, permission seulement à l'activation, aucune estimation.
step_model=(ROOT/"app/src/main/java/com/agupta07505/smartisland/model/StepCounter.kt").read_text()
step_service=(ROOT/"app/src/main/java/com/agupta07505/smartisland/service/StepCounter.kt").read_text()
if "val enabled: Boolean = false" not in step_model:
    errors.append("Compteur de pas non désactivé par défaut (#29)")
if "TYPE_ACCELEROMETER" in step_service or "TYPE_STEP_DETECTOR" in step_service:
    errors.append("Estimation de pas interdite (#29) : capteur cumulé seulement")
if "ACTIVITY_RECOGNITION" not in manifest:
    errors.append("Permission compteur de pas absente du manifeste (#29)")

if errors:
    print("Contrôles : ÉCHEC"); [print(" -",e) for e in errors]; sys.exit(1)
print("Contrôles : OK")

# Glissé long directionnel + DEMANDE-020
for _rel, _token in [
    ("app/src/main/java/com/agupta07505/smartisland/model/EdgeGestures.kt", "SWIPE_HOLD_LEFT"),
    ("app/src/main/java/com/agupta07505/smartisland/service/EdgeGestureOverlay.kt", "holdTriggerFor"),
    ("app/src/main/java/com/agupta07505/smartisland/service/ElementsOverlay.kt", "hasAnyHold"),
    ("app/src/main/java/com/agupta07505/smartisland/util/BatteryDiagnostics.kt", "SAVE_INTERVAL_MS"),
    ("app/src/main/java/com/agupta07505/smartisland/util/BatteryDiagnostics.kt", "loadCounters"),
]:
    if _token not in (ROOT / _rel).read_text(encoding="utf-8"):
        errors.append(f"Glissé long directionnel / DEMANDE-020 absent : {_token}")
