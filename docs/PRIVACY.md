# Confidentialité — Orbit Touch refonte

> **Attention : Code généré par IA**

- Aucune permission `INTERNET` : l'application ne peut pas accéder au réseau.
- Météo en ligne, géolocalisation réseau, vérification de mise à jour,
  paroles en ligne et recherche de localisation VPN retirés.
- Shizuku, HiddenApiBypass, localisation, usage-stats et
  `WRITE_SECURE_SETTINGS` retirés.
- Service d'accessibilité : `canRetrieveWindowContent=true` conservé à
  cette étape, car la détection du volet de notifications et de
  l'application au premier plan lit le package des fenêtres ; le passer
  à `false` sans réécrire ces détections casserait l'île. Réécriture
  prévue avant durcissement. La région tactile de l'île repose sur une
  réflexion interne sans contournement d'API cachées : repli sur les
  bornes physiques de la fenêtre si elle échoue.
- `allowBackup=false`. Réglages et historique de notifications locaux.
