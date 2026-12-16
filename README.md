# Orbit Touch

> **Attention : Code généré par IA**

## Projet indépendant

**Orbit Touch est un projet indépendant, développé par Miai avec l'aide
d'une IA. Il n'est ni affilié à Smart Island, Aura Island ou Side Dock,
ni approuvé ou soutenu par ces projets ou leurs auteurs.** Les noms de
ces projets ne sont cités que pour les crédits et l'attribution des
licences ci-dessous.

Le code dérivé de **Smart Island** (© Animesh Gupta, agupta07505) est
utilisé sous licence **GPL-3.0**
(https://github.com/agupta07505/SmartIsland), avec les en-têtes et
crédits d'origine conservés et les modifications marquées. **Aura
Island** (pixelpulsegb, MIT) et **Side Dock / Arc** sont créditées comme
inspirations. Voir `THIRD_PARTY_NOTICES.md` pour le détail des crédits.

## Branche `refonte`

Nouvelle base sur un clone réel de Smart Island, purgé pour les règles
Orbit Touch : aucune permission `INTERNET`, pas de météo/géolocalisation
réseau, pas de vérification de mise à jour, pas de paroles en ligne,
Shizuku et HiddenApiBypass entièrement retirés (pas seulement désactivés
ou en stub), pas de localisation, pas d'usage-stats (applications
récentes abandonnées), pas de `WRITE_SECURE_SETTINGS`.

Réintégration des fonctionnalités Orbit Touch par étapes testables (voir
`docs/REFONTE-INVENTAIRE.md`) : menu Autorisations fusionné, importeur
de migration des sauvegardes JSON Orbit Touch 0.9.0, gestes de bord
(4 bords × 3 segments, désactivés par défaut) et option de thème noir
OLED complet pour les écrans d'options. L'ancienne version 0.9.0 est
archivée : tag
`v0.9.0`, branche `archive/0.9.0`, `main` intacte pendant la refonte.

Même `applicationId` (`dev.miai.orbittouch`), versionCode croissant et
signature debug épinglée : installation par-dessus les versions
précédentes. Sauvegarde et restauration manuelles uniquement, via le
sélecteur de fichiers du système : les sauvegardes Smart Island
d'origine et les sauvegardes Orbit Touch 0.9.0 sont toutes deux
reconnues à l'import.

Licence : GPL-3.0 (voir `LICENSE`). En-têtes d'origine conservés,
modifications marquées dans les fichiers touchés.
