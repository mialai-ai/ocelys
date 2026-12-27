# Bugs connus et livrés à tester

Attention : Code généré par IA

État au 2026-12-27 (1.12.0 livrée à tester). Règle : un bug n'est fermé qu'après
verdict sur l'appareil de test ; « livré à tester » n'est pas
« corrigé », et le silence ne vaut pas réussite. Chaque entrée
donne le détail, pas seulement un numéro. Les bugs fondateurs
confirmés fermés : clavier bloqué île développée, et tactile
totalement bloqué avec redémarrage forcé (garde-fous +
raccourci d'urgence confirmés le 2026-12-17).

## Batterie

- Réglée et confirmée sur appareil en 1.11.65 (mesure longue
  basse en configuration réelle). Ne pas rouvrir sans signal
  nouveau. Voir `BATTERIE.md`.

## Livrés à tester en 1.12.0

- Panneau de défilement cliquable, panneau d'enregistrement de
  séquences borné, notification à texte défilant cliquable,
  position de la barre de statistiques, vibrations orphelines
  avec historique diagnostic, OCR de tableaux, pense-bêtes une
  seule fois dans l'historique.
- Options nouvelles désactivées par défaut : zones une par une,
  aperçu discret/éléments/deux doigts, mémo Mes gestes,
  température en gros, anti-marquage hors île, filtre d'écran,
  clics du panneau Applications, onglets de la barre du bas,
  action Site web, tuile enregistrement système.

## Livrés à tester, verdict en attente (familles)

- Île et notifications : pastilles rondes de toutes les
  notifications empilées, compteur et navigation carte par carte ;
  appui court au centre avec une seule notification ; bascule
  widgets au repos / notifications sans double action ; texte long
  défilant en pilule et carte développée ; notifications de
  progression répétées sans redéveloppement en boucle ; appel en
  cours présent pendant tout l'appel ; musique en pause présente
  sauf action « ignorer » ; barre de progression musique
  déplaçable sans changer de notification ; pense-bêtes présents
  à juste importance, survivant au redémarrage.
- Gestes et éléments : reprise complète après urgence, écran
  éteint/allumé, économiseur natif, réactivation de
  l'accessibilité, fermeture depuis les récents ; coin haut exclu
  et panneau de défilement pour les boutons au bord ; pause des
  gestes 10 s ; glissé long temporisé dans toutes les directions ;
  aperçu des gestes de bord et crash d'attachement corrigé.
- Panneaux et réglages : clavier au premier appui ; contrôle de
  l'île déplaçable, position mémorisée, île maintenue ouverte,
  boutons fixes et texte entier ; menus applications fusionnés ;
  sections dépliantes retrouvables par la recherche ; bande de
  statistiques déplaçable au double clic, en colonne, position par
  application, collable au bord.
- Épingles et capture : zone libre dessinée, annotations,
  redimensionnement au pincement et à la poignée, taille
  mémorisée. Concept à prouver à l'usage ; si elles ne servent
  pas, abandonner proprement plutôt qu'un substitut.
- Divers : raccourci dossier selon le gestionnaire de fichiers ;
  écran partagé deux applications (le système peut refuser) ;
  fenêtre flottante (peut ouvrir en plein écran) ; icônes de packs
  type Cuscon ; diagnostic batterie persisté et sauvegardé ;
  déconnexions Bluetooth, suspect non prouvé.

## Limites honnêtes connues

- Aucun test sur appareil côté développement : CI verte et
  signature vérifiée sont les preuves disponibles avant le test du
  mainteneur.
- Raccourcis internes dynamiques des apps : réservés par Android
  au lanceur par défaut ; seuls les raccourcis statiques sont lus.
- F-Droid : Tesseract4Android via JitPack, bloquant probable,
  voir `FDROID.md`.
