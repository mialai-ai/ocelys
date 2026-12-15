# Confidentialité et sécurité

> **Attention : Code généré par IA**

- L'application ne déclare **aucune permission réseau** (`INTERNET` absent du manifeste, vérifié en CI) : elle ne peut techniquement rien envoyer sur Internet.
- Aucune donnée n'est collectée, aucun compte n'est requis, aucune publicité, aucun analytics.
- Le service d'accessibilité, activé par l'utilisateur, est configuré sans lecture du contenu de l'écran (`canRetrieveWindowContent=false`) : seuls les événements nécessaires aux actions globales et à la détection des changements de fenêtre sont reçus.
- L'action « application précédente » est déduite des changements de fenêtre (quelle application passe au premier plan), sans lecture du contenu des écrans ; rien n'est journalisé.
- L'action « raccourci vers un fichier » passe par le sélecteur de fichiers du système : l'utilisateur choisit lui-même le fichier, et l'application ne conserve qu'une permission persistante sur l'URI de ce fichier précis. Aucun accès large au stockage n'est demandé.
- L'accès aux notifications est en opt-in, uniquement pour les modules média et notifications de la Smart Island : il n'est demandé que si l'un de ces modules est activé, les notifications sont filtrées par applications choisies par l'utilisateur (aucune choisie = aucune affichée), et leur contenu (y compris icônes et pochettes affichées dans l'île) reste en mémoire seulement, jamais stocké ni journalisé. Chaque module est désactivable séparément.
- Les réglages sont stockés localement. La sauvegarde est manuelle, uniquement à la demande (aucune sauvegarde automatique) : export et import passent par le sélecteur de fichiers du système, sans permission de stockage large, avec validation du JSON importé, bornage des valeurs et confirmation avant remplacement. Le fichier exporté contient les réglages, y compris les URI des raccourcis vers un fichier ; il ne contient ni contenu de notification ni session média.
- Sauvegarde cloud désactivée (`allowBackup=false`).
- Composants non exportés, hormis l'activité de lancement ; les services sont protégés par les permissions système correspondantes (accessibilité, superposition), de sorte que d'autres applications ne peuvent pas les invoquer.
- Aucune commande shell, aucun root, aucun Shizuku.
