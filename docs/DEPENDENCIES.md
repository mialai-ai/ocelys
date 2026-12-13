# Dépendances et licences

> **Attention : Code généré par IA**

Règle du projet : **aucune dépendance propriétaire dans l'application**. Pas de Google Play Services, pas de Firebase, pas d'analytics, pas de SDK publicitaire. Chaque dépendance directe ci-dessous est open source ; le script `scripts/check_project.py` échoue en CI si une dépendance directe n'est pas documentée ici ou si un composant interdit apparaît.

## Dépendances de l'application

| Artefact | Rôle | Licence |
| --- | --- | --- |
| `androidx.core:core-ktx` | Extensions Kotlin pour les API Android | Apache-2.0 |
| `androidx.activity:activity-compose` | Intégration Compose dans l'activité | Apache-2.0 |
| `androidx.compose:compose-bom` | Alignement des versions Compose | Apache-2.0 |
| `androidx.compose.ui:ui` | Boîte à outils d'interface Compose | Apache-2.0 |
| `androidx.compose.ui:ui-graphics` | Dessin et couleurs Compose | Apache-2.0 |
| `androidx.compose.material3:material3` | Composants Material 3 | Apache-2.0 |

Les dépendances transitives proviennent d'AndroidX et de Kotlin (Apache-2.0 pour l'essentiel) ; un audit complet des licences transitives est prévu en phase 6, avant la première release.

## Icônes

Icônes vectorielles dérivées de **Material Symbols** (Google), licence Apache-2.0, intégrées en sous-ensemble dans `app/src/main/res/drawable/` plutôt que via la bibliothèque d'icônes complète, pour garder l'APK léger.

## Outils de compilation (non embarqués dans l'APK)

| Outil | Licence |
| --- | --- |
| Gradle | Apache-2.0 |
| Android Gradle Plugin (`com.android.application`) | Apache-2.0 |
| Kotlin et plugin Compose (`org.jetbrains.kotlin.*`) | Apache-2.0 |
| Eclipse Temurin JDK 17 (CI) | GPL-2.0 avec exception Classpath |
| Actions GitHub : `actions/checkout`, `actions/setup-java`, `actions/upload-artifact` | MIT |
| `gradle/actions/setup-gradle` | Apache-2.0 |
| `android-actions/setup-android` | MIT |

Le SDK Android (plateforme et outils de build) est utilisé uniquement pour compiler, sous la licence du SDK Android ; aucun de ses composants propriétaires n'est embarqué dans l'application. L'application elle-même est sous GPL-3.0, compatible avec les licences ci-dessus.
