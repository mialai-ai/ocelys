# Mentions tierces

> **Attention : Code généré par IA**

Ce projet utilise des composants open source. Le détail des dépendances directes, de leur rôle et de leur licence figure dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md).

- AndroidX et Jetpack Compose — The Android Open Source Project, licence Apache-2.0.
- Kotlin — JetBrains, licence Apache-2.0.
- Material Symbols (icônes vectorielles dérivées, sous-ensemble) — Google, licence Apache-2.0.

Texte complet de la licence Apache-2.0 : https://www.apache.org/licenses/LICENSE-2.0

## Inspiration de design

- Clone Smart Island (0.8.0) : les comportements de l'île reprennent fidèlement ceux de [Smart Island](https://github.com/agupta07505/SmartIsland) d'Animesh Gupta (agupta07505), licence GPL-3.0 (même licence qu'Orbit Touch). Aucun fichier source de Smart Island n'a été copié tel quel : le code récupéré a échoué à un contrôle de sécurité d'exécution, les comportements ont donc été réécrits dans l'architecture d'Orbit Touch. Éléments de Smart Island exclus : permission INTERNET, météo en ligne, vérification de mise à jour, Shizuku (API/provider), HiddenApiBypass, localisation, PACKAGE_USAGE_STATS, WRITE_SECURE_SETTINGS, polices Lora/Inter Display/Poppins (SIL OFL 1.1, non copiées), Hilt/DataStore/baseline profile. Aucun composant de Smart Island n'est embarqué comme dépendance.

- Aura Island (0.9.0) : pilule divisée avec balayage, règles contextuelles (plein écran/jeux/paysage/verrouillé, Ne pas déranger, accent par application), batterie des écouteurs Bluetooth, sélecteur de sortie audio, intensité de torche réglable, anneau périmétrique de charge et protection anti-marquage sont inspirés de [Aura Island](https://github.com/pixelpulsegb/aura-island) de pixelpulsegb, licence MIT. Réécriture dans l'architecture d'Orbit Touch, aucun code copié. Éléments non repris : compagnon animal, API de cartes personnalisées, boutique/monnaie/mini-jeux, Health Connect.
