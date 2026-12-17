# Refonte Ocelys (anciennement Orbit Touch) — inventaire hors Smart Island / Aura Island

> **Attention : Code généré par IA**

Audit préalable à une éventuelle refonte sur base clonée de Smart Island.
Ce document ne remplace pas le projet actuel, n'archive rien et ne pousse
rien : il classe ce qui existe réellement en 0.9.0 hors île, pour décider
quoi réintégrer, dans quel ordre, et à quel coût relatif.

## Méthode et périmètre

- Sources lues : historique du projet, `README.md`, `docs/PLAN.md`,
  `docs/PRIVACY.md`, `docs/DEPENDENCIES.md`, et inspection du code
  `app/src/main/java/dev/miai/orbittouch/` (modèles, overlays Canvas,
  service d'accessibilité, écrans Compose, sauvegarde, CI). Le README
  n'a pas été pris pour argent comptant : les écarts code/documentation
  sont signalés en §12.
- Version vérifiée dans le code : `versionName 0.9.0`, `versionCode 16`,
  `applicationId dev.miai.orbittouch`, minSdk 29, target/compileSdk 35.
- Hors périmètre (audit clone séparé) : tout le contenu Smart Island /
  Aura Island lui-même (pilule, modules média/notifications/charge/
  torche/minuteur, événements système, pilule divisée, règles
  contextuelles, etc.), y compris sa traduction et son lanceur rapide
  natif. Ici, on ne traite que les points de contact : actions qui
  ouvrent un widget, minuteur express qui pilote l'île, widget média
  qui lit l'état de l'île, profils qui activent/désactivent l'île.
- Décisions déjà prises par Miai, appliquées telles quelles :
  - zones libres actuelles : **abandonnées** (pas d'intérêt perçu) ;
  - « gestes libres » = gestes multi-doigts sur tout l'écran :
    **abandon si pas propre sans root** (voir §3.3, conclusion : abandon) ;
  - widgets natifs du clone (lanceur rapide, utilitaires, vrais
    widgets) recouvrent une partie de nos panneaux : classement
    prudent en §8, à confirmer par l'audit du clone.
- Règles non négociables pour toute réintégration : aucune permission
  `INTERNET`, aucune dépendance propriétaire, chaque fonction opt-in
  et désactivable séparément, icônes vectorielles (pas d'emojis),
  crédits visibles, même package et même signature (installation
  par-dessus), import du JSON de sauvegarde actuel.
- Effort relatif (réintégration dans une base clonée, pas réécriture
  from scratch) : **S** = petit (heures), **M** = moyen (1–2 jours),
  **L** = gros (plusieurs jours), **XL** = très gros. L'ordre est
  l'ordre de réintégration recommandé (§13), pas l'ordre historique.
- Verdicts : **Garder** (réintégrer tel quel ou quasi), **Adapter**
  (réintégrer en modifiant forme, périmètre ou implémentation),
  **Abandonner** (ne pas réintégrer ; le code actuel reste dans
  l'archive).

## 1. Socle et design

Le socle actuel est un module unique Kotlin, réglages en Jetpack
Compose Material 3, overlays en vues Canvas personnalisées, stockage
SharedPreferences, aucune injection de dépendances, aucune base de
données. C'est léger (~18 000 lignes Kotlin/XML au total, île
comprise) et c'est un atout à préserver dans la refonte : le clone
apportera sa propre architecture pour l'île, mais nos modules hors
île n'ont besoin que d'un service d'accessibilité, d'un WindowManager
et d'un magasin de réglages.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Module unique, découpage par domaines (`model/`, `gestures/`, `floating/`, `arcdock/`, `widgets/`, `service/`, `data/`, `ui/`, `icons/`) | Adapter | Garder le découpage logique, le brancher sur l'architecture du clone plutôt que dupliquer deux socles | Clone (structure), Kotlin | M | 1 |
| Réglages Compose Material 3, cartes arrondies, navigation par écrans (accueil, gestes, boutons, île, zones/widgets, autorisations) | Adapter | Direction artistique du clone pour l'île ; nos écrans doivent suivre la même DA sans perdre la lisibilité validée par Miai (cartes-boutons évidentes, libellés non cassés) | Compose Material 3 (Apache-2.0) | M | 1, puis par module |
| Thème : accent personnalisable, arrondi des cartes réglable, Material You optionnel, clair/sombre système | Garder | Préférence explicite de personnalisation ; exporté dans `appearance` | Compose, API 31+ pour dynamique (repli propre) | S | 2 |
| Sélecteur de couleur : palette (~26), HSV, hexadécimal (`ui/ColorChoices.kt`) | Garder | Réutilisé partout (accent, boutons, arc/dock, île) ; validé | Compose | S | 2 |
| Icônes vectorielles Canvas (`icons/OrbitIcons.kt`, `ui/OrbitIcon.kt`) + drawables Material Symbols en sous-ensemble | Garder | Règle « icônes, pas emojis » (retour Miai 0.8.0) ; zéro dépendance d'icônes lourde | Material Symbols Apache-2.0 (crédits) | S | 2 |
| Curseurs avec reset par curseur, bandeau « Annuler », reset par section avec confirmation | Garder | Demande explicite Miai (curseur changé par erreur = pénible) | Compose | S | 2 |
| Surbrillance des actions déjà configurées (teinte + coche) dans les sélecteurs | Garder | Demande explicite Miai ; évite les doublons involontaires | Compose | S | 4 |
| Sélecteur d'applications : recherche, chargement avec indicateur, tout sélectionner/désélectionner, compteur | Garder | Réutilisé par actions, profils, exclusions, île ; les correctifs 0.5.0/0.6.0 sont dedans | `<queries>` MAIN/LAUNCHER (pas de `QUERY_ALL_PACKAGES`) | S | 4 |
| Réordonnancement par flèches (menus, arc, dock, macros) | Garder | Simple, fiable au doigt, déjà partout | Compose | S | par module |
| Diagnostic dans les réglages (service actif ?, compteurs de zones/éléments actifs) | Adapter | Très utile pour déboguer MIUI ; à rebrancher sur les compteurs du clone | Service d'accessibilité (état statique) | S | 3 |
| Mention « Attention : Code généré par IA » (README, docs, en-têtes de fichiers) | Garder | Exigence Miai | — | S | 1 |
| Crédits open source dans l'app et le README (Smart Island GPL-3.0, Aura Island MIT, AndroidX/Material Symbols Apache-2.0) | Garder | Exigence Miai ; à mettre à jour selon ce que le clone copie réellement (copie littérale = crédits + licence GPL-3.0 d'autant plus stricts) | `THIRD_PARTY_NOTICES.md` | S | 1 |
| Stockage SharedPreferences, formats compacts versionnés tolérants (chaînes `v2;…` pour les éléments flottants, JSON tolérant phase 6 / arc-dock) | Adapter | Fonctionne et migre bien, mais formats maison fragiles à long terme ; dans la refonte, préférer un format unique documenté tout en gardant la lecture des anciens (import JSON, §11) | Aucune (org.json système) | M | 2 |
| `allowBackup=false`, composants non exportés sauf lanceur, services protégés par permissions système | Garder | Posture sécurité/privacy validée | Manifeste | S | 1 |

## 2. Service d'accessibilité et exécution des actions (le moteur)

Tout hors-île repose sur `OrbitAccessibilityService` : il héberge les
overlays (zones de bord, boutons, arc/dock, widgets), reçoit les
changements de fenêtre (`typeWindowStateChanged` uniquement,
`canRetrieveWindowContent=false`), déduit l'application au premier
plan et la précédente, applique les profils et exécute les actions
via `ActionExecutor`. C'est le module à réintégrer en premier après
le socle : sans lui, rien d'autre ne fonctionne.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Service d'accessibilité sans lecture d'écran, filtre anti-boucle sur nos propres overlays, exclusion SystemUI | Garder | Le filtre anti-clignotement (bug 0.2.1) est un acquis critique ; le clone aura le même risque avec ses overlays | Permission d'accessibilité (opt-in utilisateur), `TYPE_ACCESSIBILITY_OVERLAY` | M | 3 |
| Détection application au premier plan / précédente (changements de fenêtre seulement, rien stocké) | Garder | Alimente profils, exclusions, masquage widgets, action « application précédente » | Service d'accessibilité | S | 3 |
| Rafraîchissement regroupé des overlays sur changement de préférences (débounce 250 ms) | Garder | Évite de recréer les fenêtres à chaque clé écrite | SharedPreferences listener | S | 3 |
| `ActionExecutor` : actions globales d'accessibilité + intents + AudioManager + torche partagée | Garder | Point unique d'exécution, catalogue §5 | Service, `TorchController` (à mutualiser avec l'île du clone) | S | 3 |
| Toasts d'explication quand une action est impossible (pas d'app précédente, fichier inaccessible, autorisation manquante…) | Garder | Transparence appréciée ; jamais d'échec silencieux | — | S | 3 |
| Retour haptique (vibration) réglable par module | Garder | `VIBRATE` normale, opt-in par réglage | Permission `VIBRATE` | S | 4 |
| Animations d'activation au choix (aucune / classique / halo / rebond) + aperçu | Garder | Choix explicite Miai (ancienne animation conservée en option) ; bug d'aperçu corrigé en 0.8.0, ne pas régresser | Overlay temporaire (type de fenêtre à revérifier dans le clone) | S | 4 |

## 3. Gestes

### 3.1 Gestes de bord (phase 2, cœur historique)

12 zones (4 bords × 3 segments), chacune activable, avec 9
déclencheurs assignables : glisser, glissement long (distance),
glissé long (temps), 4 directions, tap, appui long. Réglages globaux :
épaisseur, longueur de segment, distance de déclenchement, seuil
glissement long, durées appui long / glissé long, vibration,
animation d'activation, affichage des zones, distance au bord,
décalages X/Y, actif aussi dans Orbit Touch (test). Défauts prudents :
fonction désactivée par défaut, quelques actions d'exemple sur les
segments centraux.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Zones de bord 4×3, 9 déclencheurs par zone | Garder | Fonction fondatrice, testée et validée sur le Redmi ; rien d'équivalent dans Smart Island | Service d'accessibilité, overlay bord d'écran | L | 4 |
| Réglages géométrie (épaisseur, longueur, seuils, décalages, distance au bord) + reset | Garder | Réglages fins indispensables face à la navigation gestuelle système/MIUI | Compose | M | 4 |
| « Activer aussi dans Orbit Touch » (test sans sortir de l'app) | Garder | Demande Miai, évite des allers-retours | Détection premier plan | S | 4 |
| Affichage des zones (aperçu) | Garder | Indispensable pour régler | Overlay | S | 4 |
| Double tap sur zones de bord | Adapter (à ajouter ou à retirer des promesses) | **Absent du code actuel** : `Trigger.DOUBLE_TAP` existe mais `ZoneSettings.choiceFor` renvoie toujours « Aucune » ; seul les zones libres l'avaient. Si on le veut, c'est un ajout (délai d'attente vs réactivité du tap) à décider, pas un acquis à réintégrer | Overlay gestes | S–M | 4 (décision) |
| Applications exclues pour les gestes de bord | Adapter (à ajouter) | Aujourd'hui les exclusions ne couvrent que les zones libres (et les notifications de l'île) ; les transférer aux gestes de bord serait cohérent, surtout si les zones libres disparaissent | Premier plan, sélecteur d'apps | S | 4 |
| Conflit navigation gestuelle système | Adapter | Limite connue sans root : zones/seuils réglables, documentation claire ; pas de solution magique | — | S | 4 |

### 3.2 Zones libres (phase 5) — abandonnées

Zones rectangulaires/circulaires/bandes positionnables dans l'écran,
10 déclencheurs (dont double tap), formes, opacité, sensibilité,
éditeur visuel avec miniature, applications exclues, exemple
préconfiguré, désactivées par défaut.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Zones libres (modèle, overlay, écran d'édition) | **Abandonner** | Décision Miai : il n'en voit pas l'intérêt ; en plus une fenêtre overlay capte les touches de son rectangle, source de conflits | — (retrait : modèle phase 6, overlay, UI) | S (retrait propre) | 1 (ne pas réintégrer) |
| Double tap (concept) | Adapter | À reporter éventuellement sur boutons/zones de bord (voir ci-dessus), pas à garder via les zones libres | Overlays tactiles | S–M | 4–5 |
| Applications exclues (concept) | Adapter | À reporter sur gestes de bord / profils (§3.1, §9) | Premier plan | S | 4 |
| Clés JSON `freeZones*` à l'import | Adapter | Ignorer proprement à l'import d'anciennes sauvegardes, sans erreur ni résurrection de la fonction | Import JSON §11 | S | 2 |

### 3.3 Gestes libres multi-doigts tout écran — abandon recommandé

Ce que Miai entend par « gestes libres » : des gestes compliqués sur
tout l'écran, par exemple à trois doigts, sans zone prédéfinie.

Constat technique (sans root, sans lecture d'écran) : Android ne
fournit aucun moyen propre d'observer les touches multi-doigts
destinées aux autres applications. Un service d'accessibilité peut
*déclencher* des gestes (`dispatchGesture`) et recevoir les
changements de fenêtre, mais pas écouter le flux tactile global.
La seule façon de capter trois doigts partout est une fenêtre overlay
plein écran tactile… qui capte alors **toutes** les touches et
empêche l'application en dessous de fonctionner. Les variantes
« passives » (fenêtre non tactile) ne reçoivent rien. Shizuku/root/
hidden APIs sont exclus par les règles du projet.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Gestes multi-doigts tout écran | **Abandonner** | Pas propre sans root : soit on bloque les touches des apps, soit on ne détecte rien. Conforme à la décision Miai (« abandon si pas propre ») | — | — | — |
| Multi-doigts sur nos propres surfaces (bouton, poignée d'arc, île) | Adapter (optionnel, plus tard) | Techniquement propre : nos fenêtres reçoivent leurs touches. Ex. tap à deux doigts sur un bouton = action secondaire. À ne faire que si Miai le demande après la refonte de base | Overlays existants | M | après refonte |
| Mode « capture » temporaire activé par une action (overlay plein écran éphémère qui lit un geste puis se retire) | Adapter (à écarter sauf demande) | Propre mais change l'expérience : il faut d'abord déclencher le mode, ce n'est plus un geste libre spontané | Overlay plein écran temporaire | M | après refonte |


## 4. Boutons, barres, menu en arc et dock

Depuis la 0.8.0, ce sont quatre **types d'éléments flottants** dans
une seule liste (plafond d'interface : 16 éléments), chacun créable,
activable, configurable, supprimable séparément, désactivés par
défaut au niveau global. Migration automatique des anciens réglages
arc/dock séparés. C'est, avec les gestes de bord, le deuxième pilier
hors île.

### 4.1 Boutons et barres

Formes cercle / carré arrondi / pilule horizontale / barre
verticale, longueur et largeur réglables séparément, icône intégrée
(10 choix vectoriels), taille, couleur ou accent, opacité, position
en pourcentage (stable en rotation), déplaçable au doigt avec
position persistée et synchronisée dans les réglages, déclencheurs
tap / appui long / glissement long (distance) / glissé long (temps) /
4 directions, masquage automatique semi-transparent **et/ou**
replié au bord (combinables, délai et opacité réglables), menu
radial/grille/liste jusqu'à 6 entrées réordonnables, sous-menu
(second niveau, 6 entrées), exemple « Menu rapide » désactivé par
défaut.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Éléments flottants bouton/barre, formes, dimensions séparées, position % | Garder | Cœur validé ; position en % = robuste rotation/résolution | Service, overlay Canvas | L | 5 |
| Déplacement au doigt + persistance + synchro réglages | Garder | Correctif 0.3.1 acquis | Overlay, magasin de réglages | S | 5 |
| Déclencheurs multiples par élément (tap, appui long, glissements) | Garder | Personnalisation poussée demandée | Overlay tactile | M | 5 |
| Masquage semi-transparent et/ou replié, combinables | Garder | Demande explicite Miai (« rétractable ET semi-transparent ») | Overlay, minuteurs | S | 5 |
| Menus radial/grille/liste (6 entrées, réordonnables) | Garder | Signature du produit ; limite connue : radial près d'un bord peut chevaucher légèrement | Overlay Canvas | M | 5 |
| Sous-menu (second niveau) | Garder | Livré 0.6.0 ; un seul sous-menu par élément, ouvert par une entrée « Sous-menu » du menu principal | Overlay menu | S | 5 |
| Ancrage magnétique aux bords | Adapter (reste à faire) | Jamais livré (reste explicite du plan) ; ne pas le présenter comme existant | Overlay | S–M | après refonte |
| Double tap / glisser simple sur bouton | Adapter (absents) | `FloatingItem.choiceFor` renvoie « Aucune » pour `DOUBLE_TAP` et `SWIPE` : le glisser sert au déplacement. Cohérent, à documenter, pas un bug | — | — | — |

### 4.2 Menu en arc

Poignée au bord gauche/droit (position, longueur, épaisseur,
couleur, opacité), glisser vers l'intérieur, jusqu'à 8 actions/apps
en arc sous le pouce (rayon, taille d'icônes, angle d'ouverture,
durée d'animation, vibration, noms affichables), viser surligne,
relâcher déclenche, centre/hors arc annule. Désactivé par défaut.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Menu en arc complet | Garder | Choix Miai (« Les deux, optionnel toujours »), inspiré Side Dock/Arc sans en reprendre IA cloud ni historique presse-papiers | Overlay Canvas, catalogue d'actions | M | 6 |
| Plusieurs arcs simultanés (types d'éléments) | Garder | Acquis 0.8.0, profils via `floatingEnabled` | Liste d'éléments | S | 6 |

### 4.3 Dock escamotable

Languette au bord (tap ou glisser), panneau jusqu'à 12 entrées
apps/outils réordonnables (largeur, icônes, colonnes 2–4, arrondis,
couleur/opacité panneau, masquage automatique, fermeture au toucher
extérieur ou après choix), curseur de volume intégré, curseur de
luminosité optionnel (accès spécial « modifier les réglages
système », demandé au premier usage seulement), libellés courts ou
deux lignes jamais coupés, icônes vectorielles. Désactivé par défaut.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Dock escamotable complet | Garder | Choix Miai, optionnel toujours ; recoupe partiellement un lanceur rapide natif mais reste un panneau persistant différent (voir §8 lanceur) | Overlay Canvas, catalogue d'actions | M | 6 |
| Curseurs volume/luminosité intégrés au dock | Garder | Volume sans permission ; luminosité via accès spécial opt-in, jamais imposé | AudioManager ; `Settings.System.canWrite` | S | 6 |
| Plusieurs docks simultanés | Garder | Acquis 0.8.0 | Liste d'éléments | S | 6 |

## 5. Catalogue d'actions complet

31 valeurs `GestureAction` (dont « Aucune »), assignables partout où
un déclencheur existe : zones de bord, boutons/barres (direct et
menus/sous-menu), arc, dock, macros. La cible éventuelle est portée
par `ActionChoice` (paquet, URI, identifiant, texte ou clé selon
l'action) avec libellé affichable. Aucune action ne lit le contenu
de l'écran.

| Action | Verdict | Justification / limite réelle | Dépendances / permissions | Effort | Ordre |
|---|---|---|---|---|---|
| Aucune | Garder | État neutre nécessaire | — | S | 3 |
| Retour, Accueil, Applications récentes, Volet de notifications, Réglages rapides, Écran partagé, Capture d'écran, Verrouiller, Menu d'alimentation | Garder | Actions globales d'accessibilité, fiables, sans permission ajoutée | Service d'accessibilité | S | 3 |
| Lampe torche | Garder | État partagé avec l'île (`TorchController`) ; à mutualiser avec le clone, intensité Aura hors périmètre | CameraManager (aucune permission caméra) | S | 3 |
| Volume + / Volume − | Garder | Flux musique, interface système affichée | AudioManager | S | 3 |
| Lecture/pause, Piste suivante, Piste précédente | Garder | Touches média dispatchées, sans accès notifications | AudioManager | S | 3 |
| Ouvrir une application | Garder | Sélecteur d'apps, intent de lancement | `<queries>` lanceur | S | 3 |
| Application précédente | Garder | Déduite des changements de fenêtre ; inconnue au démarrage du service (toast explicite) ; jamais stockée | Premier plan | S | 3 |
| Raccourci vers un fichier | Garder | Sélecteur système, URI persistante sur ce seul fichier ; après restauration JSON, rechoix parfois nécessaire (dit à l'utilisateur) | SAF, `FLAG_GRANT_READ_URI_PERMISSION` | S | 3 |
| Afficher/masquer un widget | Adapter | Dépend du sort des widgets (§8) ; cible = type de panneau | Widgets superposition | S | 8 |
| Curseur de volume / Curseur de luminosité | Adapter | Les deux ouvrent aujourd'hui le **même** panneau « Volume et luminosité » ; soit garder un panneau combiné honnête, soit deux panneaux distincts. Luminosité = accès spécial opt-in | Panneau curseurs, `canWrite` | S | 8 |
| Lancer une macro | Garder | Voir §6 | Macros | S | 7 |
| Coller un texte enregistré | Adapter | Ne colle pas vraiment : copie dans le presse-papiers + toast « appui long pour coller » (impossible sans lecture d'écran). Garder en le nommant honnêtement | Presse-papiers §7 | S | 7 |
| Presse-papiers (panneau) | Garder | Voir §7 | Panneau presse-papiers | S | 7 |
| Rotation automatique | Garder | Bascule `ACCELEROMETER_ROTATION` ; sans accès spécial, ouvre l'écran d'autorisation avec explication | `Settings.System.canWrite` opt-in | S | 3 |
| Ne pas déranger | Garder | Bascule filtre d'interruption ; sans accès politique notifications, ouvre l'écran système | `NotificationManager` policy access opt-in | S | 3 |
| Minuteur express | Adapter | **Force l'activation de l'île et de son module minuteur** dans le code actuel ; dans la refonte, brancher sur le minuteur du clone sans réactiver silencieusement des modules désactivés, ou demander | Île du clone (point de contact) | S | 8 |
| Ouvrir un réglage précis | Garder | 10 cibles (Wi-Fi, Bluetooth, affichage, son, batterie, apps, accessibilité, date, saisie, sécurité) + repli réglages généraux ; c'est la voie honnête pour Wi-Fi/données/mode avion non basculables sans root | Intents Settings | S | 3 |
| Basculer de profil | Adapter | Dépend des profils refondus (§9) ; bascule manuel on/off du profil nommé | Profils | S | 9 |
| Sous-menu | Adapter | N'a de sens que comme entrée d'un menu de bouton ; assignée ailleurs, elle affiche un toast. La restreindre aux menus dans le sélecteur | Menus flottants | S | 5 |
| Changer de mode de saisie | Garder | Sélecteur système, repli réglages de saisie si MIUI bloque ; demande explicite Miai | InputMethodManager | S | 3 |

Actions demandées/évoquées mais **absentes** du code (à ne pas
présenter comme existantes) : QR code, raccourci d'application
(app shortcuts), bascule Wi-Fi/données/mode avion directe
(impossible sans root, remplacée par « ouvrir un réglage précis »),
ancrage magnétique.

## 6. Macros

Séquences d'actions éditables et réordonnables, délai par étape
(0–10 s, défaut 350 ms), jusqu'à 30 macros de 20 étapes à l'import,
imbrication macro-dans-macro bornée (profondeur 2, toast si dépassé),
lancées par l'action « Lancer une macro » depuis n'importe quel
déclencheur.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Macros éditables/réordonnables avec délais | Garder | Différenciant, aucun équivalent attendu dans le clone | Catalogue d'actions, Handler | M | 7 |
| Garde-fous d'imbrication | Adapter | Profondeur bornée mais pas d'annulation en cours d'exécution, et une macro peut contenir sous-menu (toast), bascule de profil, minuteur… : ajouter arrêt propre et exclure les actions sans sens en macro | Exécuteur | S | 7 |
| Étapes conditionnelles / boucles | Abandonner (non existant) | Jamais livré, hors demande ; ne pas l'ajouter pendant la refonte | — | — | — |

## 7. Presse-papiers

Deux volets distincts : textes enregistrés par l'utilisateur
(ajout/suppression dans les réglages, panneau pour recopier,
action « coller » = copie) et historique local opt-in (désactivé par
défaut, 30 textes max, dédupliqué, effaçable, alimenté uniquement à
l'ouverture d'un panneau widget car Android limite la lecture en
arrière-plan). Tout reste local ; en revanche textes et historique
sont inclus dans l'export JSON (à signaler, voir §11).

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Textes enregistrés + panneau + action copie | Garder | Utile, simple, aucun équivalent natif attendu ; nommer honnêtement (copie, pas collage direct) | ClipboardManager, panneau | S | 7 |
| Historique local opt-in, effaçable, plafond 30 | Garder | Opt-in strict, conforme au refus de l'historique imposé de Side Dock ; capture à l'ouverture seulement = limite Android assumée et dite | ClipboardManager, panneau | S | 7 |
| Capture à l'ouverture de **n'importe quel** widget | Adapter | Effet de bord actuel : `show()` capture avant d'afficher, quel que soit le panneau. Restreindre au panneau presse-papiers (et à l'action dédiée) pour être prévisible | Widgets | S | 7 |
| Historique dans l'export JSON | Adapter | Aujourd'hui exporté avec le reste ; proposer exclusion par défaut ou avertissement clair à l'export | Sauvegarde §11 | S | 2 |


## 8. Widgets en superposition

Panneaux flottants Canvas (pas des widgets d'écran d'accueil),
déclenchés par action assignable ou depuis les réglages, **un seul
panneau à la fois**, déplaçable au doigt avec position persistée,
3 largeurs préréglées (240/300/350 dp, hauteur fixe par type),
masquage automatique (délai réglable, 0 = jamais ; changement
d'application optionnel), activation globale + par panneau, design
noir OLED cohérent avec l'île. Miai a compris et validé le principe,
mais le clone apporte lanceur rapide, utilitaires et vrais widgets :
classement prudent, à confirmer par l'audit du clone avant de
réintégrer quoi que ce soit de cette section.

| Panneau | Verdict prudent | Justification / état réel | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Agenda (événements du jour) | Adapter | Lecture locale à l'ouverture, jamais stockée ; mais si le clone a un widget calendrier/agenda natif, doublon. Ne garder que si le clone n'a rien d'équivalent, et alors en opt-in strict | `READ_CALENDAR` opt-in, CalendarContract | M | 8 (après audit clone) |
| Tâches (liste locale, cocher dans le panneau, édition dans les réglages, 8 affichées) | Garder (simplifié) | Aucun équivalent natif plausible dans une île ; données locales exportées. Simplifier : une seule liste, pas de dates/rappels (jamais livrés) | Stockage local, panneau | S | 8 |
| Notes (texte unique, lecture seule dans le panneau, édition dans les réglages) | Adapter | Très basique (un bloc de texte) ; fusionner avec tâches en un panneau « Tâches et notes » ou abandonner si le clone a des notes. Ne pas en faire un éditeur | Stockage local, panneau | S | 8 |
| Lanceur (apps épinglées, grille 4×3) | Abandonner si lanceur rapide natif confirmé, sinon Adapter | Recoupement direct avec le lanceur rapide du clone et avec notre dock. État réel faible : sans épinglage, affiche les 12 premières apps du système ; icône = initiale du nom, pas l'icône de l'app. Si gardé : vraies icônes, épinglage obligatoire | PackageManager, épinglées | M | 8 (après audit clone) |
| Média (titre/artiste, précédent/lecture/suivant) | Abandonner | Doublon de l'île média du clone ; dépend en plus de l'état interne de notre île actuelle (`IslandRuntime`) et de l'accès notifications opt-in | Île, accès notifications | — | — |
| Batterie détaillée (niveau, charge, température, tension) | Abandonner (sauf demande) | L'île du clone couvre niveau/charge ; température/tension sont de niche. À ne ressortir que si Miai le réclame | BatteryManager (sticky intent) | S si gardé | — |
| Curseurs volume et luminosité | Adapter | Garder comme **panneau utilitaire assignable** (actions dédiées §5) plutôt que « widget » ; vérifier si les utilitaires natifs du clone le rendent inutile. Luminosité opt-in accès spécial | AudioManager, `canWrite` | S | 8 |
| Presse-papiers (textes + historique, recopier au tap) | Garder | Voir §7 ; aucun équivalent natif attendu | ClipboardManager | S | 7 |
| Mécanique panneau (déplacement, position persistée, tailles, masquage auto, un à la fois) | Garder | Socle réutilisable par les panneaux conservés | Overlay Canvas, service | M | 7–8 |
| Redimensionnement libre au doigt, ancrage magnétique, apps récentes du lanceur | Abandonner (non existants) | Restes explicites jamais livrés ; tailles préréglées seulement | — | — | — |

## 9. Profils

Profils nommés (jusqu'à 20 à l'import) avec condition manuel /
application au premier plan / orientation / horaire (plage pouvant
traverser minuit). Un profil ne contient **pas** de réglages propres :
cinq interrupteurs on/off (gestes, flottants dont arc/dock, zones
libres, île, widgets). Évaluation : premier profil conditionnel qui
correspond, sinon profil manuel actif. Bascule par action dédiée.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Profils on/off par sous-système, conditions app/orientation/horaire/manuel | Adapter | Concept validé mais implémentation à corriger avant réintégration (voir ci-dessous) ; retirer l'interrupteur zones libres, brancher l'interrupteur île sur le clone | Premier plan, orientation, horloge | M | 9 |
| Déclenchement horaire | Adapter (correctif requis) | **Pas de minuteur** : l'heure n'est relue qu'au rafraîchissement (changement d'app, de réglages, de configuration). Un profil 22 h–7 h ne bascule pas à 22 h si rien d'autre ne se passe. Ajouter une vérification périodique légère ou une alarme exacte opt-in | Handler/alarme | S | 9 |
| Priorité des conditions | Adapter | Premier correspondant dans la liste ; un profil orientation correspond toujours (portrait ou paysage) et peut masquer durablement manuel et suivants. Rendre la priorité explicite et réordonnable | UI profils | S | 9 |
| Profils = instantanés complets de réglages | Abandonner (non existant) | Jamais livré ; gros chantier, hors refonte sauf demande Miai | Tout le magasin de réglages | XL si demandé | — |

## 10. Autorisations

Manifeste actuel, vérifié : `SYSTEM_ALERT_WINDOW`, `VIBRATE`,
`READ_CALENDAR` (opt-in agenda), `ACCESS_WIFI_STATE`,
`ACCESS_NETWORK_STATE` (normales, événements île), 
`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (menu Autorisations
uniquement). Aucune `INTERNET`. Accès spéciaux demandés seulement au
premier usage : superposition, accessibilité, accès notifications
(île), modifier les réglages système (luminosité/rotation), ne pas
déranger, exemption batterie, relance automatique constructeur,
paramètres restreints.

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Menu Autorisations : états lus en direct au retour, explications, boutons vers les bons écrans, aucune demande automatique | Garder | Demande explicite Miai (0.7.1) ; essentiel sur MIUI/Android 13 | Intents Settings, relecture au retour | M | 3 |
| Relance automatique constructeurs (MIUI en premier, puis Oppo/Vivo/Samsung/Asus…), état « À vérifier » | Garder | Non lisible par Android : honnêteté de l'état affiché à conserver | Intents constructeurs avec replis | S | 3 |
| Paramètres restreints : fiche infos app + étapes numérotées du menu ⋮ | Garder | Blocage réel rencontré à l'installation | Intent fiche application | S | 3 |
| Exemption optimisation batterie depuis le menu seulement | Garder | Évite l'arrêt MIUI sans demande surprise | `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | S | 3 |
| Calendrier opt-in | Adapter | Ne déclarer/demander que si le panneau agenda survit à l'audit clone (§8) ; sinon retirer la permission du manifeste | Agenda | S | 8 |
| Wi-Fi / état réseau (normales) | Adapter | Ne servent qu'aux événements de l'île : sort lié à l'audit clone ; ne pas les garder « au cas où » | Île | S | audit clone |
| Liste blanche de permissions en CI (`scripts/check_project.py`) | Garder | Verrou anti-régression : toute permission hors liste fait échouer la CI ; étendre la liste seulement par décision explicite | CI §12 | S | 1 |

## 11. Sauvegarde JSON (export/import manuel)

Export/import **manuels uniquement**, via sélecteur de fichiers
système (aucune permission de stockage large), fichier
`orbit-touch-parametres.json`, `schemaVersion 1` stable depuis la
0.4.0 : les nouveautés ajoutent des clés, les anciennes versions
ignorent l'inconnu, un schéma plus récent est refusé proprement.
Sections : `appearance`, `gestures`, `floating` (arc/dock inclus par
élément), `island` (dont sous-sections clone/Aura), `phase6`
(zones libres, widgets, tâches, notes, macros, presse-papiers,
profils), `arcDock` hérité (premier arc/dock, pour compatibilité
descendante). Import tolérant : champs inconnus ignorés, manquants/
illisibles remplacés par défauts, valeurs bornées, plafonds de
listes, confirmation avant remplacement, compte des raccourcis
fichier signalé. Contient tâches/notes/textes/historique
presse-papiers ; ne contient ni notifications, ni session média, ni
agenda, ni minuteur en cours (durée seulement).

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| Export/import manuel, schéma versionné tolérant, confirmation | Garder | Demande explicite Miai, compatibilité entre versions prouvée depuis 0.4.0 | SAF, org.json | M | 2 |
| Import des sauvegardes actuelles dans la refonte | Garder (exigence) | Même package/signature + réglages conservés à l'installation par-dessus ; l'import JSON est le filet si réinstallation nécessaire. Mapper nos sections, ignorer proprement zones libres et ce que le clone ne reprend pas | Modèles refondus | M | 2, complété par module |
| Section `arcDock` héritée + migration arc/dock séparés → éléments | Garder (lecture) | Anciennes sauvegardes 0.7.0 importables ; en écriture, ne garder que si utile | Modèle flottants | S | 2 |
| Avertissement contenus sensibles à l'export (notes, tâches, presse-papiers, URI de fichiers) | Adapter | Aujourd'hui seule la note URI est dans le fichier ; le dire dans l'UI avant export | UI accueil | S | 2 |
| Sauvegarde automatique / cloud | Abandonner | Contraire aux règles (manuel seulement, `allowBackup=false`, pas de réseau) | — | — | — |

## 12. CI, signature, qualité

| Élément | Verdict | Justification | Dépendances | Effort | Ordre |
|---|---|---|---|---|---|
| CI GitHub Actions : contrôles projet, JDK 17, SDK 35, Gradle 8.11.1, `assembleDebug` + `lintDebug`, réessais Maven 429 sans `--refresh-dependencies`, artefact APK 14 jours | Garder | Chaîne éprouvée ; les réessais et l'absence de refresh sont des leçons de pannes réelles | GitHub Actions (actions MIT/Apache-2.0) | S | 1 |
| Signature debug épinglée : keystore en cache Actions, empreinte SHA-256 attendue dans le workflow, conversion PKCS12→JKS, échec explicite si cache absent ou empreinte différente, vérification de l'APK produit, nouvelle clé en opt-in explicite seulement | Garder | **Critique** : c'est ce qui garantit l'installation par-dessus avec réglages conservés. La refonte doit réutiliser exactement cette clé et ce workflow, sinon réinstallation forcée | Cache Actions, `ORBIT_DEBUG_KEYSTORE` | S | 1 |
| Même `applicationId dev.miai.orbittouch`, versionCode croissant | Garder | Condition de la mise à jour par-dessus | Build | S | 1 |
| `scripts/check_project.py` : permissions liste blanche, dépendances directes documentées, composants propriétaires interdits | Garder, étendre | Ajouter au fil de la refonte : absence d'`INTERNET` explicite, crédits présents, peut-être absence d'emojis-icônes | Python CI | S | 1 |
| Dépendances directes : AndroidX core/activity-compose/Compose BOM/UI/graphics/Material3, toutes Apache-2.0, documentées | Garder | Aucune propriétaire, aucun Play Services/Firebase ; toute dépendance du clone (Hilt, DataStore…) à auditer licence + nécessité avant reprise | `docs/DEPENDENCIES.md` | S | 1 |
| Tests automatisés | Adapter (absents) | **Aucun test unitaire/instrumenté dans le dépôt** : la validation est manuelle sur le Redmi + lint. Pour la refonte, au minimum des tests d'import JSON/migrations (le risque principal) | JUnit (à ajouter, EPL) | M | 2 |
| Release signée / v1 | Adapter (plus tard) | Phase 9 du plan jamais atteinte ; la refonte reste en debug épinglé tant que Miai teste | Keystore release à créer avec Miai | M | après refonte |

## 13. Écarts et points incertains vérifiés dans le code

Vérifiés par lecture du code 0.9.0, à ne pas redécouvrir pendant la
refonte :

1. **Double tap absent hors zones libres** : zones de bord et
   boutons renvoient « Aucune » pour `DOUBLE_TAP` (et `SWIPE` pour
   les boutons). La documentation ne le dit pas clairement.
2. **Profils horaires sans minuteur** : bascule seulement lors d'un
   rafraîchissement provoqué par autre chose (§9).
3. **Profil orientation prioritaire de fait** : il correspond
   toujours, donc peut masquer manuel et profils suivants selon
   l'ordre de la liste (§9).
4. **Minuteur express intrusif** : il réactive île + module minuteur
   même si l'utilisateur les avait désactivés (§5).
5. **Curseurs volume/luminosité = un seul panneau** combiné, malgré
   deux actions distinctes (§5, §8).
6. **Capture presse-papiers à l'ouverture de tout widget**, pas
   seulement du panneau presse-papiers (§7).
7. **Lanceur widget faible** : 12 premières apps système si rien
   d'épinglé, initiale au lieu de l'icône (§8).
8. **Sous-menu assignable partout** mais fonctionnel seulement dans
   un menu de bouton ; ailleurs, toast (§5).
9. **Macros sans annulation** en cours d'exécution (§6).
10. **Plafond 16 éléments flottants** appliqué par l'interface
    (boutons + barres + arcs + docks confondus), pas documenté
    dans le README qui parle encore de « jusqu'à 12 boutons/barres ».
11. **Historique presse-papiers, notes et tâches exportés** dans le
    JSON, sans avertissement UI dédié (§11).
12. **Aucun test automatisé** ; dépôt local dont l'historique git ne
    contient que le socle phase 1 (le reste est poussé par l'outil
    du connecteur, fichiers non suivis localement) : avant tout
    archivage/refonte, vérifier que l'état distant correspond bien
    à l'arbre local 0.9.0.
13. Champs `glyph` vides subsistant dans les modèles (vestiges
    pré-0.8.0) : inoffensifs, à nettoyer dans la refonte.
14. `visualFeedback` n'est pas exporté tel quel : dérivé de
    l'animation d'activation à l'import. Sans conséquence visible,
    mais à connaître pour la compatibilité JSON.

## 14. Ordre de réintégration recommandé

Chaque étape = version testable sur le Redmi, installée par-dessus,
sans régression de signature ni de réglages. Ne pas commencer
l'étape suivante sur un socle cassé.

1. **Socle du clone nettoyé** : package/signature/CI/contrôles
   repris tels quels, exclusions du clone (INTERNET, météo, Shizuku,
   hidden-API, localisation, usage-stats, polices copiées), crédits,
   mention IA, liste blanche permissions. Zones libres et gestes
   multi-doigts tout écran définitivement hors périmètre.
2. **Réglages et sauvegarde** : thème/accent/arrondis, sélecteur de
   couleur, curseurs reset/annuler, export/import JSON compatible
   actuel (lecture tolérante complète, écriture des sections
   réintégrées), tests d'import/migration.
3. **Moteur** : service d'accessibilité (filtre anti-boucle, premier
   plan/précédente), exécuteur d'actions de base (§5 sans widgets/
   macros/profils), menu Autorisations complet, diagnostic.
4. **Gestes de bord** : zones 4×3, déclencheurs, géométrie,
   animations d'activation, surbrillance configuré, sélecteur
   d'apps ; décision double tap et exclusions d'apps à ce moment.
5. **Boutons et barres** : éléments, formes, déplacement, masquages
   combinables, menus radial/grille/liste, sous-menu restreint aux
   menus.
6. **Arc et dock** comme types d'éléments, curseurs intégrés.
7. **Presse-papiers et macros** : textes, historique opt-in
   (capture restreinte), panneau, macros avec arrêt propre ;
   mécanique panneau flottant.
8. **Widgets restants après audit clone** : tâches, notes
   (fusionnées ?), curseurs utilitaires, agenda/lanceur seulement
   si le clone ne couvre pas ; minuteur express rebranché proprement.
9. **Profils corrigés** : priorité explicite, bascule horaire réelle,
   interrupteurs sans zones libres, action basculer.
10. **Polissage** : documentation (README, PRIVACY, DEPENDENCIES,
    PLAN), crédits à jour, vérification finale permissions/
    dépendances, test complet d'installation par-dessus depuis la
    0.9.0 avec réglages et import d'une sauvegarde 0.9.0.

## 15. Résumé classé

- **Garder** : socle léger Compose/Canvas, thème et couleurs,
  icônes vectorielles, curseurs reset/annuler, service
  d'accessibilité et exécuteur, gestes de bord, boutons/barres/
  menus/sous-menu, arc, dock, catalogue d'actions de base, macros,
  presse-papiers (textes + historique opt-in), menu Autorisations,
  sauvegarde JSON manuelle compatible, CI et signature épinglée.
- **Adapter** : découpage sur l'architecture du clone, formats de
  stockage, double tap (à décider), exclusions d'apps (à transférer
  aux gestes de bord), actions widget/curseurs/minuteur/sous-menu/
  coller (honnêteté et branchements), agenda/notes/lanceur/curseurs
  selon audit clone, profils (priorité + horaire), permissions
  calendrier/réseau selon fonctions conservées, tests d'import.
- **Abandonner** : zones libres, gestes multi-doigts tout écran
  (pas propre sans root), widget média, widget batterie détaillée,
  lanceur si lanceur rapide natif confirmé, sauvegarde automatique,
  et tout ce qui n'a jamais existé (ancrage magnétique,
  redimensionnement libre, profils-instantanés, macros
  conditionnelles) sauf demande nouvelle de Miai.
