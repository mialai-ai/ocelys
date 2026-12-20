# Ocelys

> **Attention : Code généré par IA**

Ocelys (anciennement Orbit Touch) est une île flottante Android
personnalisable : notifications et activités en direct, gestes de bord,
actions assignables, apparence réglable. Le dépôt GitHub est `mialai-ai/ocelys` (renommé depuis
`orbit-touch`) ; l'application s'installe par-dessus les
versions précédentes (même `applicationId` `dev.miai.orbittouch`, même
signature épinglée, réglages conservés).

Règle permanente de Miai : dans tout le code, toujours faire
attention à la **fluidité, la sécurité et la batterie**
(voir `docs/PRINCIPES.md`).

## Projet indépendant

**Ocelys est un projet indépendant, développé par Miai avec l'aide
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

## Branche principale

La refonte est devenue la branche principale (`main`) le 17 décembre
2026, à la version 1.0.0-refonte.16 ; les développements suivants
partent de `main`. Base sur un clone réel de Smart Island, purgé pour les règles
du projet : aucune permission `INTERNET`, pas de météo/géolocalisation
réseau, pas de vérification de mise à jour, pas de paroles en ligne,
Shizuku et HiddenApiBypass entièrement retirés (pas seulement désactivés
ou en stub), pas de localisation, pas d'usage-stats (applications
récentes abandonnées), pas de `WRITE_SECURE_SETTINGS`.

Réintégration des fonctionnalités par étapes testables (voir
`docs/REFONTE-INVENTAIRE.md`) : menu Autorisations fusionné, gestes de
bord (4 bords × 3 segments, désactivés par défaut), éléments flottants
(boutons/barres, menu en arc, dock, désactivés par défaut), option de
thème noir OLED complet pour les écrans d'options, accueil en grandes
sections (Île, Gestes, Éléments, Actions, Apparence, Autorisations,
Sauvegarde, À propos), recherche dans les réglages et catalogue
d'actions mutualisé (recherche, catégories, favoris, récents). L'ancienne
version 0.9.0, ancien contenu de `main`, reste archivée et récupérable :
tag `v0.9.0`, branche `archive/0.9.0`.

Sauvegarde et restauration manuelles uniquement, via le sélecteur de
fichiers du système : seul le format de sauvegarde Ocelys actuel est
reconnu à l'import ; les anciennes sauvegardes Orbit/Smart Island ne
sont plus prises en charge et sont refusées sans modifier les
réglages.

Licence : GPL-3.0 (voir `LICENSE`). En-têtes d'origine conservés,
modifications marquées dans les fichiers touchés.

Déploiement : Obtainium est le canal principal (pré-release
GitHub à chaque mise à jour, release stable sur tag) ; les
métadonnées F-Droid sont préparées mais
aucune demande n'est déposée (voir `docs/DEPLOIEMENT.md` et
`docs/FDROID.md`).
