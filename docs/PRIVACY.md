# Confidentialité et sécurité

> **Attention : Code généré par IA**

- L'application ne déclare **aucune permission réseau** (`INTERNET` absent du manifeste, vérifié en CI) : elle ne peut techniquement rien envoyer sur Internet.
- Aucune donnée n'est collectée, aucun compte n'est requis, aucune publicité, aucun analytics.
- Le service d'accessibilité, activé par l'utilisateur, est configuré sans lecture du contenu de l'écran (`canRetrieveWindowContent=false`) : seuls les événements nécessaires aux actions globales et à la détection des changements de fenêtre sont reçus.
- L'action « application précédente » est déduite des changements de fenêtre (quelle application passe au premier plan), sans lecture du contenu des écrans ; rien n'est journalisé.
- L'action « raccourci vers un fichier » passe par le sélecteur de fichiers du système : l'utilisateur choisit lui-même le fichier, et l'application ne conserve qu'une permission persistante sur l'URI de ce fichier précis. Aucun accès large au stockage n'est demandé.
- L'accès aux notifications est en opt-in, uniquement pour les modules média et notifications de la Smart Island : il n'est demandé que si l'un de ces modules est activé, les notifications sont filtrées par applications choisies par l'utilisateur (aucune choisie = aucune affichée), et leur contenu (y compris icônes et pochettes affichées dans l'île) reste en mémoire seulement, jamais stocké ni journalisé. Chaque module est désactivable séparément.
- Le widget agenda (0.6.0) ne lit le calendrier que si la permission `READ_CALENDAR` a été accordée en opt-in dans les réglages ; les événements du jour sont lus localement à l'ouverture du panneau, jamais stockés ni journalisés. Tâches, notes, textes enregistrés et historique du presse-papiers (opt-in, effaçable, 30 textes maximum) restent locaux ; l'historique n'est alimenté qu'à l'ouverture du panneau presse-papiers, Android limitant la lecture en arrière-plan.
- La vitesse réseau de l'île est calculée localement via `TrafficStats` (compteurs système), échantillonnée toutes les 2 secondes quand le module est activé ; aucune permission `INTERNET` ni `ACCESS_NETWORK_STATE`. `ACCESS_WIFI_STATE` (permission normale) ne sert qu'à détecter l'activation/désactivation du Wi-Fi pour l'événement système.
- Les réponses rapides et actions de notifications de l'île utilisent les actions fournies par les applications émettrices (`RemoteInput`/`PendingIntent`) ; le texte de réponse n'est jamais stocké.
- Les réglages sont stockés localement. La sauvegarde est manuelle, uniquement à la demande (aucune sauvegarde automatique) : export et import passent par le sélecteur de fichiers du système, sans permission de stockage large, avec validation du JSON importé, bornage des valeurs et confirmation avant remplacement. Le fichier exporté contient les réglages, y compris les URI des raccourcis vers un fichier ; il contient aussi les tâches, notes et textes enregistrés des widgets ; il ne contient ni contenu de notification, ni session média, ni événement d'agenda.
- Sauvegarde cloud désactivée (`allowBackup=false`).
- Composants non exportés, hormis l'activité de lancement ; les services sont protégés par les permissions système correspondantes (accessibilité, superposition), de sorte que d'autres applications ne peuvent pas les invoquer.
- Aucune commande shell, aucun root, aucun Shizuku.
