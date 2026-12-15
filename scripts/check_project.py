#!/usr/bin/env python3
"""Attention : Code généré par IA.

Contrôles du projet, exécutés en CI :
1. Le manifeste ne déclare aucune permission interdite (réseau, localisation,
   contacts, micro, caméra, liste complète des apps...).
2. Chaque dépendance directe du catalogue de versions est documentée avec sa
   licence dans docs/DEPENDENCIES.md.
3. Aucun composant propriétaire connu (Firebase, Play Services, analytics,
   publicité) n'apparaît dans les fichiers de build.
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
errors = []

# 1. Permissions du manifeste : liste blanche stricte.
ALLOWED_PERMISSIONS = {
    "android.permission.SYSTEM_ALERT_WINDOW",
    "android.permission.VIBRATE",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
    # Agenda opt-in (widget), lecture locale uniquement.
    "android.permission.READ_CALENDAR",
    # État Wi-Fi pour l'événement système de l'île ; pas d'accès réseau.
    "android.permission.ACCESS_WIFI_STATE",
    # État de connexion pour les événements système ; pas d'accès réseau.
    "android.permission.ACCESS_NETWORK_STATE",
}
manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
for permission in re.findall(r'uses-permission[^>]*android:name="([^"]+)"', manifest):
    if permission not in ALLOWED_PERMISSIONS:
        errors.append(f"Permission non autorisée dans le manifeste : {permission}")

# 2. Dépendances directes documentées.
catalog = (ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8")
dependencies_doc = (ROOT / "docs/DEPENDENCIES.md").read_text(encoding="utf-8")
for group, name in re.findall(r'group\s*=\s*"([^"]+)"\s*,\s*name\s*=\s*"([^"]+)"', catalog):
    if f"{group}:{name}" not in dependencies_doc:
        errors.append(f"Dépendance non documentée dans docs/DEPENDENCIES.md : {group}:{name}")

# 3. Composants propriétaires interdits.
BANNED = ["firebase", "play-services", "crashlytics", "analytics", "ads-identifier"]
build_files = [catalog] + [
    (ROOT / path).read_text(encoding="utf-8")
    for path in ("build.gradle.kts", "app/build.gradle.kts", "settings.gradle.kts")
]
for banned in BANNED:
    if any(banned in content.lower() for content in build_files):
        errors.append(f"Composant interdit détecté : {banned}")

if errors:
    print("Contrôles du projet : ÉCHEC")
    for error in errors:
        print(f" - {error}")
    sys.exit(1)

print("Contrôles du projet : OK (permissions, licences des dépendances, aucun composant propriétaire)")
