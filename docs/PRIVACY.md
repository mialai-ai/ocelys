# Confidentialité — Orbit Touch refonte

> **Attention : Code généré par IA**

- Aucune permission `INTERNET` : l'application ne peut pas accéder au réseau.
- Météo en ligne, géolocalisation réseau, vérification de mise à jour,
  paroles en ligne et recherche de localisation VPN retirés.
- Shizuku, HiddenApiBypass, localisation, usage-stats et
  `WRITE_SECURE_SETTINGS` retirés.
- Service d'accessibilité : `canRetrieveWindowContent=false` (pas de
  lecture du contenu des fenêtres) ; l'automatisation qui lisait l'écran
  (hotspot) devient inactive. La région tactile de l'île repose sur une
  réflexion interne sans contournement d'API cachées : repli sur les
  bornes physiques de la fenêtre si elle échoue.
- `allowBackup=false`. Réglages et historique de notifications locaux.
