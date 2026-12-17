/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Écran secret des fonctionnalités à venir, en check-lists.
 * Accès discret : 7 appuis sur le numéro de version dans À propos,
 * comme les options développeur Android. Appui long : copie du numéro.
 * BUG-014 : items triés par priorité, cases cochables par Miai
 * (état local persistant, sans aucun effet fonctionnel) pour
 * indiquer ses choix par capture d'écran.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class RoadmapState(val label: String) {
    Done("Fait"), Upcoming("À venir"), Discarded("Écarté")
}

data class RoadmapItem(
    val number: Int,
    val category: String,
    val title: String,
    val state: RoadmapState
)

/** Liste d'idées du 2026-12-16, états à jour au 2026-12-18 (1.3.0). */
val SECRET_ROADMAP: List<RoadmapItem> = listOf(
    RoadmapItem(1, "A. Réintégrer ou finir l'existant", "Boutons et barres flottants comme types d'éléments, avec menus radial/grille/liste et sous-menus", RoadmapState.Done),
    RoadmapItem(2, "A. Réintégrer ou finir l'existant", "Menu en arc et dock escamotable comme types d'éléments, plusieurs exemplaires possibles", RoadmapState.Done),
    RoadmapItem(3, "A. Réintégrer ou finir l'existant", "Macros éditables avec délais, réordonnancement, arrêt propre en cours d'exécution et garde-fous", RoadmapState.Done),
    RoadmapItem(4, "A. Réintégrer ou finir l'existant", "Presse-papiers : textes enregistrés, historique local opt-in effaçable, capture limitée au panneau dédié", RoadmapState.Done),
    RoadmapItem(5, "A. Réintégrer ou finir l'existant", "Profils corrigés : priorité explicite, bascule horaire réelle, conditions application/orientation/manuel", RoadmapState.Done),
    RoadmapItem(6, "A. Réintégrer ou finir l'existant", "Panneaux flottants tâches, notes et curseurs volume/luminosité séparés et honnêtement nommés", RoadmapState.Done),
    RoadmapItem(7, "A. Réintégrer ou finir l'existant", "Panneau agenda du jour en opt-in, seulement s'il ne fait pas doublon avec l'île", RoadmapState.Done),
    RoadmapItem(8, "A. Réintégrer ou finir l'existant", "Réintégrer les idées Aura validées si elles manquent à la refonte : pilule divisée, règles contextuelles, accent par application", RoadmapState.Done),
    RoadmapItem(9, "A. Réintégrer ou finir l'existant", "Batterie des écouteurs Bluetooth quand Android l'expose et sélecteur de sortie audio via le panneau système", RoadmapState.Done),
    RoadmapItem(10, "A. Réintégrer ou finir l'existant", "Intensité de torche, anneau de charge qui s'estompe et anti-marquage OLED", RoadmapState.Done),
    RoadmapItem(11, "A. Réintégrer ou finir l'existant", "Tests automatisés d'import JSON et de migration des anciennes sauvegardes", RoadmapState.Upcoming),
    RoadmapItem(12, "A. Réintégrer ou finir l'existant", "Diagnostic clair des autorisations et de l'état des services, spécialement pour MIUI", RoadmapState.Upcoming),
    RoadmapItem(13, "B. Île dynamique", "Minuteurs multiples, chronomètre et mode Pomodoro dans l'île", RoadmapState.Discarded),
    RoadmapItem(14, "B. Île dynamique", "Prochain événement d'agenda et compte à rebours avant son début, en opt-in", RoadmapState.Done),
    RoadmapItem(15, "B. Île dynamique", "Tâche ou note épinglée temporairement dans l'île", RoadmapState.Done),
    RoadmapItem(16, "B. Île dynamique", "Lever et coucher du soleil calculés localement, coordonnées saisies manuellement, sans localisation", RoadmapState.Done),
    RoadmapItem(17, "B. Île dynamique", "Temps de charge restant estimé et seuils d'alerte batterie personnalisés", RoadmapState.Done),
    RoadmapItem(18, "B. Île dynamique", "Torche avancée : intensité, clignotement lent et SOS, toujours désactivable", RoadmapState.Done),
    RoadmapItem(19, "B. Île dynamique", "Média enrichi selon la session : barre de progression manipulable, favori, vitesse de lecture, paroles si fournies", RoadmapState.Done),
    RoadmapItem(20, "B. Île dynamique", "Notifications : résumé par application, report temporaire, actions groupées et digest différé", RoadmapState.Done),
    RoadmapItem(21, "B. Île dynamique", "Appels : durée, muet et haut-parleur quand Android/MIUI le permet", RoadmapState.Done),
    RoadmapItem(22, "B. Île dynamique", "Navigation : flèche et prochaine instruction extraites des notifications compatibles", RoadmapState.Done),
    RoadmapItem(23, "B. Île dynamique", "Plusieurs téléchargements ou progressions suivis en file, avec balayage entre activités", RoadmapState.Done),
    RoadmapItem(24, "B. Île dynamique", "Activités personnalisées locales : objectif, compte à rebours d'événement, rappel épinglé", RoadmapState.Done),
    RoadmapItem(25, "B. Île dynamique", "Widgets de repos supplémentaires : horloge analogique, date, pas, stockage, réseau, prochaine alarme", RoadmapState.Done),
    RoadmapItem(26, "B. Île dynamique", "Interactions par carte : balayages configurables, appui long contextuel, pincement pour déployer", RoadmapState.Done),
    RoadmapItem(27, "B. Île dynamique", "Mode discret public : contenu masqué ou résumé neutre selon application et état verrouillé", RoadmapState.Done),
    RoadmapItem(28, "B. Île dynamique", "File d'activités visible et réordonnable, avec priorité manuelle par type ou application", RoadmapState.Done),
    RoadmapItem(29, "C. Gestes", "Double tap sur les zones de bord et sur les boutons, avec délai réglable", RoadmapState.Done),
    RoadmapItem(30, "C. Gestes", "Applications exclues pour les gestes, plus masquage quand le clavier ou un jeu plein écran est actif", RoadmapState.Upcoming),
    RoadmapItem(31, "C. Gestes", "Nombre de segments par bord réglable et coins dédiés distincts des bords", RoadmapState.Upcoming),
    RoadmapItem(32, "C. Gestes", "Géométrie séparée portrait/paysage et mode miroir main gauche/main droite", RoadmapState.Upcoming),
    RoadmapItem(33, "C. Gestes", "Gestes composés : aller-retour, crochet, maintien puis glisser, glisser puis maintien", RoadmapState.Upcoming),
    RoadmapItem(34, "C. Gestes", "Gestes à deux doigts uniquement sur les surfaces Ocelys : île, bouton, poignée d'arc", RoadmapState.Upcoming),
    RoadmapItem(35, "C. Gestes", "Sensibilité à la vitesse et à l'accélération, zones mortes et seuils par direction", RoadmapState.Upcoming),
    RoadmapItem(36, "C. Gestes", "Retour visuel au choix : traînée, halo, étiquette de l'action, progression du seuil", RoadmapState.Upcoming),
    RoadmapItem(37, "C. Gestes", "Motifs haptiques distincts par geste ou par action", RoadmapState.Upcoming),
    RoadmapItem(38, "C. Gestes", "Même geste avec action différente selon l'application ou le profil actif", RoadmapState.Upcoming),
    RoadmapItem(39, "C. Gestes", "Mode entraînement et calibration assistée avec exemples guidés", RoadmapState.Upcoming),
    RoadmapItem(40, "C. Gestes", "Désactivation temporaire des gestes : minuteur, jusqu'au déverrouillage ou jusqu'à quitter une application", RoadmapState.Upcoming),
    RoadmapItem(41, "C. Gestes", "Geste panique pour masquer immédiatement tous les éléments flottants", RoadmapState.Upcoming),
    RoadmapItem(42, "C. Gestes", "Mode capture temporaire : un overlay éphémère lit un geste dessiné puis disparaît", RoadmapState.Upcoming),
    RoadmapItem(43, "D. Éléments flottants, arc et dock", "Ancrage magnétique aux bords et grille d'alignement pendant le déplacement", RoadmapState.Done),
    RoadmapItem(44, "D. Éléments flottants, arc et dock", "Duplication d'élément, groupes d'éléments et verrouillage de position", RoadmapState.Upcoming),
    RoadmapItem(45, "D. Éléments flottants, arc et dock", "Icônes personnalisées : image choisie, packs d'icônes locaux, texte ou initiale stylée", RoadmapState.Upcoming),
    RoadmapItem(46, "D. Éléments flottants, arc et dock", "Boutons dynamiques : heure, batterie, média en cours, badge de notifications", RoadmapState.Upcoming),
    RoadmapItem(47, "D. Éléments flottants, arc et dock", "Anneau de progression autour d'un bouton : minuteur, charge, téléchargement", RoadmapState.Upcoming),
    RoadmapItem(48, "D. Éléments flottants, arc et dock", "Menus à plusieurs niveaux, dossiers et recherche dans les grands menus", RoadmapState.Upcoming),
    RoadmapItem(49, "D. Éléments flottants, arc et dock", "Dock avec dossiers, favoris et applications récentes si l'accès d'usage est accordé", RoadmapState.Upcoming),
    RoadmapItem(50, "D. Éléments flottants, arc et dock", "Tiroir d'applications en superposition : recherche, favoris, défilement alphabétique", RoadmapState.Upcoming),
    RoadmapItem(51, "D. Éléments flottants, arc et dock", "Entrées dock supplémentaires : contacts, dossiers, URL, réglages précis, fichiers récents choisis", RoadmapState.Upcoming),
    RoadmapItem(52, "D. Éléments flottants, arc et dock", "Arc à double couche : première couche au glisser, seconde à l'appui long ou au glisser prolongé", RoadmapState.Upcoming),
    RoadmapItem(53, "D. Éléments flottants, arc et dock", "Barres modulaires composées de mini-modules : volume, luminosité, média, batterie, torche", RoadmapState.Upcoming),
    RoadmapItem(54, "D. Éléments flottants, arc et dock", "Éléments temporaires qui apparaissent pour une durée choisie puis se replient", RoadmapState.Upcoming),
    RoadmapItem(55, "D. Éléments flottants, arc et dock", "Position intelligente selon clavier, barre de navigation, encoche et orientation", RoadmapState.Upcoming),
    RoadmapItem(56, "D. Éléments flottants, arc et dock", "Styles de languette : point, pilule, icône, segment lumineux ou invisible", RoadmapState.Upcoming),
    RoadmapItem(57, "D. Éléments flottants, arc et dock", "Édition visuelle commune : déplacer, redimensionner au pincement, aligner, prévisualiser", RoadmapState.Upcoming),
    RoadmapItem(58, "D. Éléments flottants, arc et dock", "Masquage intelligent par contexte : vidéo, jeu, clavier, application choisie, plein écran", RoadmapState.Upcoming),
    RoadmapItem(59, "E. Actions, macros et automatisation", "Caféine : garder l'écran allumé temporairement, avec minuteur et indicateur dans l'île", RoadmapState.Done),
    RoadmapItem(60, "E. Actions, macros et automatisation", "Filtre écran local : assombrissement, confort nocturne et réduction de luminosité sous le minimum système", RoadmapState.Upcoming),
    RoadmapItem(61, "E. Actions, macros et automatisation", "Capture d'une zone dessinée au doigt, annotation simple, copie et partage", RoadmapState.Upcoming),
    RoadmapItem(62, "E. Actions, macros et automatisation", "Enregistrement d'écran via le consentement système, avec contrôles dans l'île", RoadmapState.Upcoming),
    RoadmapItem(63, "E. Actions, macros et automatisation", "Scanner et générateur de QR codes entièrement locaux", RoadmapState.Upcoming),
    RoadmapItem(64, "E. Actions, macros et automatisation", "Raccourcis internes des applications si Android l'autorise sans devenir lanceur par défaut", RoadmapState.Upcoming),
    RoadmapItem(65, "E. Actions, macros et automatisation", "Actions audio étendues : modes de sonnerie, profils Ne pas déranger, micro muet, haut-parleur", RoadmapState.Upcoming),
    RoadmapItem(66, "E. Actions, macros et automatisation", "Rotation verrouillée portrait/paysage, écran partagé et réglages image dans l'image", RoadmapState.Upcoming),
    RoadmapItem(67, "E. Actions, macros et automatisation", "Macros avancées : conditions, boucles bornées, variables, confirmation avant étape sensible", RoadmapState.Upcoming),
    RoadmapItem(68, "E. Actions, macros et automatisation", "Macros de taps et glissers enregistrés via l'accessibilité, avec avertissements renforcés", RoadmapState.Upcoming),
    RoadmapItem(69, "E. Actions, macros et automatisation", "Déclencheurs automatiques : charge, niveau batterie, Bluetooth, casque, horaire, jour de semaine", RoadmapState.Upcoming),
    RoadmapItem(70, "E. Actions, macros et automatisation", "Déclencheurs capteurs : secousse, retournement, proximité/poche, avec garde-fous batterie", RoadmapState.Upcoming),
    RoadmapItem(71, "E. Actions, macros et automatisation", "Profils instantanés complets de réglages et profils temporaires à expiration", RoadmapState.Upcoming),
    RoadmapItem(72, "E. Actions, macros et automatisation", "Mode concentration : blocage temporaire d'applications choisies, pauses et digest de notifications", RoadmapState.Upcoming),
    RoadmapItem(73, "E. Actions, macros et automatisation", "Extraits de texte à variables : date, heure, presse-papiers, modèle de message", RoadmapState.Upcoming),
    RoadmapItem(74, "E. Actions, macros et automatisation", "Intents personnalisés et intégrations locales type Termux/Tasker, seulement avec modèle de sécurité strict", RoadmapState.Upcoming),
    RoadmapItem(75, "E. Actions, macros et automatisation", "Tuiles Ocelys dans les Réglages rapides Android", RoadmapState.Done),
    RoadmapItem(76, "E. Actions, macros et automatisation", "Widgets d'écran d'accueil pour actions, profils, minuteur et torche", RoadmapState.Upcoming),
    RoadmapItem(77, "F. Panneaux et outils locaux", "Calculatrice et convertisseur d'unités hors ligne", RoadmapState.Upcoming),
    RoadmapItem(78, "F. Panneaux et outils locaux", "Panneau minuteur, chronomètre et Pomodoro indépendant de l'île", RoadmapState.Upcoming),
    RoadmapItem(79, "F. Panneaux et outils locaux", "Tâches et notes enrichies : épingles, rappels locaux, listes multiples", RoadmapState.Upcoming),
    RoadmapItem(80, "F. Panneaux et outils locaux", "Agenda semaine et prochain événement en panneau flottant", RoadmapState.Upcoming),
    RoadmapItem(81, "F. Panneaux et outils locaux", "Fichiers récents choisis et dossier Téléchargements via le sélecteur système", RoadmapState.Upcoming),
    RoadmapItem(82, "F. Panneaux et outils locaux", "Batterie détaillée : température, tension, santé estimée et historique local optionnel", RoadmapState.Upcoming),
    RoadmapItem(83, "F. Panneaux et outils locaux", "Tableau de bord local : débit réseau, données, stockage, mémoire, informations appareil", RoadmapState.Upcoming),
    RoadmapItem(84, "F. Panneaux et outils locaux", "Boussole, niveau à bulle, règle à l'écran et lampe réglable", RoadmapState.Upcoming),
    RoadmapItem(85, "F. Panneaux et outils locaux", "Générateurs locaux : mots de passe, QR codes, palettes de couleurs", RoadmapState.Upcoming),
    RoadmapItem(86, "F. Panneaux et outils locaux", "Métronome, respiration guidée, pause des yeux et rappels d'hydratation", RoadmapState.Upcoming),
    RoadmapItem(87, "F. Panneaux et outils locaux", "Compteurs, habitudes et journal rapide entièrement locaux", RoadmapState.Upcoming),
    RoadmapItem(88, "F. Panneaux et outils locaux", "Contacts favoris et appels rapides, permission contacts en opt-in strict", RoadmapState.Upcoming),
    RoadmapItem(89, "F. Panneaux et outils locaux", "Presse-papiers d'images et fichiers, historique opt-in et effacement automatique", RoadmapState.Upcoming),
    RoadmapItem(90, "F. Panneaux et outils locaux", "OCR local sur capture et lecture vocale du texte reconnu, sans service propriétaire", RoadmapState.Upcoming),
    RoadmapItem(91, "G. Personnalisation, réglages et sauvegarde", "Thèmes Ocelys/Pulsar et packs de thèmes importables/exportables", RoadmapState.Upcoming),
    RoadmapItem(92, "G. Personnalisation, réglages et sauvegarde", "Couleurs dynamiques depuis le fond d'écran, l'application active ou l'heure", RoadmapState.Upcoming),
    RoadmapItem(93, "G. Personnalisation, réglages et sauvegarde", "Éditeur d'animations, courbes de ressort, motifs haptiques et sons locaux", RoadmapState.Upcoming),
    RoadmapItem(94, "G. Personnalisation, réglages et sauvegarde", "Réglages favoris, récents et modifiés, avec historique d'annulation", RoadmapState.Upcoming),
    RoadmapItem(95, "G. Personnalisation, réglages et sauvegarde", "Import sélectif par section avec aperçu des différences avant remplacement", RoadmapState.Upcoming),
    RoadmapItem(96, "G. Personnalisation, réglages et sauvegarde", "Sauvegarde chiffrée par mot de passe et exclusion des données sensibles à l'export", RoadmapState.Upcoming),
    RoadmapItem(97, "G. Personnalisation, réglages et sauvegarde", "Transfert de réglages par QR codes successifs ou fichier de préréglage partageable", RoadmapState.Upcoming),
    RoadmapItem(98, "G. Personnalisation, réglages et sauvegarde", "Verrouillage des réglages par biométrie ou code, mode privé avec flou des panneaux", RoadmapState.Upcoming),
    RoadmapItem(99, "G. Personnalisation, réglages et sauvegarde", "Tutoriel interactif et assistant de calibration spécial MIUI", RoadmapState.Upcoming),
    RoadmapItem(100, "G. Personnalisation, réglages et sauvegarde", "Accessibilité renforcée : grandes cibles, contraste, palettes daltonisme, animations réduites, TalkBack", RoadmapState.Upcoming),
    RoadmapItem(101, "G. Personnalisation, réglages et sauvegarde", "Diagnostic performance et batterie, mode éco et niveaux de qualité d'animation", RoadmapState.Upcoming),
    RoadmapItem(102, "G. Personnalisation, réglages et sauvegarde", "Rapport de diagnostic exportable sans données personnelles", RoadmapState.Upcoming),
    RoadmapItem(103, "G. Personnalisation, réglages et sauvegarde", "Traductions complètes, aide intégrée et documentation utilisateur", RoadmapState.Upcoming),
    RoadmapItem(104, "G. Personnalisation, réglages et sauvegarde", "Version release signée, distribution F-Droid/GitHub et durcissement avant v1 publique", RoadmapState.Upcoming),
    RoadmapItem(105, "H. Intégrations de long terme", "Breezy Weather : météo dans l'île ou un panneau, données fournies par l'application tierce", RoadmapState.Done),
    RoadmapItem(106, "H. Intégrations de long terme", "Tasks.org : tâches du jour, ajout rapide et accomplissement depuis Ocelys", RoadmapState.Done),
    RoadmapItem(107, "H. Intégrations de long terme", "Agenda et tâches via DAVx5/OpenTasks ou fournisseurs Android compatibles", RoadmapState.Upcoming),
    RoadmapItem(108, "H. Intégrations de long terme", "Gadgetbridge : état montre/bracelet et batterie si une interface locale propre existe", RoadmapState.Upcoming),
    RoadmapItem(109, "H. Intégrations de long terme", "KDE Connect ou Syncthing : raccourcis et états via intents locaux, sans réseau dans Ocelys", RoadmapState.Upcoming),
    RoadmapItem(110, "H. Intégrations de long terme", "Partage Android vers Ocelys : texte ou image reçu vers note, presse-papiers ou île", RoadmapState.Upcoming),
    RoadmapItem(111, "Écartées", "Compagnon animal et API de cartes personnalisées", RoadmapState.Discarded),
    RoadmapItem(112, "Écartées", "Zones libres et gestes multi-doigts sur tout l'écran", RoadmapState.Discarded),
    RoadmapItem(113, "Écartées", "IA cloud et sauvegarde automatique ou cloud", RoadmapState.Discarded),
    // Idées révolutionnaires retenues le 2026-12-17, livrées en 1.2.0.
    RoadmapItem(114, "I. Idées révolutionnaires (1.2.0)", "Personnalisation par application (essentiel) : exceptions par app, global avec exceptions, panneaux/gestes/éléments par app au premier plan", RoadmapState.Done),
    RoadmapItem(115, "I. Idées révolutionnaires (1.2.0)", "Épingler : la variante texte seul de la 1.2.0 a été retirée en 1.3.0 à la demande de Miai, remplacée par le vrai concept capture d'écran (voir 120)", RoadmapState.Done),
    RoadmapItem(116, "I. Idées révolutionnaires (1.2.0)", "Automatisation visuelle (grand oui) : quand je vois ce bouton, appuie dessus. Règles locales, confirmation du sensible, anti-boucle, journal local jamais exporté, désactivé par défaut", RoadmapState.Done),
    // Chantier 1.3.0, livré le 2026-12-18.
    RoadmapItem(117, "J. Chantier 1.3.0", "Copier n'importe quel texte visible (app légère, sans OCR) : sélection multiple, tout copier, lecture en mémoire effacée à la fermeture, désactivé par défaut", RoadmapState.Done),
    RoadmapItem(118, "J. Chantier 1.3.0", "Mode une main : pavé flottant + curseur, clic sur le nœud sous le curseur (pas de gestes dispatchés, limite dite dans l'app), désactivé par défaut", RoadmapState.Done),
    RoadmapItem(119, "J. Chantier 1.3.0", "Gravité et animations : éléments et épingles tombent, rebondissent, puis se rangent ; secousse opt-in séparée, action démo sans secouer, style global + exceptions, animations réduites du système respectées, désactivé par défaut", RoadmapState.Done),
    RoadmapItem(120, "J. Chantier 1.3.0", "Épingles capture d'écran, le concept de base : capturer le premier plan, choisir une zone, miniature flottante déplaçable. Consentement explicite, capacité déclarée mais dormante, image locale, écrans protégés refusés ou noirs, ancienne variante texte retirée", RoadmapState.Done),
    RoadmapItem(121, "J. Chantier 1.3.0", "Correctifs : Ocelys présent dans les listes d'applications à ouvrir ; glissé long réglable dès 80 ms, défaut plus réactif", RoadmapState.Done)
)

/**
 * Priorité d'affichage (BUG-014), d'après les décisions du 2026-12-16 :
 * P1 = priorités validées (idées 1 à 10, puis 14 à 28) ;
 * P2 = reste réintégration/île/gestes/éléments (11, 12, 29 à 58) ;
 * P3 = actions, macros, panneaux et outils (59 à 90) ;
 * P4 = personnalisation et intégrations long terme (91 à 110) ;
 * P5 = écartées (13, 111 à 113), toujours en dernier.
 */
fun roadmapPriority(item: RoadmapItem): Int = when {
    item.state == RoadmapState.Discarded -> 5
    item.number in 1..10 || item.number in 14..28 || item.number in 114..121 -> 1
    item.number in 11..12 || item.number in 29..58 -> 2
    item.number in 59..90 -> 3
    else -> 4
}

private fun roadmapPriorityLabel(priority: Int): String = when (priority) {
    1 -> "Priorité 1 — validées"
    2 -> "Priorité 2 — île, gestes, éléments"
    3 -> "Priorité 3 — actions et panneaux"
    4 -> "Priorité 4 — personnalisation et long terme"
    else -> "Priorité 5 — écartées"
}

private const val ROADMAP_PREFS = "secret_roadmap"
private const val ROADMAP_CHECKS_KEY = "checked_numbers"

@Composable
fun SecretRoadmapDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(ROADMAP_PREFS, Context.MODE_PRIVATE)
    }
    // Cases cochées par Miai : purement indicatives (capture d'écran),
    // conservées localement entre visites, sans effet sur l'app.
    var checked by remember {
        mutableStateOf(
            prefs.getStringSet(ROADMAP_CHECKS_KEY, emptySet())
                ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        )
    }
    fun toggle(number: Int) {
        checked = if (number in checked) checked - number else checked + number
        prefs.edit()
            .putStringSet(ROADMAP_CHECKS_KEY, checked.map { it.toString() }.toSet())
            .apply()
    }
    var filter by remember { mutableStateOf<RoadmapState?>(null) }
    var onlyChecked by remember { mutableStateOf(false) }
    val sorted = SECRET_ROADMAP.sortedWith(
        compareBy({ roadmapPriority(it) }, { it.category }, { it.number })
    )
    val shown = sorted.filter {
        (filter == null || it.state == filter) && (!onlyChecked || it.number in checked)
    }
    val grouped = shown.groupBy { roadmapPriority(it) }
    val doneCount = SECRET_ROADMAP.count { it.state == RoadmapState.Done }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Fonctionnalités à venir",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "$doneCount faites sur ${SECRET_ROADMAP.size} · ${checked.size} cochée(s) · écran secret",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Triées par priorité. Coche ce que tu veux développer ensuite : " +
                                "ça ne change rien dans l'app, c'est pour tes captures.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter == null && !onlyChecked,
                        onClick = { filter = null; onlyChecked = false },
                        label = { Text("Toutes") }
                    )
                    FilterChip(
                        selected = onlyChecked,
                        onClick = { onlyChecked = !onlyChecked },
                        label = { Text("Cochées (${checked.size})") }
                    )
                    RoadmapState.entries.forEach { state ->
                        FilterChip(
                            selected = filter == state,
                            onClick = { filter = if (filter == state) null else state },
                            label = { Text(state.label) }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    grouped.forEach { (priority, items) ->
                        item(key = "prio-$priority") {
                            Text(
                                roadmapPriorityLabel(priority),
                                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        var lastCategory: String? = null
                        items.forEach { item ->
                            if (item.category != lastCategory) {
                                lastCategory = item.category
                                item(key = "cat-$priority-${item.category}") {
                                    Text(
                                        item.category,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            item(key = item.number) {
                                val isChecked = item.number in checked
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isChecked) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            }
                                        )
                                        .clickable { toggle(item.number) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Case de Miai (choix), distincte de
                                    // l'état fait/à venir/écarté à droite.
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { toggle(item.number) }
                                    )
                                    Text(
                                        text = "P$priority",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.number}. ${item.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isChecked) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = if (item.state == RoadmapState.Discarded) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            textDecoration = if (item.state == RoadmapState.Done) {
                                                TextDecoration.LineThrough
                                            } else null
                                        )
                                    }
                                    Icon(
                                        imageVector = when (item.state) {
                                            RoadmapState.Done -> Icons.Rounded.CheckCircle
                                            RoadmapState.Upcoming -> Icons.Rounded.RadioButtonUnchecked
                                            RoadmapState.Discarded -> Icons.Rounded.Block
                                        },
                                        contentDescription = item.state.label,
                                        tint = when (item.state) {
                                            RoadmapState.Done -> Color(0xFF34D399)
                                            RoadmapState.Upcoming ->
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            RoadmapState.Discarded -> MaterialTheme.colorScheme.error
                                        }
                                    )
                                    Text(
                                        item.state.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
