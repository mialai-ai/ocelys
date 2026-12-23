# Batterie — méthode, mesures, état honnête

Attention : Code généré par IA

État au 2026-12-23 : **le problème batterie écran allumé n'est pas
déclaré réglé.** Écran éteint, la quiescence est mesurée propre
(~0,1-0,2 % d'un cœur). Écran allumé, une boucle de dessin de
l'île au repos a été réduite mais pas prouvée éteinte en usage
long : dernière mesure avant durcissement 1.11.56, 41 % d'un cœur
et ~35 dessins/s en 1.11.55. La 1.11.56 (plafond/coupe-circuit et
traces persistées, ci-dessous) est livrée à tester ; seul un usage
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
