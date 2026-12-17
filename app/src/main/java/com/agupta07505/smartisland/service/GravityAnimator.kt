/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Physique de la gravité (1.3.0) : les fenêtres flottantes déjà
 * bornées (éléments, épingles) tombent dans les limites de l'écran,
 * rebondissent au sol et sur les murs, puis reviennent se ranger à
 * leur position d'origine. Aucune fenêtre nouvelle n'est créée,
 * aucun overlay plein écran : seules les fenêtres existantes sont
 * déplacées, et leur surface tactile reste la leur. L'animation est
 * bornée dans le temps, annulable à tout moment (urgence, arrêt,
 * nouveau déclenchement) avec retour immédiat à l'origine.
 * Animations réduites du système : l'effet ne joue pas du tout.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import com.agupta07505.smartisland.model.GravityStyle
import com.agupta07505.smartisland.util.SystemAnimScale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Une fenêtre flottante à faire tomber, avec sa position d'origine. */
class GravityTarget(
    val view: View,
    val params: WindowManager.LayoutParams,
    val originX: Int,
    val originY: Int,
    val width: Int,
    val height: Int
)

class GravityAnimator(private val windowManager: WindowManager) {

    private val handler = Handler(Looper.getMainLooper())
    private var running: List<Body> = emptyList()
    private var frame: Runnable? = null

    private class Body(
        val target: GravityTarget,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var rotation: Float,
        var angularVelocity: Float,
        var returnFromX: Float? = null,
        var returnFromY: Float? = null,
        var returnFromRotation: Float? = null
    )

    val isRunning: Boolean get() = frame != null

    /**
     * Joue la chute puis le rangement. Sans effet si les animations
     * du système sont réduites/coupées, ou sans cible visible.
     */
    fun play(
        targets: List<GravityTarget>,
        style: GravityStyle,
        intensityPercent: Float,
        screenWidth: Int,
        screenHeight: Int
    ) {
        cancel(restore = true)
        if (targets.isEmpty() || screenWidth <= 0 || screenHeight <= 0) return
        // Respect des animations réduites du système (réglage
        // « Supprimer les animations ») : aucun mouvement imposé.
        if (SystemAnimScale.animationsOff()) return
        val density = targets.first().view.resources.displayMetrics.density
        val intensity = (intensityPercent / 100f).coerceIn(0.4f, 1.8f)
        val gravity = when (style) {
            GravityStyle.Gentle -> 1500f
            GravityStyle.Bounce -> 2600f
            GravityStyle.Playful -> 3200f
        } * density * intensity
        val restitution = when (style) {
            GravityStyle.Gentle -> 0.32f
            GravityStyle.Bounce -> 0.55f
            GravityStyle.Playful -> 0.68f
        }
        val bodies = targets.mapIndexed { index, target ->
            // Impulsion déterministe variée par cible (pas de hasard
            // non reproductible, pas de capteur nécessaire).
            val seed = (index + 1) * 1.618f
            Body(
                target = target,
                x = target.originX.toFloat(),
                y = target.originY.toFloat(),
                vx = sin(seed * 2.3f) * 260f * density * intensity,
                vy = -abs(sin(seed)) * 180f * density * intensity,
                rotation = 0f,
                angularVelocity = if (style == GravityStyle.Playful) {
                    sin(seed * 3.1f) * 140f * intensity
                } else if (style == GravityStyle.Bounce) {
                    sin(seed * 3.1f) * 45f * intensity
                } else 0f
            )
        }
        running = bodies
        val startedAt = SystemClock.uptimeMillis()
        val fallMs = when (style) {
            GravityStyle.Gentle -> 1500L
            GravityStyle.Bounce -> 1900L
            GravityStyle.Playful -> 2200L
        }
        val returnMs = 650L
        var lastFrameAt = startedAt
        val tick = object : Runnable {
            override fun run() {
                if (frame !== this) return
                val now = SystemClock.uptimeMillis()
                val elapsed = now - startedAt
                val dt = min(0.05f, max(0.001f, (now - lastFrameAt) / 1000f))
                lastFrameAt = now
                if (elapsed >= fallMs + returnMs) {
                    finish()
                    return
                }
                if (elapsed < fallMs) {
                    bodies.forEach { body ->
                        val floorY = max(0, screenHeight - body.target.height)
                        val wallX = max(0, screenWidth - body.target.width)
                        body.vy += gravity * dt
                        body.x += body.vx * dt
                        body.y += body.vy * dt
                        body.rotation += body.angularVelocity * dt
                        if (body.y >= floorY) {
                            body.y = floorY.toFloat()
                            body.vy = -body.vy * restitution
                            body.vx *= 0.82f
                            body.angularVelocity *= 0.6f
                            if (abs(body.vy) < 90f * density) body.vy = 0f
                        }
                        if (body.x <= 0f) {
                            body.x = 0f
                            body.vx = -body.vx * restitution
                        } else if (body.x >= wallX) {
                            body.x = wallX.toFloat()
                            body.vx = -body.vx * restitution
                        }
                        if (body.y < 0f) {
                            body.y = 0f
                            body.vy = -body.vy * restitution
                        }
                        apply(body, body.x, body.y, body.rotation)
                    }
                } else {
                    // Rangement : retour doux et garanti à l'origine.
                    val t = (elapsed - fallMs).toFloat() / returnMs.toFloat()
                    val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                    bodies.forEach { body ->
                        if (body.returnFromX == null) {
                            body.returnFromX = body.x
                            body.returnFromY = body.y
                            body.returnFromRotation = body.rotation
                        }
                        val fromX = body.returnFromX ?: body.x
                        val fromY = body.returnFromY ?: body.y
                        val fromRotation = body.returnFromRotation ?: 0f
                        val x = fromX + (body.target.originX - fromX) * eased
                        val y = fromY + (body.target.originY - fromY) * eased
                        apply(body, x, y, fromRotation * (1f - eased))
                    }
                }
                handler.postDelayed(this, FRAME_MS)
            }
        }
        frame = tick
        handler.post(tick)
    }

    private fun apply(body: Body, x: Float, y: Float, rotation: Float) {
        val target = body.target
        if (target.view.parent == null) return
        target.params.x = x.toInt()
        target.params.y = y.toInt()
        target.view.rotation = rotation.coerceIn(-38f, 38f)
        runCatching { windowManager.updateViewLayout(target.view, target.params) }
    }

    /** Arrêt immédiat ; [restore] replace tout à l'origine. */
    fun cancel(restore: Boolean) {
        frame?.let { handler.removeCallbacks(it) }
        frame = null
        if (restore) {
            running.forEach { body ->
                body.x = body.target.originX.toFloat()
                body.y = body.target.originY.toFloat()
                body.rotation = 0f
                apply(body, body.x, body.y, 0f)
            }
        }
        running = emptyList()
    }

    private fun finish() {
        val bodies = running
        frame = null
        running = emptyList()
        bodies.forEach { body ->
            apply(
                body,
                body.target.originX.toFloat(),
                body.target.originY.toFloat(),
                0f
            )
        }
    }

    private companion object {
        const val FRAME_MS = 16L
    }
}

/**
 * Détection de secousse opt-in : l'accéléromètre n'écoute que
 * lorsque la gravité ET la secousse sont activées (voir l'hôte),
 * à basse fréquence (SENSOR_DELAY_UI), avec un seuil franc et un
 * délai anti-répétition. Aucun coût permanent sinon : [stop]
 * désenregistre complètement l'écoute.
 */
class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit
) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var listening = false
    private var lastShakeAtMs = 0L
    private var lastMagnitude = SensorManager.GRAVITY_EARTH

    val available: Boolean get() = accelerometer != null

    fun start() {
        if (listening || accelerometer == null) return
        listening = sensorManager?.registerListener(
            this, accelerometer, SensorManager.SENSOR_DELAY_UI
        ) == true
    }

    fun stop() {
        if (!listening) return
        listening = false
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val magnitude = kotlin.math.sqrt(
            values[0] * values[0] + values[1] * values[1] + values[2] * values[2]
        )
        val delta = abs(magnitude - lastMagnitude)
        lastMagnitude = magnitude
        val now = SystemClock.uptimeMillis()
        // Secousse franche : variation rapide et ample, pas un simple
        // déplacement du téléphone. Anti-répétition de 2,5 s.
        if (delta > SHAKE_DELTA && magnitude > SHAKE_MAGNITUDE &&
            now - lastShakeAtMs > SHAKE_COOLDOWN_MS
        ) {
            lastShakeAtMs = now
            onShake()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val SHAKE_DELTA = 9f
        const val SHAKE_MAGNITUDE = 22f
        const val SHAKE_COOLDOWN_MS = 2_500L
    }
}
