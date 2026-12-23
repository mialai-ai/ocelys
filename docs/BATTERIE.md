# Batterie — méthode, mesures, état honnête

Attention : Code généré par IA

État au 2026-12-23 : **le problème batterie écran allumé n'est pas
déclaré réglé.** Écran éteint, la quiescence est mesurée propre
(~0,1-0,2 % d'un cœur). Écran allumé, une boucle de dessin de
l'île au repos a été réduite mais pas prouvée éteinte en usage
long : dernière mesure avant durcissement 1.11.56, 41 % d'un cœur
et ~35 dessins/s en 1.11.55. Mesure 1.11.57 (8 min 18 écran
allumé) : coupe-circuit déclenché mais CPU toujours à 63,6 %
d'un cœur et île à 58,9 dessins/s — le gel coupait l'enveloppe
(coque/ombre/clip ~2 100 exécutions) pendant que l'intérieur
replié continuait à ~60/s (~29 200 exécutions par couche
intérieure), sans écriture d'état ni recomposition au même
rythme. La 1.11.58 étend le gel à l'intérieur et nomme dans les
traces cause de dégel champ par champ, dessins/CPU/couches
pendant le gel ; livrée à tester en usage normal, seul un usage
long bas confirmera.

## Principes (voir aussi `PRINCIPES.md` et `REGLES-PROJET.md`)

- Tout stopper écran éteint, mode toujours afficher compris,
  redémarrage très rapide au déverrouillage.
- Événements rares OK si le code ensuite est court ; rien en
  continu, seulement ponctuel ou intervalle suffisant ; fenêtres
  immobiles quasi gratuites ; widgets au repos seulement affichés ;
  débit seulement île activée et écran allumé.
- Ne pas dégrader le visible pour un gain négligeable : visualiseur
  musique ~18 images/s (un passage à ~9 a été jugé saccadé et
  annulé), textes défilants fluides. Le gros vient de boucles
  d'arrière-plan non vues. Critère : les surfaces permanentes ne
  doivent pas coûter plus que l'app au premier plan.
- Mesurer sur le build release signé (non debuggable), jamais
  juger batterie/fluidité sur un build debug.

## Diagnostic intégré

Options de développement → « Rapport diagnostic batterie » :
désactivé par défaut, état et durée persistés (reprise après
redémarrage du processus), compteurs sauvegardés toutes les
2 minutes, export Markdown (défaut), CSV ou Texte, choix manuel.
Contenu : CPU processus et par fil en % d'un cœur écran
allumé/éteint, dessins de l'île et par couche, coûts CPU par ligne
(total, maximum par exécution, part d'un cœur, attribution
mesuré/estimé/non attribué), cycle de vie des instances (créateur,
début/fin ou âge), coupures de bissection et bissection
automatique en segments, traces du coupe-circuit 1.11.56. La
version lue dans le rapport fait foi : l'appareil peut avoir
plusieurs mises à jour de retard.

## Méthode qui a tranché

- Registre prouvé / écarté / provisoire / non testé ; ne rapporter
  que le delta, jamais répéter une conclusion comme nouvelle.
- Un compteur d'exécutions suit une invalidation, il ne la prouve
  pas : une source doit montrer des entrées changées, écritures ou
  invalidations au même rythme, ou tenir la boucle seule.
- Bissection par coupures : si chaque moitié seule tient la boucle
  mais que la surface entière vide la fait chuter, il y a au moins
  deux chemins ou un état/ancêtre partagé — pas forcément une
  interaction. Une mesure courte basse ne prouve rien si le
  déclencheur n'a pas eu le temps de se produire.
- Comparer à l'amont seulement à version et configuration égales :
  un ancien comparatif (Ocelys 31,32 % contre Smart Island 1,93 %,
  2026-12-20) a été invalidé, la version amont comparée étant bien
  plus ancienne et légère. L'amont 7.9.2 a d'ailleurs une issue
  publique de consommation élevée au repos (~29 %/24 h).

## Résultats datés (synthèse, appareil de test Android 13)

- 2026-12-18 : 84,24 % de l'usage batterie, veille -10 %/2 h avec
  l'app contre -1 % sans. Correctifs quiescence écran éteint et
  découplage tactile livrés à tester (1.3.1/1.3.2).
- 2026-12-20 : 1.8.0, refonte « rien de vivant sans carte ni
  besoin » : carte développée disposée après mesure, événements des
  fenêtres propres ignorés avant IPC, réglages parsés une fois
  partagés, moniteurs armés seulement si la fonction est active,
  `TYPE_WINDOW_CONTENT_CHANGED` retiré de la config accessibilité.
- 2026-12-21 : boucle persistante mesurée (2 661 dessins/min,
  52,5 % d'un cœur avec musique ; 33,2 % sans). Copies invisibles
  et glyphe météo infini corrigés par étapes, sans extinction
  prouvée.
- 2026-12-22, bissection : coupures 1-8 sans chute (68,8-79,1 %,
  ~59 dessins/s) ; coupure 9 « coque entière vide » chute nette
  (9,5 %, 1,2 dessin/s) ; coupure 14 « enveloppe et couche de
  coque » chute courte (5,6 %, 4,4/s). 1.11.47 borne toute la
  classe d'invalidation de l'enveloppe (entrées quantifiées,
  forme ombre/clip en cache) : mesure courte 11,1 %/9,4/s, mais
  **mesure longue réarmée** (47,8 %/58,6/s, puis 69,7 % avec
  musique). La bissection courte était provisoire.
- 2026-12-22/23 : traces d'écritures (aucun écrivain nommé),
  bissection automatique, croisées pulse seul / couche constante
  tenant chacune ~60/s, audit négatif en 1.11.55 (ni animation
  infinie, ressort, minuteur, invalidation directe, ni
  écriture/recomposition à 60/s trouvés), mécanisme non nommé,
  aucun correctif au hasard.
- 2026-12-23, 1.11.56 : durcissement demandé par le mainteneur —
  rendre un bug caché inoffensif ou lui faire laisser des traces
  précises, sans nouveaux tests imposés. Coupe-circuit sur la
  coque repliée au repos strict : au-delà d'un taux de dessins
  anormal soutenu, gel en état statique proche du squelette mesuré
  bas (taille fixe, aucun graphicsLayer coque/ombre/clip, fond
  figé, contenu et gestes inchangés) jusqu'au prochain événement
  réel ou 120 s ; traces bornées persistées relues par le rapport.
  Limite : pendant un gel, ombre et clip sont absents ; le gel ne
  couvre que la coque repliée au repos strict.
- 2026-12-23, 1.11.57 : mesure du mainteneur, gel déclenché mais
  inefficace (63,6 % d'un cœur, 58,9 dessins/s) : l'intérieur
  replié (taille du contenu, masque caméra, face stabilisée,
  alpha d'échange, boîtes glyphe/valeur, surface, sink ancêtre)
  tournait à ~60/s pendant le gel. Bug de trace au passage : la
  base du delta était recapturée au cadre du déclenchement,
  d'où « top couches : aucune ».
- 2026-12-23, 1.11.58 : gel étendu à l'intérieur (contenu direct
  sans pile animée, gate ambiant fermé sur le contenu,
  préchauffage et sink coupés, gestes inchangés), éligibilité
  excluant musique en lecture et modes à compteur visible,
  traces détaillées (contexte figé, dégel champ par champ,
  dessins/CPU/couches/écrivains de la fenêtre et du gel, gel en
  cours dans le rapport), diagnostic seulement pour les mesures,
  coût nul diagnostic coupé. Non déclaré réglé avant usage long
  bas du mainteneur, aucun nouveau test imposé.

## Hypothèses écartées ou corrigées en route

- WakeLock / service de premier plan permanent : infirmés (le
  service de premier plan hérité du clone a été supprimé en 1.5.0).
- « 115 motifs permanents / 40 animations infinies » (diagnostic
  externe) : 75 `while (true)` exacts, 18 animations infinies dans
  8 fichiers, la plupart dormantes sans la fonction concernée.
- Quiescence écran éteint incomplète faute de `isInteractive` :
  infirmée telle quelle ; restes batterie/VoIP/torche corrigés.
- Déconnexions Bluetooth imputées à l'app sur la seule
  coïncidence : non prouvé ; surfaces armées île coupée réduites
  en 1.11.1, verdict en attente.

## Conclusions argumentées pour relecture externe (2026-12-23)

Section destinée à être transmise telle quelle à un relecteur
externe (Mistral) : verdicts sur ses pistes, preuves mesurées,
limites honnêtes. Aucun secret, aucune donnée personnelle ; les
chiffres viennent des rapports diagnostic du mainteneur.

### Preuves mesurées (rapport 1.11.57, 8 min 18 écran allumé)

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

### Pistes externes, première série (vérifiées dans le code)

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

### Pistes externes, deuxième série (vérifiées dans le code)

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

### Durcissement livré en 1.11.58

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

### Logs ajoutés (autorisés par le mainteneur)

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

### Ce qui reste à prouver

- Que le gel étendu fait chuter dessins/s et CPU pendant le gel :
  la trace de dégel le dira sans nouveau test imposé (usage
  normal, rapport seulement si le mainteneur en envoie un).
- Le mécanisme d'invalidation sans écriture dans le contenu
  reste non nommé ; si la boucle survit au gel étendu, les
  couches nommées pendant le gel désigneront le sous-arbre.
- Aucune déclaration « réglé » avant une mesure longue basse du
  mainteneur en configuration réelle.
