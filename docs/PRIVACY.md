# Confidentialité et sécurité

> **Attention : Code généré par IA**

- L'application ne déclare **aucune permission réseau** (`INTERNET` absent du manifeste, vérifié en CI) : elle ne peut techniquement rien envoyer sur Internet.
- Aucune donnée n'est collectée, aucun compte n'est requis, aucune publicité, aucun analytics.
- Le service d'accessibilité, activé par l'utilisateur, est configuré sans lecture du contenu de l'écran (`canRetrieveWindowContent=false`) : seuls les événements nécessaires aux actions globales et à la détection des changements de fenêtre sont reçus.
- L'action « application précédente » est déduite des changements de fenêtre (quelle application passe au premier plan), sans lecture du contenu des écrans ; rien n'est journalisé.
- L'action « raccourci vers un fichier » passe par le sélecteur de fichiers du système : l'utilisateur choisit lui-même le fichier, et l'application ne conserve qu'une permission persistante sur l'URI de ce fichier précis. Aucun accès large au stockage n'est demandé.
- L'accès aux notifications n'est pas utilisé dans la version actuelle. Il est prévu, en opt-in, uniquement pour les modules média et notifications de la future Smart Island : il ne sera demandé que si l'un de ces modules est activé, les notifications seront filtrées par applications choisies par l'utilisateur, et leur contenu restera en mémoire seulement, jamais stocké ni journalisé. Chaque module pourra être désactivé séparément.
- Les réglages et profils sont stockés localement ; l'export/import passe par le sélecteur de fichiers du système, avec validation stricte du JSON importé.
- Sauvegarde cloud désactivée (`allowBackup=false`).
- Composants non exportés, hormis l'activité de lancement ; les services sont protégés par les permissions système correspondantes (accessibilité, superposition), de sorte que d'autres applications ne peuvent pas les invoquer.
- Aucune commande shell, aucun root, aucun Shizuku.
