# Confidentialité et sécurité

> **Attention : Code généré par IA**

- L'application ne déclare **aucune permission réseau** (`INTERNET` absent du manifeste, vérifié en CI) : elle ne peut techniquement rien envoyer sur Internet.
- Aucune donnée n'est collectée, aucun compte n'est requis, aucune publicité, aucun analytics.
- Le service d'accessibilité, quand il sera activé par l'utilisateur, sera configuré sans lecture du contenu de l'écran (`canRetrieveWindowContent=false`) : seuls les événements nécessaires aux actions globales sont reçus.
- L'accès aux notifications, quand il sera activé, servira uniquement à alimenter la Smart Island ; le contenu reste en mémoire et n'est jamais stocké ni journalisé.
- Les profils sont stockés localement ; l'export/import passe par le sélecteur de fichiers du système, avec validation stricte du JSON importé.
- Sauvegarde cloud désactivée (`allowBackup=false`).
- Composants non exportés, hormis l'activité de lancement ; services protégés par les permissions système.
- Aucune commande shell, aucun root, aucun Shizuku.
