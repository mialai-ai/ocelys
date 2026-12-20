# Règles du projet Ocelys

Attention : Code généré par IA

Ce fichier est l'unique endroit du dépôt où vivent les règles de
travail du projet. Le README et la documentation utilisateur restent
neutres ; les notes de version et de pré-release s'adressent aux
utilisateurs et ne contiennent pas ces règles.

## Code

- Dans tout le code, toujours faire attention à la fluidité, à la
  sécurité et à la batterie. Vérifié avant chaque livraison.
- Tout doit rester fonctionnel sur l'appareil de test avant la
  modernité des dépendances ; en cas de doute, ne pas fusionner.
- Aucune permission réseau dans Ocelys, aucune dépendance
  propriétaire, aucune autorisation nouvelle sans arbitrage
  explicite.
- Toute fonctionnalité est optionnelle et désactivable séparément,
  désactivée par défaut quand c'est cohérent, jamais imposée.
- Interface simple, jolie, personnalisable et arrondie ; icônes
  vectorielles plutôt qu'emojis ; noir complet OLED sans dégradé
  en option ; panneaux discrets, stylés, très arrondis et animés,
  sans pavé d'explication en haut.
- Nouvelles chaînes en français uniquement.
- Mention sobre « Attention : Code généré par IA » ; projet
  indépendant et non affilié, crédits open source visibles.
- Sauvegarde et restauration manuelles uniquement, format actuel
  seulement, rien d'automatique.
- Batterie : tout stopper écran éteint, mode toujours afficher
  compris, redémarrage très rapide au déverrouillage ; écoute
  d'événements rares seulement avec code court ensuite ; aucun
  récepteur en continu, fenêtres immobiles quasi gratuites,
  widgets au repos seulement quand affichés ; ne pas dégrader une
  petite animation simple pour un gain négligeable.

## Livraison

- À chaque mise à jour, copier l'APK release signé des Actions
  dans une release GitHub en pré-release, sauf contre-indication.
  Asset unique, certificat revérifié, jamais d'écrasement d'une
  pré-release existante.
- Annonce de livraison : lien de la pré-release en texte brut
  copiable. Ne pas redonner le lien d'ajout Obtainium à chaque
  livraison, seulement sur demande ou pour un nouveau dépôt.
- Notes de pré-release et de version : contenu utilisateur
  uniquement, aucune règle interne.
- Vérifier signature et installation par-dessus avant d'annoncer ;
  un correctif est « livré, à tester » tant que le test sur
  l'appareil ne l'a pas confirmé.
- F-Droid : métadonnées préparées, aucune demande déposée sans
  feu vert explicite ; Obtainium reste le canal principal.
- Clé de signature : jamais régénérée en silence, sauvegarde
  chiffrée hors GitHub, voir `docs/SIGNATURE.md`.
