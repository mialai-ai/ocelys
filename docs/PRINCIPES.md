# Principes permanents d'Ocelys

Attention : Code généré par IA

Règle permanente de Miai, formulée le 2026-12-18 : « dans tout ce
que tu code, fait toujours attention à la fluidité, la sécurité, et
la batterie ». Elle s'applique à tout nouveau code et à tout chemin
touché, et se vérifie avant chaque livraison.

## Fluidité

- Aucun blocage du fil principal : lectures et parcours bornés,
  listes plafonnées, dictionnaires et caches analysés une seule
  fois, paresseusement.
- Animations sur ressort cohérentes, animations réduites du
  système respectées, aucun redessin permanent au repos.
- Géométrie dessinée, bornes de fenêtre, clip et position au repos
  vérifiés comme un seul invariant, contenus longs et courts,
  ouverture automatique activée ou non, animations interrompues
  comprises : aucun décalage résiduel.

## Sécurité

- Aucune permission réseau, aucune dépendance propriétaire, aucune
  autorisation nouvelle sans arbitrage explicite de Miai.
- Aucune fenêtre tactile plein écran durable ; surfaces temporaires
  bornées à leur surface visible, fermeture automatique, retrait
  si le service s'arrête ; raccourci d'urgence physique
  Volume haut, bas, haut, bas toujours prioritaire.
- Données sensibles : champs mot de passe jamais lus, lectures
  d'écran en mémoire seulement et effacées à la fermeture, rien
  d'exporté sans choix explicite, aucun envoi vers une autre
  application sans appui explicite et avertissement préalable.

## Batterie

- Quiescence complète écran éteint : fenêtres retirées, moniteurs
  arrêtés, service de premier plan arrêté, aucun événement
  d'accessibilité demandé, aucun capteur, aucun polling.
- Écran allumé : événements bornés, timers conditionnels armés
  seulement quand la carte ou la fonctionnalité concernée existe,
  aucune animation infinie au repos.
- Toute fonctionnalité est optionnelle et désactivable séparément,
  désactivée par défaut quand c'est cohérent.

## Traduction d'écran : enquête moteurs (2026-12-18)

Contrainte de Miai : app légère, aucun réseau, aucune autorisation
nouvelle. Aucun moteur neuronal local léger et honnête n'existe
sous ces contraintes :

- ML Kit Translate : propriétaire, modèles téléchargés (réseau).
- Bergamot / Firefox Translations (MPL-2.0) : moteur natif et
  modèles de plusieurs dizaines de Mo par paire de langues.
- Argos Translate / OpenNMT : modèles d'environ 100 Mo.
- TranslationManager Android 14+ : absent d'Android 13, dépend du
  constructeur.
- Apertium (GPL, règles) : paquets de données et intégration
  lourde pour une qualité limitée.

Variante livrée en 1.4.0, nommée honnêtement dans l'app :
traduction assistée locale par dictionnaire embarqué
anglais-français (mots et expressions courantes, vocabulaire
d'interface), couverture affichée, mots inconnus inchangés, plus
l'ouverture du texte dans une app de traduction déjà installée
sur appui explicite seulement.
