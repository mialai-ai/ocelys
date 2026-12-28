/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.view.View
import android.view.WindowManager
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.BatteryDiagnostics
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * BUG-020 : registre processus des fenêtres de l'île, à génération.
 *
 * Avant, `islandView` était un champ d'instance du service et
 * `isSystemConnected` un statique : un déliage/reliaison du service
 * d'accessibilité dans le même processus (SystemServiceRecovery
 * bascule le composant) pouvait créer une nouvelle instance pendant
 * que l'ancienne fenêtre vivait encore, sans que personne ne la
 * retire (onUnbind ne retirait rien) — doublon de fenêtre
 * principale possible, dessins doublés, tactile en double. Non
 * prouvé par la mesure 1.11.35 (9 instances principales retirées,
 * chevauchement inconnu faute d'union), mais possible par le code.
 *
 * Ici, une seule génération vit à la fois dans le processus : une
 * fenêtre principale + un relais tactile. Réclamer une génération
 * retire les fenêtres de l'ancienne (retrait confirmé avant oubli ;
 * échec = orpheline réessayée, jamais perdue). Sécurité tactile :
 * le retrait utilise removeViewImmediate et ne touche jamais aux
 * zones de gestes ; une orpheline non tactile (principale) ou
 * bornée à la pilule (relais) ne peut pas bloquer l'écran, et son
 * réessai a lieu à chaque réclamation/teardown.
 */
object IslandProcessRegistry {

    class Generation(
        val id: Long,
        val owner: Any
    ) {
        @Volatile var main: WeakReference<View>? = null
        @Volatile var relay: WeakReference<View>? = null
    }

    private val current = AtomicReference<Generation?>(null)
    private val nextId = AtomicLong(0L)
    private val windowLock = Any()
    private val duplicateDetections = AtomicLong(0L)
    @Volatile private var lastDuplicateReason: String? = null

    /** Sérialise création/retrait des fenêtres île dans tout le processus. */
    fun <T> withWindowLock(block: () -> T): T = synchronized(windowLock, block)

    fun noteDuplicate(reason: String) {
        val count = duplicateDetections.incrementAndGet()
        lastDuplicateReason = reason
        AppLogRecorder.w(TAG, "duplicate island window detected #$count: $reason")
    }

    fun duplicateDiagnostic(): String =
        "doublons île détectés=${duplicateDetections.get()}" +
            (lastDuplicateReason?.let { ", dernier=$it" } ?: "") +
            ", orphelines=${orphanCount()}"

    /** Fenêtres dont le retrait a échoué : réessayées, bornées. */
    private val orphans = mutableListOf<WeakReference<View>>()
    private const val MAX_ORPHANS = 8
    private const val TAG = "IslandProcessRegistry"

    fun currentGeneration(): Generation? = current.get()

    /**
     * Réclame la génération pour [owner]. Même propriétaire : la
     * génération courante est rendue. Autre propriétaire (nouvelle
     * instance du service, même processus) : les fenêtres de
     * l'ancienne génération sont retirées d'abord, puis la nouvelle
     * génération remplace l'ancienne atomiquement.
     */
    @Synchronized
    fun claim(owner: Any): Generation {
        retryOrphans()
        val existing = current.get()
        if (existing != null && existing.owner === owner) return existing
        if (existing != null) {
            AppLogRecorder.w(
                TAG,
                "new island generation ${nextId.get() + 1} replaces " +
                    "${existing.id} (same process rebind): removing old windows"
            )
            removeConfirmed(existing.relay?.get())
            removeConfirmed(existing.main?.get())
        }
        val generation = Generation(nextId.incrementAndGet(), owner)
        current.set(generation)
        return generation
    }

    /** Enregistre la fenêtre principale de la génération courante. */
    @Synchronized
    fun registerMain(owner: Any, view: View) {
        val generation = claim(owner)
        val previous = generation.main?.get()
        if (previous != null && previous !== view && previous.isAttachedToWindow) {
            // Une principale par génération : l'ancienne part d'abord.
            removeConfirmed(previous)
        }
        generation.main = WeakReference(view)
    }

    /** Enregistre le relais tactile de la génération courante. */
    @Synchronized
    fun registerRelay(owner: Any, view: View) {
        val generation = claim(owner)
        val previous = generation.relay?.get()
        if (previous != null && previous !== view && previous.isAttachedToWindow) {
            removeConfirmed(previous)
        }
        generation.relay = WeakReference(view)
    }

    /** Oublie [view] seulement si son retrait est confirmé. */
    @Synchronized
    fun forgetIfRemoved(view: View): Boolean {
        if (view.isAttachedToWindow) return false
        val generation = current.get() ?: return true
        if (generation.main?.get() === view) generation.main = null
        if (generation.relay?.get() === view) generation.relay = null
        synchronized(orphans) {
            orphans.removeAll { it.get() === view || it.get() == null }
        }
        return true
    }

    /**
     * Retrait confirmé avant oubli : vrai si la fenêtre n'est plus
     * attachée après l'essai. Échec : orpheline bornée, réessayée à
     * la prochaine réclamation/teardown, référence jamais perdue.
     */
    @Synchronized
    fun removeConfirmed(view: View?): Boolean {
        if (view == null) return true
        if (!view.isAttachedToWindow) {
            BatteryDiagnostics.unregisterWindow(view)
            forgetIfRemoved(view)
            return true
        }
        val removed = runCatching {
            val windowManager = view.context
                .getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            windowManager?.removeViewImmediate(view)
            !view.isAttachedToWindow
        }.getOrElse { error ->
            AppLogRecorder.e(TAG, "orphan window removal failed, will retry", error)
            false
        }
        if (removed) {
            BatteryDiagnostics.unregisterWindow(view)
            forgetIfRemoved(view)
        } else {
            synchronized(orphans) {
                if (orphans.none { it.get() === view }) {
                    if (orphans.size >= MAX_ORPHANS) orphans.removeAt(0)
                    orphans += WeakReference(view)
                }
            }
        }
        return removed
    }

    /** Réessaie le retrait des orphelines ; rend le nombre restant. */
    @Synchronized
    fun retryOrphans(): Int {
        val pending = synchronized(orphans) {
            orphans.mapNotNull { it.get() }
        }
        pending.forEach { view ->
            if (!view.isAttachedToWindow) {
                BatteryDiagnostics.unregisterWindow(view)
                forgetIfRemoved(view)
            } else {
                runCatching {
                    val windowManager = view.context
                        .getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    windowManager?.removeViewImmediate(view)
                }.onFailure { error ->
                    AppLogRecorder.e(TAG, "orphan retry failed", error)
                }
                if (!view.isAttachedToWindow) {
                    BatteryDiagnostics.unregisterWindow(view)
                    forgetIfRemoved(view)
                }
            }
        }
        return synchronized(orphans) {
            orphans.removeAll { it.get() == null || it.get()?.isAttachedToWindow != true }
            orphans.size
        }
    }

    fun orphanCount(): Int = synchronized(orphans) {
        orphans.count { it.get()?.isAttachedToWindow == true }
    }

    /** Fenêtre principale vivante du processus, quel que soit le propriétaire. */
    fun liveMain(): View? =
        current.get()?.main?.get()?.takeIf { it.isAttachedToWindow }

    fun liveRelay(): View? =
        current.get()?.relay?.get()?.takeIf { it.isAttachedToWindow }
}
