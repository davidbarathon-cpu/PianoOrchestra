package com.pianoorchestra

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import com.pianoorchestra.ui.FreePlayScreen
import com.pianoorchestra.ui.HomeScreen
import com.pianoorchestra.ui.KeyboardScreen
import com.pianoorchestra.ui.LessonsScreen
import com.pianoorchestra.ui.WelcomeScreen
import com.pianoorchestra.ui.ProgressScreen
import com.pianoorchestra.ui.PlayAlongScreen
import com.pianoorchestra.ui.PoTheme
import com.pianoorchestra.ui.CatalogScreen
import com.pianoorchestra.ui.ExchangeScreen
import com.pianoorchestra.ui.ComposerScreen
import com.pianoorchestra.ui.Po
import com.pianoorchestra.ui.Ambiance
import com.pianoorchestra.ui.Screen
import com.pianoorchestra.ui.SettingsScreen
import java.util.Locale

class MainActivity : ComponentActivity() {

    /** La langue choisie (français ou russe) s'applique à toute l'application. */
    override fun attachBaseContext(newBase: Context) {
        val lang = Prefs.langOf(newBase)
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(Locale(lang))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)   // l'écran reste allumé pendant qu'on joue

        // utilisé pour les captures d'écran automatiques (format tablette, français et russe)
        intent.getStringExtra("po_lang")?.let { l ->
            if (l != app.prefs.lang) { app.prefs.lang = l; recreate(); return }
        }
        intent.getStringExtra("po_ambiance")?.let { app.prefs.ambiance = it }
        intent.getStringExtra("po_decor")?.let { app.prefs.decor = it }
        Po.ambiance = Ambiance.of(app.prefs.ambiance)
        Po.decor = com.pianoorchestra.ui.Decor.of(app.prefs.decor)
        val autoCompose = intent.getStringExtra("po_compose")
        val startScreen = intent.getStringExtra("po_screen")?.let { s -> Screen.entries.firstOrNull { it.name.equals(s, true) } }
        val autoSong = intent.getIntExtra("po_song", -1)
        val autoPlay = intent.getBooleanExtra("po_autoplay", false)
        app.demoFalling = intent.getBooleanExtra("po_falling", false)
        app.demoHand = intent.getIntExtra("po_hand", 0)
        app.demoLearn = intent.getBooleanExtra("po_learn", false)
        intent.getStringExtra("po_code")?.let { app.prefs.exchangeCode = it }          // captures : code connu
        val demoCarnet = intent.getIntExtra("po_carnet", -1).takeIf { it >= 0 }
            ?.let { i -> app.library.carnets().getOrNull(i)?.id }
        // captures : ouvrir un morceau ou une leçon par son identifiant, des progrès et un bilan d'exemple
        val demoOpen = intent.getStringExtra("po_open")
        if (intent.getBooleanExtra("po_progress", false)) seedDemoProgress(app)
        intent.getIntExtra("po_welcome_step", -1).takeIf { it >= 0 }?.let { app.prefs.welcomeStep = it }
        if (demoOpen != null && demoOpen.startsWith("score:sight:")) runCatching {
            val (lv, seed) = demoOpen.removePrefix("score:sight:").split(':').map { it.toInt() }
            app.library.registerSight(lv, seed, app.prefs.lang, cacheDir)
            app.noHints = true
        } else if (demoOpen != null && demoOpen.startsWith("score:")) runCatching {
            val base = app.library.all().first { it.id == demoOpen.removePrefix("score:") }
            app.library.scoreOf(base, app.library.load(base, app.prefs.lang), app.prefs.lang, cacheDir)
        }
        app.demoReport = intent.getBooleanExtra("po_report", false)
        // captures : un style choisi d'avance (« riff:ballade_2 » pour un style Riffmaker)
        intent.getStringExtra("po_style")?.let { app.band.setStyle(it) }
        // captures : un accord tenu sur le clavier à l'écran pour montrer le jeu libre
        intent.getStringExtra("po_chord")?.let { c ->
            val notes = c.split(',').mapNotNull { it.trim().toIntOrNull() }
            Thread {
                Thread.sleep(4000)
                notes.forEach { app.screenNoteOn(it) }
                Thread.sleep(300)
                notes.forEach { app.screenNoteOff(it) }
            }.start()
        }

        if (savedInstanceState == null) handleIncomingFile(app, intent)

        setContent {
            PoTheme {
                var screen by rememberSaveable { mutableStateOf(startScreen ?: (if (autoSong >= 0 || demoCarnet != null || demoOpen != null) Screen.PLAYALONG
                    else if (!app.prefs.welcomed && intent.getStringExtra("po_lang") == null) Screen.WELCOME else Screen.HOME)) }
                val lang = app.prefs.lang
                var resumeId by rememberSaveable { mutableStateOf(demoOpen ?: demoCarnet) }
                var catalogBack by rememberSaveable { mutableStateOf(Screen.PLAYALONG) }
                // un fichier reçu d'une autre application (« Ouvrir avec Piano Orchestra ») s'ouvre tout de suite
                val pending by app.pendingOpen.collectAsState()
                androidx.compose.runtime.LaunchedEffect(pending) {
                    pending?.let { id -> resumeId = id; screen = Screen.PLAYALONG; app.pendingOpen.value = null }
                }
                Box(Modifier.fillMaxSize().systemBarsPadding()) {
                    BackHandler(enabled = screen != Screen.HOME) { screen = if (screen == Screen.CATALOG) catalogBack else Screen.HOME }
                    when (screen) {
                        Screen.HOME -> HomeScreen(app, lang, onLang = { l -> app.prefs.lang = l; recreate() },
                            onOpen = { resumeId = null; if (it == Screen.CATALOG) catalogBack = Screen.HOME; screen = it },
                            onResume = { id -> resumeId = id; screen = Screen.PLAYALONG })
                        Screen.KEYBOARD -> KeyboardScreen(app, lang) { screen = Screen.HOME }
                        Screen.PLAYALONG -> PlayAlongScreen(app, lang, onBack = { screen = Screen.HOME }, autoOpen = autoSong, autoPlay = autoPlay, openId = resumeId,
                            onCatalog = { resumeId = null; catalogBack = Screen.PLAYALONG; screen = Screen.CATALOG })
                        Screen.FREEPLAY -> FreePlayScreen(app, lang, onBack = { screen = Screen.HOME }, onIdea = { screen = Screen.COMPOSER })
                        Screen.SETTINGS -> SettingsScreen(app) { screen = Screen.HOME }
                        Screen.EXCHANGE -> ExchangeScreen(app) { screen = Screen.HOME }
                        Screen.COMPOSER -> ComposerScreen(app, lang, onBack = { screen = Screen.HOME },
                            onPlayAlong = { id -> resumeId = id; screen = Screen.PLAYALONG }, autoRequest = autoCompose)
                        Screen.LESSONS -> LessonsScreen(app, lang, onBack = { screen = Screen.HOME },
                            onOpen = { id -> resumeId = id; screen = Screen.PLAYALONG }, onProgress = { screen = Screen.PROGRESS })
                        Screen.PROGRESS -> ProgressScreen(app, lang, onBack = { screen = Screen.HOME },
                            onOpen = { id -> resumeId = id; screen = Screen.PLAYALONG })
                        Screen.WELCOME -> WelcomeScreen(app, lang,
                            onLang = { l -> app.prefs.lang = l; recreate() },
                            onDecor = { d -> Po.decor = d; app.prefs.decor = d.key },
                            onDone = { to -> resumeId = null; screen = to })
                        Screen.CATALOG -> CatalogScreen(app, lang, onBack = { screen = catalogBack },
                            onOpen = { id -> resumeId = id; screen = Screen.PLAYALONG })
                    }
                }
            }
        }
    }

    /** Pour les captures : quelques bilans déjà faits (étoiles, passages à revoir, jours d'affilée). */
    private fun seedDemoProgress(app: App) {
        if (app.progress.played("lesson:L01")) return
        fun r(stars: Int, acc: Int, weak: List<com.pianoorchestra.player.Spot> = emptyList()) =
            com.pianoorchestra.player.Report(acc, stars, 40, acc * 40 / 100, 2, 1, 1, weak, 0.0, 30.0, 1.0, false, 0, 300.0)
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        app.progress.record("lesson:L01", "Trouver le do", r(3, 100), now - 2 * day)
        app.progress.record("lesson:L02", "Do ré mi fa sol", r(2, 91), now - day)
        app.progress.record("lesson:L03", "Au clair de la lune", r(1, 74, listOf(com.pianoorchestra.player.Spot(3, 4, 6.0, 12.0))), now)
        app.progress.record("02_pop_rock", "Pop rock en sol", r(1, 71), now - 9 * day)
        app.progress.record("02_pop_rock", "Pop rock en sol", r(2, 80), now - 5 * day)
        app.progress.record("02_pop_rock", "Pop rock en sol", r(2, 88, listOf(com.pianoorchestra.player.Spot(9, 10, 16.0, 20.0))), now)
        app.progress.attachTake(com.pianoorchestra.library.Progress.Take("02_pop_rock", "Prise - Pop rock en sol", now, 88, 2, "02_pop_rock"))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingFile(application as App, intent)
    }

    /** « Ouvrir avec Piano Orchestra » ou « Partager » un fichier MIDI depuis une autre application. */
    private fun handleIncomingFile(app: App, intent: Intent) {
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (uri != null) {
            val name = app.library.import(uri)
            Toast.makeText(
                this,
                if (name != null) getString(R.string.import_done, name) else getString(R.string.import_failed),
                Toast.LENGTH_LONG
            ).show()
            // il s'ouvre aussitôt
            if (name != null) app.library.lastImported?.let { app.pendingOpen.value = "file:" + it.name }
        }
    }
}
