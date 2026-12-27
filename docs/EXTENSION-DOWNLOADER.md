# Extension Ocelys Downloader — côté Ocelys

Attention : Code généré par IA

Principe non négociable : Ocelys garde **zéro permission réseau**.
L'application séparée Ocelys Downloader (dépôt
https://github.com/mialai-ai/ocelys-downloader, package
`dev.miai.ocelys.downloader`) est la seule à avoir le réseau, et
uniquement pour télécharger, sur appui explicite, des
modèles OCR vérifiés par empreinte SHA-256, puis les transmettre
en local à Ocelys. L'extension ne reçoit jamais texte, capture ni
image de l'utilisateur ; les moteurs tournent localement dans
Ocelys, sur action explicite.

## Bridge local

- ContentProvider en lecture seule, opt-in des deux côtés :
  partage local activé par l'utilisateur dans l'extension,
  récupération déclenchée explicitement dans Ocelys.
- Vérification package + certificat des deux côtés. Côté Ocelys,
  le certificat stable de l'extension est épinglé dans le code
  (`OcrModels.kt`) ; une ancienne version debug de l'extension est
  refusée avec un message lisible, rien n'est installé.
- Catalogue épinglé côté Ocelys (nom, taille, SHA-256 par modèle
  et par fichier pour les packs multi-fichiers) ; installation
  atomique après vérification ; espace occupé et suppression par
  modèle dans les réglages ; la copie côté extension se supprime
  manuellement après transfert.
- Le protocole détaillé fait foi dans le dépôt de l'extension
  (`docs/BRIDGE.md` là-bas) ; ce fichier ne le duplique pas.

## État au 2026-12-23

- OCR local Tesseract (Apache-2.0) branché depuis la 1.11.0 :
  action catalogue « OCR de l'écran », capture au premier plan sur
  action explicite seulement, désactivé par défaut, résultat en
  mémoire dans un panneau borné sélectionnable/copiable.
- Modèles OCR anglais et français au catalogue ; chaîne complète
  à prouver sur l'appareil.
- Traduction : moteur abandonné côté Ocelys (décision de Miai) ;
  ne pas brancher de modèle de traduction, seul l'OCR reste.
  Le texte copié peut s'ouvrir dans une autre app installée,
  sur appui explicite seulement.
- Budget visé : pack de base ~80 Mo, plafond 100 Mo si possible
  pour l'extension.
- Métadonnées F-Droid préparées des deux côtés, rien déposé.
