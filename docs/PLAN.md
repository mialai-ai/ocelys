# Plan de développement

> **Attention : Code généré par IA**

## Appareil de référence

Redmi Note 10S, Android 13 (MIUI). Points d'attention propres à MIUI : démarrage automatique à autoriser manuellement, restriction de batterie à lever pour l'app, permission « afficher les fenêtres contextuelles » distincte de la superposition, et réglages restreints d'Android 13 pour le service d'accessibilité des apps installées hors Play Store. L'assistant de première configuration guidera l'utilisateur sur ces écrans.

## Phases

0. **Validation** — concept, nom, licence GPL-3.0, dépôt public. ✅
1. **Socle** — squelette Kotlin/Compose Material 3, CI GitHub Actions produisant un APK. ✅ (interface validée sur l'appareil de référence)
2. **Gestes** — zones sur les 4 bords, 3 segments par bord ; glisser vers l'intérieur, tap, appui long ; épaisseur, longueur, distance de déclenchement, vibration, retour visuel ; onboarding des permissions avec notes MIUI. Livré en 0.2.0, testé sur l'appareil de référence (zones stables, gestes fonctionnels en 0.2.3), retours intégrés en 0.2.4 (zones au bord réel de l'écran, décalages X/Y, test dans l'app). Retours 0.3.0 traités en 0.3.1 : déclencheur « glisser long », glissement directionnel, durée d'appui long réglable, effets d'activation améliorés, nouvelles actions « raccourci vers un fichier » (sélecteur système, permission persistante URI) et « application précédente » (déduite des changements de fenêtre). Restent pour une itération ultérieure : double tap, apps exclues, profils portrait/paysage (le glisser + maintenir est livré en 0.5.0 comme « glissé long » en temps).
3. **Boutons et barres flottants** — livré en 0.3.0 : éléments configurables (forme cercle/carré arrondi/pilule/barre, icône intégrée, taille, opacité, couleur ou accent, position en pourcentage), déplaçables au doigt avec position persistée, tap et appui long assignables, masquage automatique (semi-transparent ou replié au bord), menu jusqu'à 6 actions en disposition radiale, grille ou liste. Retours 0.3.0 traités en 0.3.1 : longueur et largeur réglables séparément, durée d'appui long réglable, correctif de la position des boutons déplacés au doigt, affordance des cartes de réglages, indicateur de chargement de la liste des applications, réordonnancement des actions du menu, et les nouvelles actions ci-dessus (raccourci fichier, application précédente). Restent pour une itération ultérieure : sous-menus, curseurs volume/luminosité dans les menus, ancrage magnétique aux bords.
4. **Smart Island** — livrée en 0.4.0, refondue en 0.5.0 puis polie en 0.5.1 (poinçon caméra mesuré et réservé dans la mise en page compacte, fond noir OLED uni par défaut avec styles dégradé/teinté en option, repos discret configurable, carte déployée sans chevauchement, dialogue des applications et boutons du minuteur corrigés ; design inspiré de l'application open source Smart Island d'agupta07505, GPL-3.0 ; réécriture adaptée) : états repos/compact/bannière/carte déployée/bulle secondaire, animations ressort, aperçu de démonstration, préréglages et calibration, réglages paysage distincts, gestes sur l'île (tap, glisser haut/latéral, appui long lanceur rapide ou réglages), cartes média avec pochette/onde/progression, notification avec icône, charge et minuteur avec anneau, alerte vibrante de fin de minuteur, boutons « Tout sélectionner / Tout désélectionner » pour les applications autorisées, couleurs fond/texte/accent/halo + Material You. Ajouts 0.5.0 hors île : palette élargie et sélecteur de couleur personnalisé (app, boutons, île), geste « glissé long » en temps (zones et boutons, durée réglable, retour visuel), surbrillance des actions déjà configurées. Base 0.4.0 : pilule en superposition, états compact/déployé au toucher, alignement sur le poinçon caméra quand il est détecté, position/taille/opacité réglables, file de priorité (minuteur > notification > média > charge > torche > horloge/batterie) ; modules batterie/charge, lampe torche (état et bascule), minuteur (durée, démarrage, pause, réinitialisation), média et notifications filtrées. Les modules média et notifications sont en opt-in : l'accès aux notifications n'est demandé que si l'un d'eux est activé, le filtrage des notifications se fait par applications choisies (aucune choisie = aucune affichée), le contenu reste en mémoire seulement (jamais stocké ni journalisé) et chaque module est désactivable séparément. Retours 0.3.1 traités dans la même version : écran de menu des boutons refait, masquage rétractable et semi-transparent combinables, choix d'animation d'activation (aucune/classique/halo/rebond, avec aperçu), sauvegarde manuelle des paramètres en JSON compatible entre versions (export/import à la demande uniquement, aucune sauvegarde automatique ; schéma versionné, champs inconnus ignorés, valeurs bornées, confirmation avant remplacement, schéma trop récent refusé proprement ; les raccourcis fichier peuvent exiger de rechoisir le fichier après restauration).
5. **Gestes hors bords** *(à venir)* — zones et gestes dans l'écran, pas seulement sur les bords :
   - déclencheurs : zones libres positionnables (coins intérieurs, bandes, formes simples) avec les mêmes types d'appui et de glissement que les gestes de bord ;
   - conflits avec les applications : ne pas voler les touches destinées à l'app au premier plan — zones passives tant que le geste n'est pas reconnu, taille et sensibilité réglables, apps exclues, désactivation rapide ;
   - mode édition : placement et redimensionnement visuels des zones, aperçu du déclenchement, test sans sortir de l'app ;
   - performance : détection événementielle, aucune interrogation en boucle, zones invisibles sans coût de rendu permanent ;
   - vie privée : aucune lecture du contenu de l'écran (`canRetrieveWindowContent=false` inchangé), aucune donnée collectée.
6. **Éléments et widgets en superposition** *(à venir)* — afficher par-dessus l'écran actuel des widgets type agenda/tâches :
   - design UI : cartes et panneaux arrondis, cohérents avec les boutons flottants (couleur, opacité, taille réglables), lisibles sans masquer durablement l'app en dessous ;
   - mode édition et positionnement : déplacement au doigt, ancrage, redimensionnement, aperçu avant validation ;
   - déclencheurs d'affichage : geste, bouton flottant, horaire ou contexte, avec masquage automatique (délai, toucher en dehors, changement d'application) ;
   - sources de données locales sans réseau : aucune permission `INTERNET`, données lues localement uniquement (fichiers choisis via le sélecteur système, fournisseurs de contenu locaux quand l'utilisateur les autorise) ;
   - permissions et vie privée par source : chaque source (agenda, tâches, fichiers…) est opt-in, demandée séparément et désactivable, avec explication avant la demande ; contenu affiché en mémoire, jamais journalisé ;
   - performance et batterie : rendu uniquement quand le widget est visible, rafraîchissement événementiel plutôt qu'en boucle, pas de service permanent supplémentaire.
7. **Personnalisation avancée** — profils nommés et conditions d'activation, import/export JSON validé, préréglages, thème et arrondis de l'app elle-même.
8. **Durcissement et v1** — audit des licences transitives, tests batterie, documentation, politique de confidentialité, release signée sur GitHub.

Chaque phase est testée sur l'appareil de référence et validée avant de passer à la suivante.

## Choix techniques

- Kotlin natif, module unique au départ, découpage par domaines (gestes, overlays, actions, island, réglages).
- Réglages en Jetpack Compose Material 3 ; overlays en vues personnalisées (Canvas) pour la légèreté et la précision tactile.
- Stockage local SharedPreferences (aucune dépendance ajoutée) ; pas de base de données lourde, pas de framework d'injection. Sauvegarde JSON manuelle livrée en 0.4.0 ; profils nommés et préréglages en phase 7.
- Android 10 (API 29) minimum, cible API 35.
- Aucune dépendance propriétaire ; voir [DEPENDENCIES.md](DEPENDENCIES.md).
- Aucune permission `INTERNET` ; un script de contrôle (`scripts/check_project.py`) le vérifie en CI, ainsi que la documentation des licences des dépendances directes.
- Accès aux notifications : uniquement en opt-in pour les modules média/notifications de la Smart Island (phase 4), jamais demandé sinon ; contenu en mémoire seulement.
- CI : l'empreinte SHA-256 de la clé de signature de débogage est épinglée dans le workflow ; perte du cache de la clé ou empreinte différente = échec explicite, plutôt qu'un APK incompatible avec l'app installée. Une nouvelle clé ne peut être générée que par opt-in explicite (variable de dépôt).

## Limites connues (sans root)

- Wi-Fi, données mobiles et mode avion ne peuvent pas être basculés directement : ouverture des panneaux système.
- Les gestes de bord peuvent entrer en conflit avec la navigation gestuelle du système : zones et sensibilité réglables. Même vigilance pour les futurs gestes hors bords vis-à-vis des touches des applications.
- MIUI peut tuer les services en arrière-plan : guide de configuration dédié.
- Sans accès aux notifications (opt-in refusé), les modules média/notifications de la Smart Island resteront inactifs ; les autres modules fonctionneront normalement.
