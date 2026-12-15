# Plan de développement

> **Attention : Code généré par IA**

## Appareil de référence

Redmi Note 10S, Android 13 (MIUI). Points d'attention propres à MIUI : démarrage automatique à autoriser manuellement, restriction de batterie à lever pour l'app, permission « afficher les fenêtres contextuelles » distincte de la superposition, et réglages restreints d'Android 13 pour le service d'accessibilité des apps installées hors Play Store. L'assistant de première configuration guidera l'utilisateur sur ces écrans.

## Phases

0. **Validation** — concept, nom, licence GPL-3.0, dépôt public. ✅
1. **Socle** — squelette Kotlin/Compose Material 3, CI GitHub Actions produisant un APK. ✅ (interface validée sur l'appareil de référence)
2. **Gestes** — zones sur les 4 bords, 3 segments par bord ; glisser vers l'intérieur, tap, appui long ; épaisseur, longueur, distance de déclenchement, vibration, retour visuel ; onboarding des permissions avec notes MIUI. Livré en 0.2.0, testé sur l'appareil de référence (zones stables, gestes fonctionnels en 0.2.3), retours intégrés en 0.2.4 (zones au bord réel de l'écran, décalages X/Y, test dans l'app). Restent pour une itération ultérieure : double tap, glisser + maintenir, apps exclues, profils portrait/paysage.
3. **Boutons et barres flottants** — livré en 0.3.0 : éléments configurables (forme cercle/carré arrondi/pilule/barre, icône intégrée, taille, opacité, couleur ou accent, position en pourcentage), déplaçables au doigt avec position persistée, tap et appui long assignables, masquage automatique (semi-transparent ou replié au bord), menu jusqu'à 6 actions en disposition radiale, grille ou liste. Restent pour une itération ultérieure : sous-menus, curseurs volume/luminosité dans les menus, ancrage magnétique aux bords.
4. **Smart Island** — états compact/déployé, alignement sur le poinçon caméra, file de priorité ; modules média, notifications filtrées, charge/batterie, minuteur, lampe torche.
5. **Personnalisation avancée** — profils nommés et conditions d'activation, import/export JSON validé, préréglages, thème et arrondis de l'app elle-même.
6. **Durcissement et v1** — audit des licences transitives, tests batterie, documentation, politique de confidentialité, release signée sur GitHub.

Chaque phase est testée sur l'appareil de référence et validée avant de passer à la suivante.

## Choix techniques

- Kotlin natif, module unique au départ, découpage par domaines (gestes, overlays, actions, island, réglages).
- Réglages en Jetpack Compose Material 3 ; overlays en vues personnalisées (Canvas) pour la légèreté et la précision tactile.
- Stockage local SharedPreferences (aucune dépendance ajoutée) ; pas de base de données lourde, pas de framework d'injection. Import/export JSON prévu en phase 5.
- Android 10 (API 29) minimum, cible API 35.
- Aucune dépendance propriétaire ; voir [DEPENDENCIES.md](DEPENDENCIES.md).
- Aucune permission `INTERNET` ; un script de contrôle (`scripts/check_project.py`) le vérifie en CI, ainsi que la documentation des licences des dépendances directes.

## Limites connues (sans root)

- Wi-Fi, données mobiles et mode avion ne peuvent pas être basculés directement : ouverture des panneaux système.
- Les gestes de bord peuvent entrer en conflit avec la navigation gestuelle du système : zones et sensibilité réglables.
- MIUI peut tuer les services en arrière-plan : guide de configuration dédié.
