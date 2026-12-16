# Orbit Touch

> **Attention : Code généré par IA**

Application Android open source de personnalisation :

- **Smart Island** : média, notifications, charge et activités en cours dans une pilule dynamique.
- **Boutons et barres flottants** : raccourcis déplaçables et menus (radial, grille, liste).
- **Gestes** : zones personnalisables sur les bords et les coins de l'écran.
- **Boutons, barres, menu en arc et dock** : types d'éléments flottants, chacun créable/activable/configurable/supprimable séparément.
- **Zones libres et widgets** : gestes hors bords, panneaux flottants (agenda, tâches, notes, lanceur, média, batterie, curseurs, presse-papiers), macros et profils.

Chaque élément vise une personnalisation poussée : taille, position, forme, couleurs, opacité, type d'appui, vibration, action associée et profils importables/exportables.

## État du projet

Version 0.9.0 — idées Aura Island dans la Smart Island, toutes optionnelles.

**Aura Island** : pilule divisée (deux activités côte à côte, balayage horizontal, ordre réglable), règles contextuelles (masquage plein écran/paysage/écran verrouillé/jeux choisis, respect de Ne pas déranger en mode pas de bannières ou atténuation, couleur d'accent par application), batterie des écouteurs Bluetooth si l'appareil l'expose à Android, sélecteur de sortie audio (panneau système, repli réglages du son), intensité de torche réglable (Android 13+, repli automatique), anneau périmétrique de charge qui s'estompe à partir du seuil réglé (80 % par défaut), protection anti-marquage (micro-déplacements et variation d'opacité réglables). Tout est désactivé par défaut, désactivable séparément, inclus dans la sauvegarde JSON (section `aura`, anciennes sauvegardes toujours importables). Inspiré d'[Aura Island](https://github.com/pixelpulsegb/aura-island) (pixelpulsegb, MIT), réécriture sans code copié ; compagnon animal et API de cartes personnalisées non repris. Limites : la batterie Bluetooth dépend de ce que l'appareil expose (broadcast système, aucune permission ajoutée) ; le plein écran est détecté via la barre de statut masquée, la liste de jeux choisis est le repli fiable ; Android ne laisse pas rerouter le média des autres apps, le sélecteur ouvre donc le panneau système.

Base 0.8.0 — arc/dock comme types de boutons, clone Smart Island, icônes vectorielles, reset des curseurs.

**Arc et dock dans les boutons** : la section séparée « Menu en arc et dock » disparaît de l'accueil. Dans « Boutons, barres, arc et dock », le type d'élément inclut Bouton, Barre, Menu en arc et Dock escamotable ; chaque arc/dock se crée, s'active/désactive, se configure et se supprime comme un bouton, plusieurs arcs/docks possibles. Migration automatique des anciens réglages arc/dock en éléments de la liste, anciennes sauvegardes JSON importables, profils couvrant arc/dock via les éléments flottants.

**Clone Smart Island** : réécriture fidèle des comportements de [Smart Island](https://github.com/agupta07505/SmartIsland) (Animesh Gupta, GPL-3.0) — regroupement des notifications, cooldown anti-rafale, préréglage écran verrouillé, points de confidentialité caméra/micro, historique opt-in en mémoire seulement, widgets de repos en rotation (horloge, batterie, date, prochaine alarme, vitesse réseau, non-lus, ne pas déranger), bulle gauche/droite, mode encoche collée, arrondi réglable, gestes quatre directions remappables avec sensibilité et haptique réglables, événements VPN/USB/point d'accès/économiseur de batterie en plus des événements 0.6.0, noir OLED et vitesse réseau conservés. Aucun fichier source de Smart Island n'a été copié tel quel : le code récupéré a échoué à un contrôle de sécurité d'exécution, donc les comportements ont été réécrits dans l'architecture d'Orbit Touch. Exclus : permission INTERNET, météo en ligne, vérification de mise à jour, Shizuku, HiddenApiBypass, localisation, usage-stats, écriture secure settings, polices copiées.

**Icônes et curseurs** : plus aucun emoji/glyphe texte comme icône — icônes vectorielles dessinées en Canvas partout (dock, arc, boutons, menus, widgets, île, réglages) ; libellés du dock courts ou sur deux lignes, jamais coupés au milieu d'un mot. Chaque curseur a un bouton reset et un bandeau « Annuler » après changement ; réinitialisation par section avec confirmation. Bug corrigé : le changement d'animation d'activation semblait sans effet (aperçu créé avec un type de fenêtre refusé silencieusement) ; les styles aucune/classique/halo/rebond sont désormais visiblement différents et l'aperçu joue au choix. Déclencheurs renommés « Glissement long (distance) » vs « Glissé long (temps) ».

Base 0.7.1 — menu de configuration des autorisations.

**Menu Autorisations** (depuis l'écran d'accueil) : chaque autorisation réellement utilisée est listée avec son état lu en direct à l'ouverture et au retour dans l'app, une explication courte et un bouton vers le bon écran système — superposition, accessibilité, accès aux notifications, calendrier (opt-in), modifier les réglages système, ne pas déranger, exemption d'optimisation batterie, **relance automatique** (écrans constructeurs, MIUI en premier ; état non lisible par Android, affiché « À vérifier ») et **paramètres restreints** (bouton vers la fiche « Infos sur l'application » d'Orbit Touch, là où se trouve le menu ⋮ « Autoriser les paramètres restreints », avec les étapes numérotées dans l'app ; requis sur Android 13 pour les apps installées hors Play Store). Aucune demande n'est lancée sans appui explicite. Les permissions normales (vibration, état Wi-Fi/connexion) sont rappelées comme automatiques.

Base 0.7.0 — menu en arc et dock latéral escamotable inspirés de Side Dock / Arc, toujours optionnels.

**Menu en arc** : poignée au bord gauche ou droit (position, longueur, épaisseur, couleur, opacité réglables) ; glisser vers l'intérieur ouvre jusqu'à 8 actions ou applications en arc sous le pouce (rayon, taille des icônes, angle d'ouverture et animation réglables), glisser jusqu'à une action la surligne avec vibration optionnelle, relâcher déclenche, relâcher au centre ou hors de l'arc annule.

**Dock escamotable** : languette discrète au bord, ouverte au tap ou au glisser, panneau jusqu'à 12 entrées apps/outils (largeur, icônes, colonnes, arrondis, couleur/opacité, délai de masquage automatique, fermeture au toucher extérieur ou après choix), curseur de volume intégré et curseur de luminosité optionnel (accès spécial « modifier les réglages système » accordé par l'utilisateur, aucune permission déclarée). Les deux sont désactivés par défaut, activables séparément, et leurs réglages sont inclus dans la sauvegarde JSON (anciennes sauvegardes toujours importables). Ni IA cloud ni historique de presse-papiers repris de Side Dock.

Base 0.6.0 — phases 5 et 6 et polissage de la Smart Island après retours sur captures.

**Smart Island polie** : le poinçon caméra est mesuré via `DisplayCutout` et réservé dans la mise en page compacte (icône à gauche du trou, valeur à droite, aucun texte dessous — l'heure n'est plus coupée) ; fond « Noir OLED uni » par défaut (noir complet `#000000` sans dégradé ni bordure, styles Dégradé et Teinté en option, halo désactivable) ; repos discret sans duplication de la barre de statut (widgets de repos au choix : discret, horloge, batterie, date, rotation ; heure et batterie désactivables séparément au repos/compact) ; carte déployée en grille sans chevauchement, boutons **contextuels seulement** en pilules libellées (une carte notification ne montre que Ouvrir / Répondre / actions de la notification / Masquer, jamais torche ni réglages) ; dialogue des applications autorisées sans grand vide ; boutons du minuteur lisibles. Nouveaux modules : **vitesse réseau** locale (débit descendant/montant via `TrafficStats`, échantillonné toutes les 2 s, aucune permission `INTERNET`), **événements système** animés et anti-rebond, catégories activables séparément (mode avion, Wi-Fi connecté/déconnecté avec nom du réseau si accessible sans localisation, données mobiles, Bluetooth/casque, silencieux/vibreur/ne pas déranger, batterie faible/charge, rotation verrouillée), **appels** prioritaires, **téléchargements** avec progression depuis les notifications, **réponses rapides** (`RemoteInput`) et actions des notifications quand elles existent.

**Zones libres (phase 5)** : zones de gestes positionnables/redimensionnables dans l'écran (coins intérieurs, bandes, formes simples), aperçu miniature et édition visuelle, déclencheurs tap, double tap, appui long, glisser, glissement long (distance) et glissé long (temps) et directionnel, applications exclues, sensibilité et opacité réglables. Limite Android assumée : une fenêtre overlay capte les touches qui commencent dans son rectangle ; taille, opacité, exclusions et désactivation rapide limitent les conflits.

**Widgets en superposition (phase 6)** : panneaux flottants agenda (événements du jour, permission calendrier **opt-in** seulement), tâches et notes locales modifiables, lanceur d'apps épinglées, média, batterie détaillée, curseurs volume/luminosité, presse-papiers. Déclenchables par action assignable aux gestes, boutons, zones et menus, déplaçables au doigt (position persistée), tailles préréglées, masquage automatique (délai, changement d'app), design noir OLED cohérent avec l'île. Sources locales uniquement.

**Nouvelles actions** assignables partout : afficher/masquer un widget, curseurs volume et luminosité, sous-menus de boutons (second niveau), macro (séquence d'actions avec délais, éditable et réordonnable, imbrication bornée), coller un texte enregistré (copié dans le presse-papiers, appui long pour coller — sans lecture de l'écran), historique local du presse-papiers opt-in, rotation automatique, ne pas déranger (si autorisé), minuteur express, ouvrir un réglage précis, basculer de profil, **changer de mode de saisie** (sélecteur système `InputMethodManager.showInputMethodPicker`, repli vers les réglages de saisie si le système bloque). **Profils** nommés avec conditions application au premier plan, orientation, horaire ou manuel, pour gestes, boutons, zones libres, île et widgets.

Base 0.5.0 — refonte de la Smart Island (voir Crédits ci-dessous) : états repos/compact/bannière/carte déployée/bulle secondaire, animations ressort, aperçu de démonstration, préréglages, calibration, réglages paysage, gestes sur l'île, couleurs fond/texte/accent/halo + Material You, palette élargie et sélecteur HSV/hex, glissé long en temps, surbrillance des actions configurées. Les gestes de bord (phase 2) et les boutons/barres flottants (phase 3) restent disponibles : zones sur les 4 bords, éléments déplaçables, menus radial/grille/liste jusqu'à 6 actions réordonnables, désormais avec sous-menu. Réglages migrés et sauvegarde JSON compatible (nouvelles clés île et section `phase6` tolérantes à l'import).

## Sauvegarde des paramètres

Export et import **manuels, uniquement à la demande** depuis l'écran d'accueil — aucune sauvegarde automatique en arrière-plan. Le fichier est un JSON lisible (`orbit-touch-parametres.json`) choisi via le sélecteur de fichiers du système, sans permission de stockage large. Il contient `schemaVersion`, la version de l'app et la date d'export, puis les réglages des gestes, des boutons flottants, de la Smart Island, des zones libres/widgets/macros/profils, du menu en arc et du dock, des animations et de l'apparence, sous des clés stables.

Compatibilité entre versions : l'import ignore les champs inconnus, remplace les champs manquants ou illisibles par les valeurs par défaut, borne les valeurs numériques et demande confirmation avant de remplacer les réglages actuels. Un fichier invalide ou un schéma plus récent que celui compris par l'app est refusé avec un message clair. Les raccourcis vers un fichier contiennent une URI : après restauration, il peut falloir rechoisir le fichier, car la permission d'accès accordée par le système n'est pas transférable d'un appareil ou d'une installation à l'autre. Le compte à rebours du minuteur en cours n'est pas exporté, seule sa durée l'est.

## Principes

- **Aucune autorisation réseau** : l'application ne déclare pas la permission `INTERNET` et ne contient ni analytics, ni publicité, ni service propriétaire.
- **Dépendances open source uniquement** : chaque dépendance directe et sa licence sont listées dans [docs/DEPENDENCIES.md](docs/DEPENDENCIES.md). Aucun Google Play Services, aucun Firebase.
- **Permissions minimales et expliquées** : superposition et accessibilité (sans lecture du contenu de l'écran, `canRetrieveWindowContent=false`) pour les gestes, boutons, zones et widgets ; l'accès aux notifications n'est demandé que si un module média/notifications de la Smart Island est activé, en opt-in, chaque module désactivable séparément, notifications filtrées par applications choisies ; le calendrier (`READ_CALENDAR`) n'est demandé que pour le widget agenda, en opt-in ; `ACCESS_WIFI_STATE` et `ACCESS_NETWORK_STATE` (permissions normales) ne servent qu'aux événements Wi-Fi/données mobiles de l'île, sans accès réseau. La vitesse réseau est calculée localement via `TrafficStats`.
- **Optimisation** : fonctionnement événementiel, aucune boucle d'interrogation, overlays créés uniquement quand ils sont visibles.

## Compilation

Le projet se compile avec le JDK 17 et le SDK Android 35 :

```bash
gradle :app:assembleDebug
```

Les APK de débogage sont aussi produits par GitHub Actions à chaque poussée sur `main` (onglet *Actions* du dépôt). La CI vérifie que l'APK est signé avec la clé de débogage épinglée du projet et échoue plutôt que de livrer un APK incompatible avec l'application déjà installée.

## Crédits

Le clone Smart Island d'Orbit Touch (0.8.0) reprend fidèlement les comportements de **[Smart Island](https://github.com/agupta07505/SmartIsland)**, application open source d'**Animesh Gupta** (agupta07505), distribuée sous licence **GPL-3.0** (comme Orbit Touch) : pilule autour du poinçon caméra, bannière qui s'ouvre en carte, bulle secondaire, regroupement des notifications, widgets de repos en rotation, gestes remappables, événements système, points de confidentialité, préréglages et aperçu de démonstration. C'est une **réécriture fidèle** dans l'architecture d'Orbit Touch (overlays Canvas, aucune dépendance ajoutée, aucune permission réseau) : **aucun fichier source de Smart Island n'a été copié tel quel**, le code récupéré ayant échoué à un contrôle de sécurité d'exécution. Exclus : Internet/météo, Shizuku, HiddenApiBypass, localisation, usage-stats, polices copiées. Merci à son auteur. Ces crédits sont aussi visibles dans l'application (écran d'accueil, carte « À propos et crédits open source », et écran de l'île).

Les idées Aura Island de la 0.9.0 (pilule divisée, règles contextuelles, batterie Bluetooth, sortie audio, intensité de torche, anneau de charge, anti-marquage) sont inspirées d'**[Aura Island](https://github.com/pixelpulsegb/aura-island)** de **pixelpulsegb**, licence **MIT** : réécriture dans l'architecture d'Orbit Touch, aucun code copié, tout optionnel et désactivé par défaut. Compagnon animal et API de cartes personnalisées non repris. Merci à son auteur ; crédits aussi dans l'application.

## Licence

Orbit Touch est distribué sous licence [GPL-3.0](LICENSE). Les dépendances tierces restent sous leurs licences respectives, toutes open source ; voir [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
