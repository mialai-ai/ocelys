# Guide de structure du projet Ocelys

## Vue d'ensemble

**Ocelys** est une application Android (clone de Dynamic Island / Smart Island) qui affiche une "île" flottante en overlay avec notifications, gestes et actions. Package : `com.agupta07505.smartisland` (applicationId : `dev.miai.orbittouch`).

---

## Architecture en 3 couches

### 1. Couche service/overlay (fenêtres Android)
- **`service/OverlayComposeView.kt`** — Vue Compose hôte de l'overlay
- **`service/SmartIslandOverlayService.kt`** — Service Android qui gère les fenêtres overlay
- **`ui/OverlayIsland.kt`** — Racine de l'île (compose `OverlayIsland`)

### 2. Couche UI principale
- **`ui/IslandOverlayView.kt`** — Vue overlay principale (884 lignes) — **POINT CRITIQUE**
- **`ui/IslandPillSurface.kt`** — Surface de la coque (pilule) — **POINT CRITIQUE**
- **`ui/IslandShellModifiers.kt`** — Modifiers de dessin de la coque (`islandShellSurface` = drawBehind)
- **`ui/IslandCollapsedContent.kt`** — Contenu replié (glyphe/valeur des notifications)
- **`ui/OverlayShellState.kt`** — État de la coque (`ShellEdge`, `rememberShellEdge`)

### 3. Couche modèle/données
- **`model/ShellFrameGovernor.kt`** — Logique pure du coupe-circuit (governor)
- **`util/ShellGovernor.kt`** — singleton governor (état `frozen`)
- **`util/BatteryDiagnostics.kt`** — système de diagnostic batterie (164 Ko !)
- **`model/ShellLayerQuantize.kt`** — quantification des entrées de couche

---

## Le problème BUG-020 en un schéma

```
Fenêtre île (invalidation à 60 Hz, cause non identifiée)
  └── IslandOverlayView (Box racine)
        ├── drawBehind { onIslandDraw() }  ← "dessins île" : 0,0/s pendant gel
        └── ... (autres composants)
              └── islandPillSurface (COMPOSABLE)
                    └── CODE GELÉ (return early) :
                          .offset(frozen.*)     ← figé
                          .size(frozen.*)       ← figé
                          .graphicsLayer { alpha=1f }  ← FrozenShell : 0,0/s (RenderNode caché)
                          └── islandShellSurface()     ← drawBehind
                                └── onLayerFrame(ShellSurface)  ← "Surface coque" : 56,5/s ❌
```

**La contradiction clé** : "dessins île" (racine) à 0,0/s mais "Surface coque" à 56,5/s pendant le MÊME gel → l'invalidation vient d'une **branche spécifique**, pas de la fenêtre complète.

---

## Instances problématiques (fichiers à surveiller)

| Fichier | Rôle | Problème |
|---------|------|----------|
| `ui/IslandPillSurface.kt:109-145` | Code gelé (return early) | Seule branche restante pendant gel ; `islandShellSurface` y est à 56,5/s |
| `ui/IslandShellModifiers.kt:198` | `islandShellSurface()` | drawBehind SANS graphicsLayer → non isolé par le parent |
| `util/ShellGovernor.kt` | singleton `frozen` | `mutableStateOf` lu par les lambdas du code gelé |
| `ui/IslandOverlayView.kt:689` | appel de `islandPillSurface` | Passe de NOUVELLES lambdas à chaque recomposition (`{ mediaShellOpacity.value }`, `governorEligible = { ... }`) |
| `ui/OverlayShellState.kt:53` | `rememberShellEdge` | `edgeShellSide` peut être non-null → `side.flat()` lambda dans le drawBehind |

---

## Flux du gel (coupe-circuit)

1. `applyShellLayer()` (graphicsLayer "Coque principale") appelle `ShellGovernor.onShellFrame()`
2. Si >38 dessins/s pendant 3s à entrées constantes → `frozen = FrozenShell(...)`
3. `islandPillSurface` détecte `frozen != null` → return early avec branche statique
4. Pendant le gel : seules `.offset().size().graphicsLayer(FrozenShell).islandShellSurface()` restent
5. "Surface coque (dessin)" continue à ~57/s → **le gel ne fonctionne pas pour ce nœud**

---

## Points d'attention pour investigation future

1. **`IslandOverlayView.kt:689`** — les lambdas passées à `islandPillSurface` sont recréées à chaque recomposition de l'appelant. Si l'appelant se recompose, `islandPillSurface` se recompose et recrée les lambdas du code gelé (`{ frozen.radiusDp.dp }` etc.), invalidant le drawBehind.

2. **`BatteryDiagnostics.kt`** — comprendre pourquoi `onIslandDraw()` (racine) est à 0,0/s alors que `onLayerFrame(ShellSurface)` est à 56,5/s pendant le même gel.

3. **`IslandOverlayView.kt:334`** — `governorContextKey` et `LaunchedEffect` qui appelle `ShellGovernor.bind()` : si ce key change pendant le gel, `bind()` pourrait dégeler en boucle.

---

*Guide créé le 2026-12-23 — Ocelys 1.11.61*