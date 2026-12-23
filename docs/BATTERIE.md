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
pendant le gel. Mesure 1.11.58 (4 min 10 écran allumé) : toujours
67,2 % d'un cœur et 59,4 dessins/s ; pendant le gel, seule
« Surface coque (dessin) » restait à ~60/s, toutes les autres
couches comptées à 0. La 1.11.59 retire pendant le gel les
sous-arbres invisibles au repos encore composés (pulse, Face ID,
île-widget fermée, poignée, carillon/moments/météo) ; seul un
usage long bas confirmera.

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


## Conclusions pour relecture externe

Verdicts argumentés sur les pistes externes (Mistral), preuves
mesurées, durcissement et logs : dossier
[`batterie/`](batterie/README.md), fichier transmissible
[`batterie/conclusions-mistral-2026-12-23.md`](batterie/conclusions-mistral-2026-12-23.md).

- 2026-12-23, 1.11.59 : mesure 1.11.58, gel étendu encore
  inefficace (67,2 % d'un cœur, 59,4 dessins/s, gels 57-64/s,
  écritures 0,3/s) ; pendant le gel, seule la surface de coque
  (dessin) exécutait ~60/s, les autres couches comptées à 0.
  Le pulse composé sans dessiner, qui tenait seul la boucle en
  1.11.54, restait composé pendant le gel : gel minimal retirant
  pulse, Face ID, île-widget fermée, bulle de glissement,
  poignée et carillon/moments/météo pendant le gel, compagnons
  visibles et gestes inchangés. Cause précise toujours non
  nommée, non déclaré réglé avant usage long bas.
- 2026-12-23, 1.11.60 : mesure 1.11.59 mixte (écran allumé
  1 min 23, CPU 62,3 % d'un cœur, île ~57 dessins/s, écran
  éteint 0,2 %). Gels écran allumé inefficaces en mode
  Notification (3 notifications, 24,3 s, surface 59,6/s, CPU
  61,4 %) comme en mode Empty (0 notification, gel en cours
  22,9 s, surface 58,3/s, CPU 50,0 %) ; le gel « efficace »
  de 154 s (1,9/s, CPU 2,2 %) incluait l'essentiel des
  2 min 28 d'écran éteint dans sa moyenne murale — différence
  nommée : artefact de dénominateur, pas un contexte
  favorable. Durcissement : couche graphique constante unique
  coque gelée + contenu statique (comptée), gate ambiant fermé
  sur les compagnons visibles pendant le gel, pastilles non
  composées pendant un gel, traces rapportées aux secondes
  écran allumé avec contexte court conservé. Cause toujours
  non nommée, non déclaré réglé avant usage long bas.
- 2026-12-23, 1.11.61 : piste externe snapshotFlow/graphicsLayer
  vérifiée sceptiquement (détail dans
  `batterie/conclusions-mistral-2026-12-23.md`). Le ~58/s cité
  date de la 1.11.59, avant la couche constante 1.11.60, dont
  aucune mesure n'existe encore ; les pics d'écritures
  (~337-350/s) sont transitoires (démarrage/transitions), avec
  0 écriture/s à t+4 s pour 60 dessins/s et 0,8-6,6/s pendant
  les gels ; un `snapshotFlow` observe sans demander de frame,
  donc n'entretient pas le vsync. Durcissement discriminant :
  les deux collecteurs permanents de `OverlayEffects.kt`
  suspendus pendant un gel au repos strict (valeur courante
  réémise au dégel, fusion/expansion inchangées), émissions des
  trois collecteurs snapshotFlow comptées et nommées dans les
  traces de gel/dégel du rapport nettoyé. Cause toujours non
  nommée, non déclaré réglé avant usage long bas.
- 2026-12-23, 1.11.62 : mesure 1.11.61, pendant un gel
  drawBehind racine ~0/s mais surface de coque 56,5/s :
  invalidation locale à la branche coque, pas un redessin de
  fenêtre. Verdict détaillé dans
  `batterie/conclusions-mistral-2026-12-23.md` : la couche
  constante 1.11.60 (`alpha = 1` seul, propriétés par
  défaut) ne garantissait aucun RenderNode, Compose pouvant
  élider la couche ; un vrai graphicsLayer isole bien son
  dessin enregistré. Durcissement : couche gelée forcée
  (`compositingStrategy = Offscreen`) + clip à la forme
  figée de la coque (instance stable, clip d'hors gel
  restauré pendant le gel, ombre toujours absente), fond
  inchangé enregistré une fois dans la couche, contenu
  statique et gestes inchangés, hors gel intact.
  Non-composition de la surface écartée (pilule transparente
  = visible dégradé) ; cause racine toujours non nommée,
  compteurs de trace de dégel discriminants, non déclaré
  réglé avant usage long bas.
- 2026-12-23, 1.11.63 : cinq animations candidates transmises
  (mediaShellOpacity, pillContentAlpha, edgeShellAlpha,
  edgePresence, shellOuterAlpha) auditées sceptiquement,
  détail dans `batterie/conclusions-mistral-2026-12-23.md`.
  Aucune n'est lue en dessin pendant un gel (nœuds retirés,
  alpha figée, mouvement de bord nul) ; oscillation possible
  seulement hors gel si leur cible bascule. Compteurs nommés
  par candidate dans le rapport diagnostic (valeur,
  changements, taux écran allumé, gel/hors gel, exemples
  bornés) et dans les traces de gel/dégel, sondes
  snapshotFlow sans demande de frame. Durcissement :
  pillContentAlpha, seule lecture brute de couche hors gel,
  quantifiée 0,001 (fondu inchangé au visible). Verdicts en
  attente du test unique autorisé (diagnostic, 5 min écran
  allumé au repos, sans toucher l'île) ; non déclaré réglé
  avant usage long bas.
- 2026-12-23, 1.11.64 : mesure 1.11.63 transmise (surface
  coque ~60/s pendant gel, racine 0/s, couche gel statique
  ~0, snapshotFlow 0, candidates 0 changement pendant gel),
  sondes A-J de la branche gelée instrumentées (appels,
  changements, taux gel/hors gel, exemples bornés, taux par
  gel dans les traces) plus buffer horodaté corrélant
  chaque D à son amont ≤ 50 ms (J/G/A/B/C/I/écritures/
  transitions) avec auteurs échantillonnés ; détail et
  tableau de lecture dans
  `batterie/conclusions-mistral-2026-12-23.md`. Audit :
  A/B/E/F/H primitifs figés, auto-invalidation impossible ;
  C ~0 neutre (enfant invalidé réenregistre sans réexécuter
  le bloc de couche) ; I seul lecteur d'état possible en
  dessin gelé ; forme de clip gelée recréée à chaque
  recomposition malgré le commentaire, stabilisée par
  remember. Sections atrace préparées si D seule active,
  capture Perfetto impossible depuis l'app sans shell
  (ordinateur/Studio, hors protocole). Même protocole
  unique 5 min, aucun test supplémentaire ; non déclaré
  réglé avant usage long bas.
