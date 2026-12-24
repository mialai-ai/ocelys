# Conclusions argumentées pour relecture externe (2026-12-23)

Attention : Code généré par IA

Section destinée à être transmise telle quelle à un relecteur
externe (Mistral) : verdicts sur ses pistes, preuves mesurées,
limites honnêtes. Aucun secret, aucune donnée personnelle ; les
chiffres viennent des rapports diagnostic du mainteneur.

## Preuves mesurées (rapport 1.11.57, 8 min 18 écran allumé)

- CPU écran allumé 63,6 % d'un cœur ; île principale 1080×597 px
  à 58,9 dessins/s (29 349 dessins) ; écran éteint 0.
- Coupe-circuit déclenché à répétition : 54-64 dessins/s de coque
  pendant 3 s à entrées constantes (signature 339×94 px, alpha et
  échelle 1), dégels par « contexte changé » ou expiration 120 s.
- Le gel coupait l'enveloppe : coque principale 2 288 exécutions,
  ombre/clip 2 097, bulle secondaire 1 994, taille coque 1 994,
  alpha externe 113, contenu replié (couche) 88, sink (couche) 30,
  anti-marquage 22.
- L'intérieur replié continuait pendant le gel à ~60/s : surface
  coque (dessin) 29 347, face repliée stabilisée 29 246, alpha
  face échange 29 252, boîtes glyphe/valeur 29 218 chacune,
  taille contenu replié (layout) 29 152, masque trou caméra
  29 152, sink masquage (dessin) 27 470.
- Aucune écriture d'état au même rythme : minutes 2-8 entre 0 et
  90 écritures/min, recompositions de l'île 11, invalidate racine
  0, requestLayout racine 12, entrées de couche changées ≤ 149
  (largeur) sur toute la session.
- Lecture : invalidation sans trace d'écriture dans le sous-arbre
  du contenu replié ; le mécanisme précis reste non nommé. Le gel
  1.11.56/57 ne couvrait que l'enveloppe, d'où son inefficacité
  mesurée. Bug de trace corrigé en 1.11.58 : la base du delta du
  gouverneur était recapturée au cadre du déclenchement, d'où
  « top couches : aucune » dans les traces 1.11.57.

## Pistes externes, première série (vérifiées dans le code)

- « Visualiseur musique sans gate » : écartée. Le visualiseur est
  gaté par la visibilité et l'état de lecture, cadencé en escalier
  ~18 images/s visible, barres statiques en pause
  (`ui/CollapsedNotificationAudio.kt`, `ui/SteppedPulse.kt`).
- « Boucle de sortie paysage » : écartée comme boucle permanente ;
  transitions bornées avec snap exact en fin de ressort
  (`ui/LandscapePillExit.kt`).
- « Tickers en cumul » : écartée ; tickers coalescés sur grille
  commune, gatés par visibilité, aucun ne tourne écran éteint
  (mesuré ~0,1 % d'un cœur écran éteint).
- « LED » : partielle. Les rafales LED sont bornées dans le temps
  (`withFrameNanos` de `ui/LedTickSlot.kt`, fin de rafale puis
  repos), pas une boucle au repos ; elles restent une surface à
  surveiller, pas la source mesurée au repos strict.
- « Coupe-circuit = pansement » : partielle et assumée. C'est la
  stratégie du mainteneur (rendre un bug caché inoffensif ou
  traçable sans imposer de nouveaux tests), pas une correction de
  cause racine ; la mesure 1.11.57 a montré sa limite (enveloppe
  seule), corrigée en 1.11.58 ci-dessous.
- Vrai trou trouvé par cette relecture : le pulse large à texte
  défilant fluide (vsync légitime, taille constante) pouvait être
  compté comme boucle et geler la coque à la largeur du pulse.
  Corrigé en 1.11.57 : pulse exclu du comptage, début/fin de pulse
  dégèlent.

## Pistes externes, deuxième série (vérifiées dans le code)

1. `drawBehind` racine `onIslandDraw` ~60 Hz : **écartée comme
   source**. `ui/IslandOverlayView.kt` (ligne 580 en 1.11.58) :
   le bloc ne lit aucun état et ne dessine rien ; il incrémente un
   compteur diagnostic si activé
   (`util/BatteryDiagnostics.kt` : `onIslandDraw()`). Un
   `drawBehind` ne s'auto-invalide pas : il suit le redessin de la
   racine, il le compte, il ne le crée pas. Diagnostic coupé, il
   reste un booléen lu par redessin.
2. Animatable/transition orpheline dans la hiérarchie racine, au-
   dessus du pulse et de la couche : **écartée par les compteurs**.
   Les ancêtres racine (voile/anti-marquage, sink, alpha externe,
   contenu replié) exécutent 22 à 113 fois sur la session et
   s'arrêtent pendant le gel ; aucune écriture d'état à 60/s
   (minutes 2-8 : 0 à 90/min), recompositions 11. Un Animatable
   orphelin qui écrirait à chaque vsync laisserait des écritures
   au même rythme. Limite honnête : cela écarte un écrivain
   d'état, pas une invalidation de dessin/layout sans écriture
   dans le contenu, qui reste le mécanisme non nommé.
3. `LocalCardShown` défaut `true` (`ui/PrewarmedCard.kt:39`),
   `pulseScrollOnce` hériterait `true` : **partielle en théorie,
   écartée comme cause mesurée**. L'unique usage de
   `PrewarmedCard` (`ui/IslandCardHost.kt:527`) fournit
   explicitement `LocalCardShown provides cardLive` (ligne 538) :
   la carte préchauffée a le gate fermé. `pulseScrollOnce`
   (`ui/PulseScrollOnce.kt:58`) est hors carte développée, sur la
   pilule repliée visible : hériter « montré » y est voulu, le
   défilement est une passe bornée (tween, puis repos), composé
   seulement pendant un pulse — rapport 1.11.57 : 1 démarrage,
   10 s actives, 0 en cours ; et le pulse est exclu du comptage
   du coupe-circuit depuis 1.11.57. Nuance gardée : le défaut
   `true` fait hériter « montré » à tout futur usage hors
   provider ; les surfaces repliées visibles en dépendent
   aujourd'hui (visualiseur, LED, phases en escalier), donc pas
   de changement de défaut sans provider explicite à la racine.

## Durcissement livré en 1.11.58

- Gel étendu à l'intérieur : contenu replié composé directement
  sans pile animée (ni taille layout lisant la largeur, ni masque
  caméra, ni face stabilisée/échange, ni boîtes glyphe/valeur à
  lecture pulse), gate ambiant fermé sur le contenu seul
  (données et rotation des widgets au-dessus continuent),
  préchauffage de carte et sink ancêtre coupés pendant le gel,
  gestes inchangés, même glyphe/valeur/géométrie.
- Éligibilité resserrée pour ne rien figer de visible : jamais
  pendant un pulse, la musique en lecture (visualiseur ~18
  images/s), un minuteur/chrono/enregistrement/appel, le plein
  écran, la pilule masquée ou un sink en cours.
- Limites pendant un gel (≤ 120 s, reprise automatique ou au
  premier événement réel) : ombre et clip absents, animations
  ambiantes du contenu en pause ; hors gel, visible inchangé,
  textes défilants fluides.

## Logs ajoutés (autorisés par le mainteneur)

- Trace de gel : contexte figé champ par champ (carte développée,
  notifications comptées avec empreinte des clés, sélection,
  île-widget, paysage, empreinte des réglages, dernière touche,
  écran, lanceur, pulse, plein écran, pilule masquée, mode actif,
  lecture média), signature, dessins de l'île, CPU processus, top
  couches et top écrivains de la fenêtre de déclenchement.
- Trace de dégel : cause exacte, champ de contexte changé valeur
  avant → après, durée du gel, dessins/CPU/couches/écrivains
  pendant tout le gel.
- Rapport diagnostic : gel en cours mesuré en direct.
- Bornes : traces persistées plafonnées (32), mesures seulement
  diagnostic activé, coût nul diagnostic coupé, aucun titre ni
  texte de notification dans les traces, aucun réseau.

## Ce qui reste à prouver

- Que le gel étendu fait chuter dessins/s et CPU pendant le gel :
  la trace de dégel le dira sans nouveau test imposé (usage
  normal, rapport seulement si le mainteneur en envoie un).
- Le mécanisme d'invalidation sans écriture dans le contenu
  reste non nommé ; si la boucle survit au gel étendu, les
  couches nommées pendant le gel désigneront le sous-arbre.
- Aucune déclaration « réglé » avant une mesure longue basse du
  mainteneur en configuration réelle.


## Suite 1.11.58 → 1.11.59 (mesure du mainteneur)

- Rapport 1.11.58 : écran allumé 4 min 10, CPU 67,2 % d'un cœur,
  île principale 59,4 dessins/s, gels répétés à 57-64 dessins/s
  de coque, dégels par contexte changé (champ nommé) ou
  expiration 120 s, écritures d'état 0,3/s au déclenchement.
- Pendant le gel étendu : dessins île 59,3-60,1/s, CPU processus
  63,4-71,3 % d'un cœur, top couches = « Surface coque
  (dessin) » seule à ~60/s ; coque principale, boîtes
  glyphe/valeur et anti-marquage à 0,0-0,1/s. Les traces
  anciennes persistées (avant 14 h 23) sont distinguées : elles
  n'ont ni contexte figé ni mesures pendant le gel.
- Lecture : le gel étendu a bien arrêté l'intérieur compté, mais
  un sous-arbre non compté invalide encore la fenêtre à ~60/s,
  la surface de coque suivant chaque redessin. Candidat nommé par
  les mesures antérieures : le pulse composé sans dessiner
  tenait seul la boucle en 1.11.54 et restait composé pendant le
  gel (visible dérivé seulement, `ui/PulseOverCard.kt`).
- Durcissement 1.11.59 : pendant un gel, pulse, Face ID,
  île-widget fermée, bulle de glissement, poignée fenêtre
  flottante et carillon/moments/météo ne sont plus composés ;
  compagnons visibles (secondaire, tertiaire, pastilles, coin,
  fond de fusion), contenu statique et gestes inchangés ; tout
  événement réel dégèle par le contexte. Hors gel, visible
  intact, visualiseur ~18 images/s, textes fluides.
- Cause précise toujours non nommée ; si la boucle survit, la
  trace de dégel (dessins/CPU/couches pendant le gel) désignera
  le sous-arbre restant. Aucune déclaration « réglé » avant une
  mesure longue basse du mainteneur, aucun nouveau test imposé.


## Dossier Mistral 1.11.58, verdicts vérifiés code + rapport

- « Gel efficace sauf Surface coque (dessin) ~60/s pendant le
  gel, CPU 63-68 % » : **prouvée** par les traces de dégel
  1.11.58 (dessins île 59,3-60,1/s, CPU processus 63,4-71,3 %,
  surface seule à ~60/s, autres couches comptées à 0,0-0,1/s).
- « Branche gelée `IslandPillSurface` en retour anticipé
  offset/size/`islandShellSurface` drawBehind sans
  graphicsLayer » : **prouvée** dans le code
  (`ui/IslandPillSurface.kt`, branche `frozen`) ; la surface
  suit chaque redessin de la fenêtre, elle ne prouve pas à elle
  seule la source.
- « Coupable : animation Compose non stabilisée demandant le
  vsync, test ressort non exécuté » : **partielle**. Compatible
  avec l'invalidation sans écriture mesurée, mais aucun ressort
  ni Animatable non stabilisé nommé dans la branche gelée, et
  les écritures restent ~0,3/s au déclenchement ; candidat
  mesuré antérieur : pulse composé sans dessiner tenant seul la
  boucle en 1.11.54, encore composé pendant le gel 1.11.58,
  retiré pendant le gel en 1.11.59.
- « Ancêtres de la branche gelée à instrumenter » : **déjà
  instrumentés** (racine fenêtre, anti-marquage/voile, sink,
  alpha externe) et à 0,0-0,1/s pendant le gel 1.11.58 ; le
  rapport nettoyé 1.11.59 garde chiffres, causes de dégel,
  couches pendant le gel et verdicts, sans anciennes traces ni
  doublons.

## Suite 1.11.59 → 1.11.60 (mesure du mainteneur, rapport mixte)

- Rapport 1.11.59 : écran allumé 1 min 23, CPU écran allumé
  62,3 % d'un cœur, île principale ~57 dessins/s ; écran éteint
  2 min 28, CPU 0,2 % d'un cœur. Écran éteint toujours propre,
  écran allumé toujours pas réglé.
- Trois gels à comparer : (a) 24,3 s, notifications 3, mode
  Notification : dessins île 59,6/s, CPU 61,4 %, seule
  « Surface coque (dessin) » à 59,6/s, autres couches ~0,
  écritures 0,8/s. (b) 154,1 s, notifications 3 → 0, mode
  Notification → Empty au dégel : 1,9 dessin/s, CPU 2,2 %.
  (c) gel en cours 22,9 s, notifications 0, mode Empty :
  58,2 dessins/s, CPU 50,0 %, surface seule à 58,3/s.
- Différence gel « efficace » / inefficace, nommée : ce n'est ni
  les notifications ni le mode. (a) et (b) partagent le même
  contexte de départ (3 notifications, carte fermée) et (c)
  boucle aussi à 0 notification en mode Empty. Le gel (b)
  incluait l'essentiel des 2 min 28 d'écran éteint de la
  session : ses taux étaient divisés par le temps mural total,
  écran éteint compris, d'où 1,9/s et 2,2 % trompeurs. Écran
  allumé, aucun gel mesuré n'a fait chuter la boucle ; la
  surface de coque dessinée sans couche suivait chaque
  redessin de la fenêtre, toutes les autres couches comptées
  à ~0 et les écritures d'état à 0,8-6,6/s.
- Durcissement 1.11.60 : coque gelée et contenu statique
  derrière une couche graphique constante unique (alpha 1,
  aucune lecture d'état, ni ombre ni clip, comptée
  « Gel statique coque+contenu ») pour isoler le dessin
  statique des invalidations venues d'ailleurs dans la fenêtre
  (compagnons, ancêtres) ; gate ambiant fermé pendant le gel
  sur les compagnons visibles (secondaire, tertiaire, coin,
  fond de fusion, doublon bulle d'origine), qui restent
  dessinés à la même place ; pastilles empilées non composées
  pendant un gel (visibles seulement carte développée, hors
  gel). Gestes et tactile inchangés, hors gel visible intact,
  visualiseur ~18 images/s, textes défilants fluides.
- Logs : les traces de gel/dégel rapportent dessins, couches,
  écritures et CPU aux secondes écran allumé de la fenêtre
  (CPU ventilé écran allumé), nomment écran allumé/éteint
  pendant le gel, top couches élargi à 8, et le rapport
  nettoyé conserve le contexte court du gel (notifications,
  mode actif, écran, carte développée). Si la boucle survit,
  la trace nommera si la couche de gel réexécute, si la surface
  suit encore, et dans quel contexte.
- Cause précise toujours non nommée ; aucune déclaration
  « réglé » avant une mesure longue basse du mainteneur en
  configuration réelle, aucun nouveau test imposé.


## Piste snapshotFlow / graphicsLayer (vérifiée, 1.11.61)

Affirmations transmises : (a) la couche graphique constante de
la 1.11.60 n'isolerait pas le `drawBehind` enfant, surface à
~58/s pendant le gel ; (b) pics d'écritures ~345/s (Float
~266/s) au déclenchement du gel ; (c) les `snapshotFlow` en
`LaunchedEffect(Unit)` de `ui/OverlayEffects.kt` (lignes 38 et
119 en 1.11.60) lisant `expandProgress`, `secondaryAlpha` et
`merge.anim` maintiendraient le `MonotonicFrameClock` à 60 Hz ;
(d) les gater pendant le gel corrigerait.

Verdicts, code et rapports existants à l'appui :

- (a) **Écartée telle quelle, partielle sur un point.** Le
  ~58/s cité est la mesure 1.11.59 (gel en cours 22,9 s, mode
  Empty, surface 58,3/s), donc **avant** la couche constante
  livrée en 1.11.60 (`ui/IslandPillSurface.kt`, branche gelée :
  `graphicsLayer { alpha = 1f }` puis `islandShellSurface`,
  `drawBehind` dans `ui/IslandShellModifiers.kt`). Aucun rapport
  1.11.60 n'existe encore : rien ne prouve que la couche a
  échoué. En sémantique Compose, une couche graphique isole
  justement le dessin enregistré des invalidations extérieures
  à la couche ; elle n'isole pas d'une invalidation née
  **dans** la couche (contenu statique enfant). La trace de
  dégel nommera le cas : « Gel statique coque+contenu » et
  « Surface coque » tous deux à ~60/s = source dans la couche ;
  couche à ~0 et surface à ~60/s = couche non créée/optimisée ;
  les deux à ~0 et dessins île à ~60/s = source ailleurs dans
  la fenêtre.
- (b) **Partielle : pics réels, cause soutenue écartée.** Le
  rapport 1.11.59 montre 337 écritures/s à t+1 s et 350/s à
  t+2 s (démarrage/transitions), une fenêtre de déclenchement à
  257,5/s (Float 213,9/s), mais **0 écriture/s à t+4 s avec
  60 dessins/s**, et pendant les gels 0,8/s puis 6,6/s. Un pic
  de transition ne tient pas une boucle de plusieurs dizaines
  de secondes sans écriture. Les chiffres 345/266 ne figurent
  pas tels quels dans le rapport ; l'ordre de grandeur des pics
  transitoires, oui.
- (c) **Existence prouvée, mécanisme écarté.** Les deux
  collecteurs existent et restaient actifs pendant le gel
  (`BubbleOriginEffects`, `SecondaryApartEffect`, appelés dans
  `ui/IslandOverlayView.kt`). Mais un `snapshotFlow` observe les
  snapshots : il ne demande aucune frame et n'entretient pas le
  `MonotonicFrameClock` ; seuls un écrivain à 60/s ou une
  animation en cours le font, et les écritures pendant le gel
  sont mesurées rares. De plus `expandProgress` lu est quantifié
  à 0,001 (`ui/IslandShownStates.kt`), `secondaryAlpha` est un
  tween fini de 260 ms quantifié (`ui/IslandSecondary.kt`), la
  fusion un tween fini, et le second collecteur n'émet qu'un
  booléen distinct. Un troisième lecteur de `merge.anim`
  (haptique de fusion, `ui/IslandHapticEffects.kt`) existe aussi.
- (d) **Non prouvée, durcissement discriminant livré en
  1.11.61.** Les deux collecteurs nommés sont suspendus pendant
  un gel au repos strict et réémettent la valeur courante au
  dégel (`snapshotFlow` émet sa valeur initiale) : fusion,
  origine de bulle et expansion inchangées, visible intact. Le
  collecteur haptique n'est pas gaté (tick de fusion conservé).
  Les émissions des trois collecteurs sont comptées en
  diagnostic et nommées dans chaque trace de gel/dégel
  (« émissions snapshotFlow : origine bulle …, secondaire à
  part …, fusion haptique … », taux par seconde écran allumé) :
  si la boucle survit avec des émissions ~0, la piste est
  écartée par la mesure ; si le gel devient efficace, elle
  devient candidate sérieuse. Aucun nouveau test demandé au
  mainteneur, aucune déclaration « réglé » avant mesure longue
  basse en configuration réelle.

## Suite 1.11.61 → 1.11.62 (mesure du mainteneur, branche coque)

Affirmations transmises : pendant un gel, `islandDraws`
(drawBehind racine, `ui/IslandOverlayView.kt`) à ~0/s mais
« Surface coque » (drawBehind `islandShellSurface`,
`ui/IslandShellModifiers.kt`) à 56,5/s ; un `graphicsLayer`
parent constant n'isolerait pas le `drawBehind` enfant, donc
le correctif 1.11.60 serait structurellement impossible ;
solutions proposées : fond dans le `graphicsLayer` gelé, ne
pas composer la surface pendant le gel, ou cause racine de
l'invalidation de branche.

Verdicts, code et mesure à l'appui :

- Mesure racine ~0/s, surface 56,5/s pendant le gel :
  **prouvée** (rapport 1.11.61) et décisive : l'invalidation
  est locale à la branche coque, ce n'est pas un redessin de
  fenêtre entière suivant un vsync global. Les ancêtres et
  compagnons comptés restent à ~0, les écritures d'état
  rares : aucun écrivain à 60/s nommé, mécanisme précis
  toujours non nommé.
- « Un graphicsLayer parent n'isole pas le drawBehind
  enfant, 1.11.60 structurellement impossible » :
  **partielle, mécanisme corrigé**. Un vrai `graphicsLayer`
  isole bien le dessin enregistré de ses enfants des
  invalidations extérieures à la couche. Le défaut réel de
  la 1.11.60 : la couche gelée ne posait que `alpha = 1f`,
  soit les propriétés par défaut, cas où Compose peut
  élider la couche (aucun RenderNode garanti) ; le
  `drawBehind` enfant suivait alors chaque invalidation de
  la branche, exactement la mesure 56,5/s. Pas une
  impossibilité structurelle : une couche non forcée.
- « Fond dans le graphicsLayer gelé » : **appliquée sous sa
  forme correcte**. Une couleur de fond n'est pas une
  propriété de `GraphicsLayerScope` ; l'équivalent exact est
  le fond dessiné (`islandShellSurface`, même forme, même
  alpha figée) enregistré une fois dans une couche forcée.
  Livré en 1.11.62 (`ui/IslandPillSurface.kt`, branche
  gelée) : `compositingStrategy = Offscreen` (couche créée
  à coup sûr) + clip à la forme figée de la coque, instance
  stable pendant tout le gel (une forme neuve par exécution
  réinvaliderait, voir `ShellShapeCache`), aucune lecture
  d'état dans la couche. Le clip est celui d'hors gel,
  absent pendant le gel depuis 1.11.56 : visible au plus
  proche de l'hors-gel, ombre toujours absente pendant le
  gel (acceptée), contenu statique et gestes inchangés,
  hors gel intact, visualiseur ~18 images/s et textes
  défilants fluides inchangés, zéro réseau, aucune
  permission.
- « Ne pas composer la surface pendant le gel » :
  **écartée telle quelle, dégradante**. La surface est le
  fond visible de la pilule ; la retirer laisserait le
  contenu flotter sur fond transparent jusqu'à 120 s. La
  non-composition reste appliquée là où elle est correcte :
  sous-arbres invisibles au repos déjà retirés pendant le
  gel en 1.11.58/59/60 (pulse, Face ID, préchauffage,
  pastilles, etc.). Le contenu visible statique, lui, est
  maintenant enregistré dans la couche forcée : équivalent
  non dégradant.
- Cause racine de l'invalidation de branche : **toujours
  non nommée, candidats de branche vérifiés**. Dans la
  branche gelée, aucune lecture d'état en dessin/layout :
  offset/taille constants, fond à valeurs figées, contenu
  statique sans pile animée (`static = true`, gate ambiant
  fermé), doublon bulle d'origine non composé carte fermée
  (`BubbleOrigin.blends` exige la carte développée),
  `PillEnterSlide` borné (effet sur changement de clé,
  ressort fini, snap à 0), rotation des widgets au repos à
  l'échelle des secondes (voulue, visible). Si la surface
  reste à ~60/s malgré la couche forcée, l'invalidation
  naît dans la couche (contenu) ; si couche et surface
  tombent à ~0 pendant le gel, l'isolation est prouvée et
  la boucle devient inoffensive pendant les gels. Les
  compteurs existants (« Gel statique coque+contenu »,
  « Surface coque », dessins île, CPU) dans la trace de
  dégel discriminent les deux cas ; aucun log ajouté.
- Aucune déclaration « réglé » avant une mesure longue
  basse du mainteneur en configuration réelle ; BUG-020 et
  BUG-083 restent ouverts.

## Suite 1.11.62 → 1.11.63 (cinq animations candidates)

Affirmation transmise : cinq animations oscilleraient pendant
un gel et entretiendraient la boucle — `mediaShellOpacity`,
`pillContentAlpha`, `edgeShellAlpha`, `edgePresence`,
`shellOuterAlpha`. Vérifiée sceptiquement dans le code, pas
crue : verdict par candidate, puis instrumentation pour
trancher par la mesure. Un seul test autorisé par le
mainteneur : diagnostic activé, 5 min écran allumé au repos,
configuration habituelle, sans toucher l'île, rapport
Markdown.

Audit (fichier/ligne, version 1.11.63) :

- `mediaShellOpacity` (`ui/OverlayShellState.kt:141`) :
  `animateFloatAsState`, cible opacité média (carte musique
  développée) ou opacité de disposition, tween fini 200 ms
  (snap en sortie de pilule paysage). Au repos carte fermée,
  cible constante sauf émission de réglages : aucune
  oscillation autonome possible, il faudrait une cible qui
  bascule (développé/mode/réglages). Lue par la surface de
  coque via un état dérivé quantifié 0,001
  (`ui/IslandPillSurface.kt`, alpha de surface) et, pendant
  un gel, remplacée par l'alpha figée : un micro-reste ne
  redessine ni hors gel ni pendant gel. **Non testée** comme
  oscillation de valeur ; écartée comme lecture de dessin
  pendant gel.
- `pillContentAlpha` (`ui/OverlayShellState.kt:183`) :
  `animateFloatAsState` 0/1 selon île-widget affichée carte
  fermée, snap vers 0, tween 120 ms vers 1. Oscillation
  seulement si `widgetIslandShown` bascule. C'était la seule
  des cinq lue **brute** par sa couche `graphicsLayer` hors
  gel ; pendant un gel, le nœud est retiré du contenu replié
  et les couches carillon/moments/météo ne sont pas
  composées. **Non testée** comme oscillation ; durcie en
  1.11.63 (voir ci-dessous).
- `edgeShellAlpha` (`ui/OverlayShellState.kt:198`) :
  `animateFloatAsState` 0/1, snap presque toujours (tween
  120 ms seulement bord actif sans surface de coque).
  Un snap ne peut pas osciller seul : il faudrait la cible
  qui bascule. Consommée uniquement dans `shellOuterAlpha`,
  déjà quantifiée. **Non testée** comme oscillation ;
  écartée comme mécanisme autonome.
- `edgePresence` (`ui/OverlayEdgePillState.kt:256`) :
  `Animatable` ressort, relancé seulement quand la
  disposition de bord bascule (`LaunchedEffect(edgeLayoutOn,
  edgeStyle)`), snap dans les cas de masquage. Un ressort
  fini se stabilise ; oscillation soutenue seulement si la
  disposition bascule sans cesse. Lue via `exitAlpha` dans
  `shellOuterAlpha` quantifiée et via le mouvement de bord
  (quantifié px, nul au repos éligible au gel, qui exige
  disposition de bord inactive). **Non testée** comme
  oscillation ; écartée comme lecture de dessin pendant gel.
- `shellOuterAlpha` (`ui/IslandOverlayView.kt:680`) : état
  dérivé déjà quantifié 0,001 (repos exact 0/1) de
  `edgeShellAlpha × exitAlpha(edgePresence)` ; nœud de
  couche retiré pendant un gel depuis 1.11.56. Elle ne peut
  changer que si ses entrées changent au-delà du quantum.
  **Non testée** comme oscillation ; écartée comme source
  autonome et comme lecture pendant gel.

Point commun prouvé dans le code : **aucune des cinq n'est
lue en dessin pendant un gel** (nœuds retirés, alpha de
surface figée, mouvement de bord nul). Elles ne peuvent donc
pas expliquer à elles seules la surface de coque à 56,5/s
pendant gel mesurée en 1.11.61 ; elles ne peuvent entretenir
que la boucle **hors gel**, si leur cible bascule sans cesse
(tween/ressort relancé = horloge d'animation entretenue,
invalidations entre gels et après expiration du gel).

Instrumentation 1.11.63 (diagnostic seulement pour les
compteurs) : compteurs nommés par candidate dans le rapport
Markdown — dernière valeur, min/max, changements exacts,
taux par seconde écran allumé, part pendant gel / hors gel,
8 exemples horodatés bornés — et taux par candidate dans
chaque trace de gel/dégel. Sondes `snapshotFlow` permanentes
(même patron que 1.11.61 : observation sans demande de frame,
réveil seulement sur changement réel ; permanents pour ne pas
rater l'activation du diagnostic, qui ne recompose pas
forcément l'île au repos) ; hors diagnostic, seule la
dernière valeur est retenue. Limite dite dans le rapport :
`snapshotFlow` peut fusionner des changements dans une même
frame, le taux est une borne basse ; un taux élevé pendant
gel nomme une oscillation, pas un dessin de coque. Lecture :
~60 changements/s soutenus au repos = oscillation prouvée ;
0 ou rare = écartée dans cette mesure ; jamais observée =
non testée. Aucun verdict automatique dans le rapport,
chiffres bruts seulement.

Durcissement prouvé dans le code, sans dégrader le visible :
`pillContentAlpha`, seule lecture brute de couche hors gel,
est quantifiée 0,001 en état dérivé (repos exact 0/1, même
patron que `shellOuterAlpha`) ; fondu 120 ms inchangé au
visible (pas par frame très supérieur au quantum), contenu
statique de gel, gestes, visualiseur ~18 images/s et textes
défilants inchangés. Les quatre autres étaient déjà
quantifiées ou figées en aval : aucun durcissement ajouté,
pour garder la mesure discriminante. Zéro réseau, aucune
permission nouvelle.

BUG-020 (consommation batterie élevée) et BUG-083 (batterie
toujours pas réglée) restent ouverts, jamais « corrigé »
avant mesure longue basse du mainteneur en configuration
réelle.

Première CI 1.11.63 en échec de compilation (type de la sonde
`edgePresence` : `Animatable` n'est pas un `State` dans cette
version de Compose), corrigée sans changement de comportement ;
deuxième CI en échec sur `processDebugNavigationResources`
(ressources navigation, aucun rapport avec ce changement, la
première CI avait passé cette tâche), relance par ce commit.

## Suite 1.11.63 → 1.11.64 (sondes A-J, buffer corrélé)

Mesure transmise : pendant les gels, surface coque
(`drawBehind` `islandShellSurface`) ~60/s, racine dessins île
0/s, couche gel statique ~0, émissions snapshotFlow 0,
animations candidates 0 changement pendant gel. Protocole
unique autorisé, inchangé : diagnostic activé, 5 min écran
allumé au repos, configuration habituelle, sans toucher
l'île, rapport Markdown. Aucun test supplémentaire.

Audit sceptique de la branche gelée
(`ui/IslandPillSurface.kt`, `ui/IslandShellModifiers.kt`) :

- A offset / B taille / E radius / F topRoundness / H alpha :
  **écartés comme source autonome, prouvé dans le code**.
  Tous lisent des primitifs de `FrozenShell`, construit une
  fois au déclenchement et jamais muté
  (`util/ShellGovernor.kt`) ; aucune lecture d'état en
  layout/dessin, donc aucune auto-invalidation possible.
  E/F/H appels au rythme de D seront une conséquence du
  `drawBehind`, pas une cause ; seuls des changements de
  valeur compteraient (nouveau gel ou bug de figeage).
- C couche gel statique ~0 : **interprétation corrigée**. Le
  bloc `graphicsLayer` pose les propriétés ; un enfant
  invalidé réenregistre son dessin dans la couche sans
  réexécuter le bloc. C ~0 ne prouve donc ni « RenderNode
  caché » ni « RenderNode non caché » : D ~60/s avec C ~0
  est exactement la signature d'une invalidation née dans la
  couche (contenu enfant ou modificateur de dessin), pas
  d'une couche élidée (l'élision a été traitée en 1.11.62
  par Offscreen + clip).
- G couleur `pillBackgroundColor` : recalculée à chaque
  construction du layout depuis les réglages ; un changement
  pendant gel impliquerait une émission de réglages sans
  dégel par le contexte. Comptée.
- I côté `edgeSide`/`flat()` : **seul lecteur d'état
  possible en dessin de la branche**. `flat()` lit la
  progression d'ouverture (`ui/OverlayShellState.kt`) ;
  côté non nul seulement en disposition de bord à caméra
  plate, alors que l'éligibilité au gel exige la disposition
  de bord inactive. Si I est non nul pendant un gel, c'est
  un suspect nommé ; sinon écarté par la mesure.
- J recompositions `islandPillSurface` : paramètres
  instables (layout, ui, wiring), fonction non sautable, J
  suit l'appelant. J au rythme de D = remonter l'appelant.
- Vrai écart trouvé : la forme de clip gelée était recréée
  à chaque recomposition malgré le commentaire « instance
  stable » (égalité de valeur, instance neuve). Durci en
  1.11.64 : `remember` sur les primitifs figés, visible
  identique.

Instrumentation 1.11.64 (diagnostic seulement) :

- Sondes A-J nommées dans le rapport Markdown : appels,
  changements de valeur exacts, taux par seconde écran
  allumé, pendant gel / hors gel, dernière valeur et
  min/max, 8 exemples de changements bornés ; taux A-J
  pendant chaque gel dans les traces de gel/dégel.
- Buffer d'événements horodatés corrélés à D : chaque D
  gelée classée par l'amont le plus proche dans les 50 ms
  (J, G, A, B, C, I, écriture d'état pendant gel,
  transition de gel, ou aucun), parts en % dans le rapport
  et dans les traces de dégel ; anneau borné de séquences
  amont → D horodatées (amonts fréquents échantillonnés 8
  puis 1/64) ; auteurs des recompositions, changements et
  écritures par pile échantillonnée bornée (noms obfusqués
  en release, décodables via le mapping R8 du run CI).
- Tableau de lecture dans le rapport : A/B changements =
  valeurs figées qui bougent ; C ~0 neutre (voir ci-dessus) ;
  E/F/H au rythme de D sans changement = conséquence ; G
  changements = couleur ; I non nul/flat = côté suspect ;
  J au rythme de D = recomposition, remonter l'appelant ;
  D seul à ~60/s, A-C et E-J ~0, corrélation « aucun amont »
  majoritaire = invalidation du contenu enfant de la couche
  ou raison système.
- Trace système préparée pour ce seul cas : diagnostic
  activé, sections atrace « Ocelys surface coque gelée » et
  « Ocelys couche gelée » émises (aucun réseau, aucune
  permission). Impossibilité honnête : l'app ne peut pas
  démarrer une capture Perfetto/Systrace seule sans shell ni
  privilège ; la capture courte (10 s, catégories
  gfx/view/sched) se ferait depuis un ordinateur
  (`adb shell perfetto`) ou Android Studio, hors protocole
  unique, seulement si l'interprétation est « D seule ».
  Aucune permission ne sera demandée pour cela.

BUG-020 (consommation batterie élevée) et BUG-083 (batterie
toujours pas réglée) restent ouverts, jamais « corrigé »
avant mesure longue basse du mainteneur en configuration
réelle.

## 1.11.65 — auto-invalidation par identité d'objet (cause code)

Chaîne vérifiée dans le code 1.11.64, fichier par fichier :

- `ui/IslandLayoutState.kt` : `rememberIslandLayout` construisait
  un `IslandLayout` neuf à chaque réexécution, sans `remember` ni
  égalité structurelle (classe ordinaire, égalité d'identité).
- `ui/IslandOverlayView.kt` : `rememberUpdatedState(layout)`
  écrit pendant la composition ; l'appelant relit `layoutState`
  en composition, `rememberEdgeSurface`
  (`ui/OverlayEdgePillState.kt`) aussi, ainsi que les effets
  non redémarrables (`ui/OverlayEffects.kt`). Identité neuve à
  chaque fois = invalidation de tous ces lecteurs, qui
  recomposent et recréent un layout : boucle auto-entretenue au
  rythme des frames, écritures « appliquées » basses puisque
  l'écriture a lieu pendant la composition. Cohérent avec les
  mesures : surface coque ~60/s pendant gel, racine ~0/s,
  recompositions J au rythme de D, snapshotFlow et animations
  candidates à 0.
- Même défaut, prouvé de la même façon : `IslandActions` et
  `IslandViewState` recréés à chaque recomposition et écrits par
  `rememberUpdatedState` dans `rememberIslandWiring`
  (`ui/IslandActions.kt`), lus en composition par l'appelant et
  des enfants non redémarrables.
- `ui/OverlayShellState.kt` (`shellLayoutNow`), bord
  (`edgeLayoutNow`), `IslandPillSurface` (`layoutNow`),
  haptique et sélecteur : lecteurs du même layout, réveillés par
  la même écriture ; corrigés par la stabilisation amont, sans
  changement local.
- `IslandPillSurface.rememberShellInputs` : objets/lambdas
  réinjectés (secondaire, rondeur, opacité...) recalculent des
  états dérivés quantifiés ; résultat égal = aucune invalidation
  de couche. Coût de recalcul seulement quand l'appelant
  recompose, pas un moteur de boucle : non modifié.

Correctif 1.11.65, structurel, visible intact :

- Instance `IslandLayout` mémorisée sur toutes ses entrées
  structurelles ; sous-objets stabilisés (états affichés, alpha
  surface unique, états de pulse, fondu de pulse, pulse sur
  carte), lambdas d'origine mémorisées sur leurs captures,
  `PulsePeakPlacement`/`PulseCamera` en classes de données.
  Les valeurs animées restent derrière des états d'identité
  stable, lus au dessin : animations inchangées, visualiseur
  ~18 img/s et textes fluides préservés. `layoutState` ne
  s'écrit plus que sur changement structurel réel.
- `IslandViewState` et `MediaExpansion` en classes de données :
  écriture seulement si un champ change. Actions des gestes :
  détenteur simple mis à jour après composition appliquée
  (lues à l'événement seulement, jamais pour dessiner).
- Sonde diagnostic seulement : compositions île appliquées et
  changements d'identité du layout, dans le rapport et dans le
  delta de fenêtre du coupe-circuit, taux par seconde écran
  allumé. Lecture : au repos écran allumé, les deux doivent
  tomber à ~0/s ; si D reste à ~60/s avec ces compteurs à 0, la
  boucle restante est ailleurs (enfant de couche ou système).

BUG-020 (consommation batterie élevée) et BUG-083 (batterie
toujours pas réglée) restent ouverts : cause code nommée et
corrigée, jamais « corrigé » avant mesure longue basse du
mainteneur en configuration réelle.

## Mesure de confirmation 1.11.65 (2026-12-24)

Rapport du mainteneur, session 29 min 36 s, usage réel avec
notifications et activité, pas un repos pur :

- Écran allumé 19 min 17 s : CPU **2,3 % d'un cœur**
  (contre 50 à 75 % avant le correctif).
- Écran éteint 10 min 18 s : CPU **0,1 % d'un cœur**.
- Île principale : **0,8 dessin/s** sur l'union allumée
  (contre ~57 à 60/s).
- « Surface coque (dessin) » : **147 exécutions au total**,
  0,13/s écran allumé (contre ~56 à 60/s pendant les gels).
- Recompositions `islandPillSurface` : 57 hors gel,
  0,05/s ; aucun gel du coupe-circuit déclenché dans la
  fenêtre (traces anciennes exclues).
- Animations candidates : 0 changement, sauf
  `pillContentAlpha` 22 changements ponctuels hors gel.
- Aucune boucle soutenue dans la trace ; les pics brefs
  coïncident avec notifications et activité.

Conclusion : la cause par auto-invalidation d'identité
d'objet, prouvée dans le code et corrigée en 1.11.65, est
confirmée sur appareil par cette mesure longue basse en
configuration réelle. BUG-020 (consommation batterie
élevée) et BUG-083 (batterie toujours pas réglée) peuvent
être clos sur cette mesure ; le coupe-circuit et les sondes
diagnostic restent en place, à coût nul diagnostic coupé,
comme garde et trace si une boucle réapparaissait.
