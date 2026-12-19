/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.AppShortcutProvider
import com.agupta07505.smartisland.util.OcelysMessage
import com.agupta07505.smartisland.util.runCatchingLogged

/**
 * BUG-030 (écran partagé, Android 13/MIUI) : activité tremplin.
 *
 * Pourquoi l'ancien code échouait : il demandait la bascule
 * d'accessibilité GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN (que MIUI peut
 * ne pas exposer — elle n'agit que si elle figure dans
 * getSystemActions()) puis lançait la deuxième application avec
 * FLAG_ACTIVITY_LAUNCH_ADJACENT depuis le service d'accessibilité.
 * Or « adjacent » se rapporte à l'activité qui lance : un service
 * n'a ni fenêtre ni tâche dans l'écran partagé, le système ignorait
 * donc le drapeau ou ouvrait l'application en plein écran.
 *
 * Le mécanisme des applications dédiées (type Split Screen
 * Launcher, qui n'a plus besoin de l'accessibilité depuis
 * Android 12L) et celui documenté par Google : depuis Android 12L
 * (API 32), une application plein écran qui lance une autre
 * application avec FLAG_ACTIVITY_LAUNCH_ADJACENT | NEW_TASK entre
 * en écran partagé, la cible dans l'autre moitié. Séquence ici :
 * 1. cette activité (plein écran, redimensionnable, tâche propre)
 *    lance l'application du bas en adjacent ;
 * 2. elle attend la confirmation réelle du mode multi-fenêtre
 *    (onMultiWindowModeChanged / isInMultiWindowMode), pas un
 *    délai deviné ;
 * 3. elle lance l'application du haut sans « adjacent » : lancée
 *    depuis une moitié, elle prend cette moitié (comportement
 *    standard : un lancement va dans la portion de l'appelant) ;
 * 4. elle se termine, sa tâche disparaît des récents.
 * Mode « une application + choix sur place » ([EXTRA_CHOOSE_SECOND]) :
 * l'application choisie part en bas, et cette activité reste en haut
 * avec la liste des applications pour remplir sa moitié.
 *
 * Échec honnête : si le système ouvre l'application du bas en plein
 * écran (adjacent ignoré, application non redimensionnable, MIUI),
 * cette activité passe en arrière-plan sans mode multi-fenêtre :
 * on ne lance surtout pas la deuxième par-dessus, on explique et on
 * laisse l'application ouverte. Aucune permission nouvelle, aucun
 * travail en arrière-plan une fois la séquence finie.
 */
class SplitLaunchActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var adjacentLaunched = false
    private var completed = false
    private var topPackage: String? = null
    private var bottomPackage: String? = null
    private var chooseSecond = false
    private lateinit var titleView: TextView
    private lateinit var listView: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        topPackage = intent?.getStringExtra(EXTRA_TOP)
        bottomPackage = intent?.getStringExtra(EXTRA_BOTTOM)
        chooseSecond = intent?.getBooleanExtra(EXTRA_CHOOSE_SECOND, false) == true
        // En mode choix, l'application déjà choisie va en bas et la
        // moitié du haut (cette activité) sert de sélecteur.
        if (chooseSecond) {
            bottomPackage = topPackage
            topPackage = null
        }
        if (bottomPackage.isNullOrBlank() ||
            (!chooseSecond && topPackage.isNullOrBlank())
        ) {
            finish()
            return
        }
        buildContent()
        if (savedInstanceState?.getBoolean(STATE_STARTED) == true) {
            // Recréée par le système : ne pas relancer la séquence.
            started = true
            adjacentLaunched = true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTED, started)
    }

    override fun onResume() {
        super.onResume()
        if (!started) {
            started = true
            // Laisser la fenêtre devenir réellement plein écran et
            // au premier plan avant le lancement adjacent : c'est
            // l'état plein écran de l'appelant qui déclenche
            // l'entrée en écran partagé (API 32+).
            handler.postDelayed({ launchBottomAdjacent() }, FIRST_LAUNCH_DELAY_MS)
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean) {
        super.onMultiWindowModeChanged(isInMultiWindowMode)
        if (isInMultiWindowMode) onSplitConfirmed()
    }

    override fun onStop() {
        super.onStop()
        // Adjacent ignoré : l'application du bas a pris tout l'écran
        // et nous a mis en arrière-plan sans multi-fenêtre. Ne pas
        // lancer la deuxième par-dessus ; expliquer, puis partir.
        if (adjacentLaunched && !completed && !isInMultiWindowMode &&
            !isChangingConfigurations
        ) {
            completed = true
            handler.removeCallbacksAndMessages(null)
            OcelysMessage.show(
                applicationContext,
                getString(R.string.split_launch_refused), long = true
            )
            finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun launchBottomAdjacent() {
        if (isFinishing || isDestroyed) return
        val bottom = bottomPackage ?: return
        val launch = launchIntent(bottom, adjacent = true)
        if (launch == null) {
            fail(getString(R.string.split_launch_app_missing))
            return
        }
        adjacentLaunched = true
        val ok = runCatchingLogged(TAG, "Lancement adjacent refusé") {
            startActivity(launch, bottomHalfOptions())
        } != null
        if (!ok) {
            fail(getString(R.string.split_launch_refused))
            return
        }
        // Filet : certains systèmes ne rappellent pas
        // onMultiWindowModeChanged tout de suite ; vérifier l'état
        // réel quelques fois, borné, puis abandonner proprement.
        pollSplitState(attempt = 0)
    }

    private fun pollSplitState(attempt: Int) {
        handler.postDelayed({
            if (completed || isFinishing || isDestroyed) return@postDelayed
            when {
                isInMultiWindowMode -> onSplitConfirmed()
                attempt >= MAX_POLLS -> {
                    // Toujours au premier plan mais pas partagé :
                    // le système n'a pas suivi. Message honnête.
                    if (!isInMultiWindowMode) {
                        fail(getString(R.string.split_launch_refused))
                    }
                }
                else -> pollSplitState(attempt + 1)
            }
        }, POLL_MS)
    }

    private fun onSplitConfirmed() {
        if (completed || isFinishing || isDestroyed) return
        if (chooseSecond) {
            // Rester en haut comme sélecteur de la deuxième moitié.
            completed = true
            handler.removeCallbacksAndMessages(null)
            showChooser()
            return
        }
        val top = topPackage ?: return
        completed = true
        handler.removeCallbacksAndMessages(null)
        val launch = launchIntent(top, adjacent = false)
        if (launch == null) {
            OcelysMessage.show(
                applicationContext,
                getString(R.string.split_launch_app_missing), long = true
            )
            finish()
            return
        }
        // Petit délai : laisser la moitié du bas se stabiliser,
        // puis prendre notre moitié et disparaître.
        handler.postDelayed({
            if (isDestroyed) return@postDelayed
            runCatchingLogged(TAG, "Lancement de la moitié du haut refusé") {
                startActivity(launch)
            }
            handler.postDelayed({ if (!isDestroyed) finish() }, FINISH_DELAY_MS)
        }, TOP_LAUNCH_DELAY_MS)
    }

    private fun launchIntent(packageName: String, adjacent: Boolean): Intent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (adjacent) intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        // Même application des deux côtés : deux instances, deux tâches.
        if (topPackage != null && topPackage == bottomPackage) {
            intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }
        return intent
    }

    /** Bornes de la moitié du bas (ou de droite en paysage). */
    private fun bottomHalfOptions(): Bundle? = runCatchingLogged(
        TAG, "Bornes de lancement refusées"
    ) {
        val metrics = resources.displayMetrics
        val bounds = if (resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        ) {
            Rect(
                metrics.widthPixels / 2, 0,
                metrics.widthPixels, metrics.heightPixels
            )
        } else {
            Rect(
                0, metrics.heightPixels / 2,
                metrics.widthPixels, metrics.heightPixels
            )
        }
        ActivityOptions.makeBasic().setLaunchBounds(bounds).toBundle()
    }

    private fun fail(message: String) {
        if (completed) return
        completed = true
        handler.removeCallbacksAndMessages(null)
        // applicationContext : un message lié à cette activité
        // disparaîtrait avec elle (finish juste après).
        OcelysMessage.show(applicationContext, message, long = true)
        finish()
    }

    private fun buildContent() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(16, 16, 20))
            setPadding(48, 64, 48, 48)
        }
        titleView = TextView(this).apply {
            text = getString(R.string.split_launch_opening)
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
        }
        listView = ListView(this).apply {
            visibility = android.view.View.GONE
            divider = null
            background = GradientDrawable().apply {
                cornerRadius = 48f
                setColor(Color.rgb(28, 28, 34))
            }
        }
        root.addView(
            titleView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = 40 }
        )
        setContentView(root)
    }

    /** Mode choix : remplir notre moitié avec l'application touchée. */
    private fun showChooser() {
        titleView.text = getString(R.string.split_launch_choose_second)
        listView.visibility = android.view.View.VISIBLE
        Thread {
            val apps = runCatching {
                AppShortcutProvider.installedApps(this)
                    .filter { it.packageName != packageName }
            }.getOrDefault(emptyList())
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                listView.adapter = object : ArrayAdapter<String>(
                    this,
                    android.R.layout.simple_list_item_1,
                    apps.map { it.label }
                ) {
                    override fun getView(
                        position: Int,
                        convertView: android.view.View?,
                        parent: ViewGroup
                    ): android.view.View {
                        val view = super.getView(position, convertView, parent)
                        (view as? TextView)?.apply {
                            setTextColor(Color.WHITE)
                            setPadding(48, 36, 48, 36)
                        }
                        return view
                    }
                }
                listView.setOnItemClickListener { _, _, position, _ ->
                    val app = apps.getOrNull(position) ?: return@setOnItemClickListener
                    val launch = launchIntent(app.packageName, adjacent = false)
                    if (launch == null) {
                        OcelysMessage.show(
                            applicationContext,
                            getString(R.string.split_launch_app_missing),
                            long = true
                        )
                        return@setOnItemClickListener
                    }
                    if (app.packageName == bottomPackage) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    }
                    runCatchingLogged(TAG, "Choix de la deuxième moitié refusé") {
                        startActivity(launch)
                    }
                    handler.postDelayed(
                        { if (!isDestroyed) finish() }, FINISH_DELAY_MS
                    )
                }
            }
        }.start()
    }

    companion object {
        private const val TAG = "OcelysSplitLaunch"
        private const val EXTRA_TOP = "split_top_package"
        private const val EXTRA_BOTTOM = "split_bottom_package"
        private const val EXTRA_CHOOSE_SECOND = "split_choose_second"
        private const val STATE_STARTED = "split_started"
        private const val FIRST_LAUNCH_DELAY_MS = 150L
        private const val TOP_LAUNCH_DELAY_MS = 250L
        private const val FINISH_DELAY_MS = 400L
        private const val POLL_MS = 200L
        private const val MAX_POLLS = 8

        /** Deux applications choisies : [top] en haut, [bottom] en bas. */
        fun pairIntent(context: Context, top: String, bottom: String): Intent =
            baseIntent(context)
                .putExtra(EXTRA_TOP, top)
                .putExtra(EXTRA_BOTTOM, bottom)

        /**
         * Une application choisie ([chosen] en bas), la deuxième
         * moitié se choisit sur place dans la liste affichée en haut.
         */
        fun chooseSecondIntent(context: Context, chosen: String): Intent =
            baseIntent(context)
                .putExtra(EXTRA_TOP, chosen)
                .putExtra(EXTRA_CHOOSE_SECOND, true)

        private fun baseIntent(context: Context): Intent =
            Intent(context, SplitLaunchActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
    }
}
