# Sécurité tactile des fenêtres superposées

Attention : Code généré par IA

La sécurité de l'appareil passe avant toute fonctionnalité. Le
2026-12-16, un blocage tactile total a forcé un redémarrage
matériel : la base clonée limitait la région tactile de sa fenêtre
plein écran par un contournement d'API cachée, retiré à la purge ;
sans lui, la fenêtre plein écran et focalisable interceptait tout,
clavier compris.

## Invariants

- Aucune fenêtre overlay plein écran tactile durable. Chaque
  région tactile est bornée à sa surface visible.
- Fenêtres non focalisables hors saisie de texte explicite.
- Dessin et tactile découplés quand la fenêtre de dessin doit être
  plus large que la surface visible : fenêtre de dessin non
  tactile, relais tactile borné à la pilule, commençant sous le
  bord haut pour que le volet de notifications descende à gauche,
  au centre et à droite, au repos, en pulse et déployée. Même
  découplage pour le panneau de défilement : le panneau reçoit le
  premier toucher et garde le flux, le rail/curseur hors panneau est
  dessiné dans une fenêtre plein écran non tactile pendant le seul
  glissement, retirée au relâchement ou à l'annulation.
- Surfaces temporaires : fermeture automatique (menus d'éléments
  ~20 s, panneaux ~90 s), retrait si le service s'arrête ou plante.
- Géométrie comme un seul invariant : contenu mesuré, bornes de
  fenêtre, clip et position au repos ; offsets relatifs au centre
  de l'écran pour que la bulle secondaire ne déplace jamais la
  pilule principale ; retour exact au centre après pulse ou
  animation interrompue.
- Un geste = un déclenchement : basculer widgets/notifications ne
  doit pas aussi ouvrir la notification dessous ; glisser un
  contrôle dans la carte (barre de progression musique) déplace ce
  contrôle, pas la carte suivante.
- Zones de gestes contre l'app dessous : boutons de coin et barres
  de défilement de l'application au premier plan doivent rester
  atteignables (coin haut exclu réglable, panneau de défilement,
  action « désactiver les gestes 10 s »).

## Raccourci d'urgence

Séquence **Volume haut → bas, répété trois fois** (six appuis),
fenêtre généreuse de 15 s, sans rapidité : coupe tous les
overlays, vibration, état persistant, réactivation manuelle
depuis l'app. Trois itérations demandées par Miai le 2026-12-27
après des urgences par erreur ; l'ancienne séquence en deux
itérations était confirmée fonctionnelle sur l'appareil de test
le 2026-12-17, la nouvelle reste à tester. Le maintien
Volume haut + bas est abandonné : il ouvre le menu d'accessibilité
système. Diagnostic des touches dans Démonstrations, onglet
Urgence.

## Reprise d'état

Chaque chemin de démontage/retour (urgence, écran éteint/allumé,
récents, installation par-dessus, réglages, démos, capture,
clavier, verrouillage, économiseur de batterie natif,
réactivation de l'accessibilité) doit restaurer toutes les
surfaces attendues — ou aucune sous arrêt d'urgence. Ne jamais
faire confiance à un cache d'état de fenêtres retirées hors du
chemin normal : vérifier ce qui existe réellement et reconstruire
ce qui manque. Le statut affiché vient de l'état vivant, jamais
des interrupteurs enregistrés : après un crash, ne jamais afficher
« Actif » si rien n'a repris.

## Compose dans une fenêtre superposée

Les propriétaires de cycle de vie / ViewModel / saved-state se
posent sur la **racine** de la fenêtre, pas sur un enfant Compose :
le recomposeur de fenêtre les cherche à la racine (crash du
2026-12-21 à l'attachement de la fenêtre de suivi des gestes,
corrigé avec garde CI). Aucun appel de contexte (`getSystemService`)
dans un initialiseur de champ de service : l'état se lit dans
`onCreate`/`start()` (crash du 2026-12-20).
