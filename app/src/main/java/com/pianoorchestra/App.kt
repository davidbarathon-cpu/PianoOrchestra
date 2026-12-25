package com.pianoorchestra

import android.app.Application
import android.content.Context
import android.util.Log
import com.pianoorchestra.audio.AudioEngine
import com.pianoorchestra.audio.SoundFont
import com.pianoorchestra.audio.Synth
import com.pianoorchestra.library.SongLibrary
import com.pianoorchestra.midi.MidiInput
import com.pianoorchestra.player.SongPlayer
import com.pianoorchestra.update.Updater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

/** Les réglages, gardés sur la tablette. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("po_prefs", Context.MODE_PRIVATE)
    var lang: String
        get() = sp.getString("lang", "fr") ?: "fr"
        set(v) { sp.edit().putString("lang", v).apply() }
    var echo: Boolean
        get() = sp.getBoolean("echo", false)
        set(v) { sp.edit().putBoolean("echo", v).apply() }
    var echoProgram: Int
        get() = sp.getInt("echo_program", 0)
        set(v) { sp.edit().putInt("echo_program", v).apply() }
    var outputType: Int
        get() = sp.getInt("output_type", -1)
        set(v) { sp.edit().putInt("output_type", v).apply() }
    /** Le code à 4 chiffres de l'échange avec l'ordinateur (gardé : Riffmaker s'en souvient). */
    var exchangeCode: String
        get() = sp.getString("exchange_code", null) ?: newExchangeCode()
        set(v) { sp.edit().putString("exchange_code", v).apply() }
    fun newExchangeCode(): String = (1000 + java.security.SecureRandom().nextInt(9000)).toString().also { exchangeCode = it }
    var ambiance: String
        get() = sp.getString("ambiance", "nuit") ?: "nuit"
        set(v) { sp.edit().putString("ambiance", v).apply() }
    /** Le décor : laque (par défaut), plateau ou aurore. */
    var decor: String
        get() = sp.getString("decor", "laque") ?: "laque"
        set(v) { sp.edit().putString("decor", v).apply() }
    /** L'adresse Bluetooth du piano (vide : pas de piano Bluetooth). */
    var bluetoothPiano: String
        get() = sp.getString("bt_piano", "") ?: ""
        set(v) { sp.edit().putString("bt_piano", v).apply() }
    /** L'orchestre joué par l'instrument branché (MIDI) au lieu de la tablette. */
    var externalSound: Boolean
        get() = sp.getBoolean("external_sound", false)
        set(v) { sp.edit().putBoolean("external_sound", v).apply() }
    /** L'accueil du premier lancement a été vu ; l'étape où elle en est. */
    var welcomed: Boolean
        get() = sp.getBoolean("welcomed", false)
        set(v) { sp.edit().putBoolean("welcomed", v).apply() }
    var welcomeStep: Int
        get() = sp.getInt("welcome_step", 0)
        set(v) { sp.edit().putInt("welcome_step", v).apply() }
    /** Le message d'accueil, s'il a été réécrit sur l'appareil (sinon celui de l'app). */
    var welcomeFr: String
        get() = sp.getString("welcome_fr", "") ?: ""
        set(v) { sp.edit().putString("welcome_fr", v).apply() }
    var welcomeRu: String
        get() = sp.getString("welcome_ru", "") ?: ""
        set(v) { sp.edit().putString("welcome_ru", v).apply() }
    /** L'air joué par l'orchestre sous le message d'accueil (une leçon ; vide : aucun). */
    var welcomeTune: String
        get() = sp.getString("welcome_tune", "H02") ?: "H02"
        set(v) { sp.edit().putString("welcome_tune", v).apply() }
    /** Le décalage du piano mesuré par le calibrage (millisecondes). */
    var inputOffsetMs: Int
        get() = sp.getInt("input_offset_ms", 0)
        set(v) { sp.edit().putInt("input_offset_ms", v).apply() }
    /** Les cours affichés : 0 débuter, 1 se perfectionner (par défaut : elle joue déjà bien). */
    var lessonsLevel: Int
        get() = sp.getInt("lessons_level", 1)
        set(v) { sp.edit().putInt("lessons_level", v).apply() }
    /** Le dernier morceau ouvert, pour « Reprendre » sur l'accueil. */
    var lastSong: String?
        get() = sp.getString("last_song", null)
        set(v) { sp.edit().putString("last_song", v).apply() }
    /** L'IA gratuite en ligne pour le compositeur (Mistral ou Groq) : la clé gratuite et « rapide » ou non. */
    var aiKey: String
        get() = sp.getString("ai_key", "") ?: ""
        set(v) { sp.edit().putString("ai_key", v.trim()).apply() }
    var aiFast: Boolean
        get() = sp.getBoolean("ai_fast", false)
        set(v) { sp.edit().putBoolean("ai_fast", v).apply() }
    var aiEnabled: Boolean
        get() = sp.getBoolean("ai_enabled", true)
        set(v) { sp.edit().putBoolean("ai_enabled", v).apply() }
    /** Calage du carnet sur le son du groupe, par chanson (secondes, + = le carnet attend). */
    fun carnetOffset(id: String): Float = sp.getFloat("offset_$id", 0f)
    fun setCarnetOffset(id: String, v: Float) { sp.edit().putFloat("offset_$id", v).apply() }
    var masterVolume: Float
        get() = sp.getFloat("master_volume", 0.7f)
        set(v) { sp.edit().putFloat("master_volume", v).apply() }

    companion object {
        fun langOf(context: Context): String =
            context.getSharedPreferences("po_prefs", Context.MODE_PRIVATE).getString("lang", "fr") ?: "fr"
    }
}

/** Ce que le piano joue, en direct : touches enfoncées, pédale, et le journal du moniteur. */
class LiveInput {
    data class Entry(val status: Int, val d1: Int, val d2: Int, val id: Long)

    val keys = MutableStateFlow<Set<Int>>(emptySet())
    val pedal = MutableStateFlow(false)
    /** Tourne-page au pédalier : (compteur, sens) — +1 pédale du milieu, -1 pédale de gauche. */
    val pageTurn = MutableStateFlow(0L to 0)
    val log = MutableStateFlow<List<Entry>>(emptyList())
    private var counter = 0L
    private val down = BooleanArray(128)
    private val pedalDown = BooleanArray(2)

    @Synchronized
    fun onMidi(status: Int, d1: Int, d2: Int) {
        val kind = status and 0xF0
        val ch = status and 0x0F
        when {
            kind == 0x90 && d2 > 0 && ch != 9 -> { down[d1] = true; publishKeys() }
            (kind == 0x80 || (kind == 0x90 && d2 == 0)) && ch != 9 -> { down[d1] = false; publishKeys() }
            kind == 0xB0 && d1 == 64 -> pedal.value = d2 >= 64
            kind == 0xB0 && (d1 == 66 || d1 == 67) && d2 >= 64 && !pedalDown[d1 - 66] -> {
                pedalDown[d1 - 66] = true
                pageTurn.value = (pageTurn.value.first + 1) to (if (d1 == 66) 1 else -1)
            }
            kind == 0xB0 && (d1 == 66 || d1 == 67) && d2 < 64 -> pedalDown[d1 - 66] = false
        }
        val interesting = (kind == 0x90) || (kind == 0x80) || (kind == 0xC0) || (kind == 0xB0 && d1 == 64)
        if (interesting) log.value = (listOf(Entry(status, d1, d2, counter++)) + log.value).take(40)
    }

    private fun publishKeys() {
        val s = HashSet<Int>()
        for (n in 0 until 128) if (down[n]) s.add(n)
        keys.value = s
    }
}

/** Enregistre tout ce qui est joué au piano, sans orchestre. */
class FreeRecorder {
    val activeFlow = MutableStateFlow(false)
    val active: Boolean get() = activeFlow.value
    private var t0 = 0L
    private val events = ArrayList<com.pianoorchestra.player.MidiWriter.Event>()

    @Synchronized fun start() { events.clear(); t0 = System.nanoTime(); activeFlow.value = true }

    @Synchronized fun onMidi(status: Int, d1: Int, d2: Int) {
        if (!active || (status and 0x0F) == 9) return
        val kind = status and 0xF0
        if (kind == 0x90 || kind == 0x80 || (kind == 0xB0 && d1 == 64)) {
            events.add(com.pianoorchestra.player.MidiWriter.Event((System.nanoTime() - t0) / 1e9, status, d1, d2))
        }
    }

    @Synchronized fun stop(): ByteArray? {
        activeFlow.value = false
        if (events.none { (it.status and 0xF0) == 0x90 }) return null
        val first = events.first().time - 0.5
        val shifted = events.map { com.pianoorchestra.player.MidiWriter.Event(it.time - first, it.status, it.d1, it.d2) }
        return com.pianoorchestra.player.MidiWriter.write(
            listOf(com.pianoorchestra.player.MidiWriter.Track("Bermet", 0, 0, shifted)), "Bermet")
    }
}

class App : Application() {

    enum class SoundState { LOADING, READY, ERROR }

    lateinit var prefs: Prefs
    lateinit var midi: MidiInput
    lateinit var library: SongLibrary
    /** Les favoris et les listes de Bermet. */
    val lists by lazy { com.pianoorchestra.library.Lists(library.songsDir) }
    /** Ses progrès : étoiles, séances, passages à revoir. */
    val progress by lazy { com.pianoorchestra.library.Progress(library.songsDir) }
    /** Le morceau ouvert dans le lecteur (identifiant et titre), pour ranger ses bilans. */
    @Volatile var currentEntry: Pair<String, String>? = null
    /** Un exercice à régler dès que le morceau est chargé (passage à revoir, leçon). */
    @Volatile var pendingPractice: Practice? = null
    /** Le morceau tel que chargé (avant la version facile). */
    @Volatile var originalSong: com.pianoorchestra.player.Song? = null
    /** La partie à garder après un rechargement (version facile). */
    @Volatile var keepPart = -1
    /** Captures d'écran : montrer un bilan d'exemple dans le lecteur. */
    @Volatile var demoReport = false
    /** « Sans aide » : le clavier ne montre plus les notes à jouer. */
    @Volatile var noHints = false
    /** La version facile choisie, par morceau (0 complète, 1 facile, 2 très facile). */
    val easyLevels = java.util.concurrent.ConcurrentHashMap<String, Int>()
    lateinit var catalog: com.pianoorchestra.library.Catalog
    lateinit var updater: Updater
    lateinit var audio: AudioEngine
    val player = SongPlayer()
    val band = com.pianoorchestra.band.Band()

    /** Les styles que David envoie de Riffmaker (« 🎹 En faire un style ») : rangés à part, jouables en jeu libre. */
    val userRiffDir by lazy { java.io.File(filesDir, "riffstyles").apply { mkdirs() } }
    val userRiffs = MutableStateFlow<List<com.pianoorchestra.band.RiffEntry>>(emptyList())

    private fun loadUserRiffs() {
        val list = (userRiffDir.listFiles { f -> f.name.endsWith(".meta") } ?: emptyArray()).mapNotNull { f ->
            runCatching {
                val (name, tempo) = f.readText().split('\n').let { it[0] to it[1].trim().toInt() }
                val id = "user_" + f.name.removeSuffix(".meta")
                band.riffTempo[id] = tempo
                com.pianoorchestra.band.RiffEntry(id, id, "mine", 1, name, name, "", "", tempo)
            }.getOrNull()
        }.sortedBy { it.nameFr.lowercase() }
        userRiffs.value = list
    }

    /** Un style Riffmaker reçu (fichier .json) : converti et rangé ; le fichier reçu disparaît des morceaux. */
    fun importRiffStyle(f: java.io.File): Boolean {
        val (compact, name, tempo) = com.pianoorchestra.band.RiffStyle.fromRiffmaker(runCatching { f.readText() }.getOrNull() ?: return false) ?: return false
        val slug = name.lowercase().replace(Regex("[^a-z0-9а-яё]+"), "_").trim('_').ifBlank { "style" }.take(40)
        java.io.File(userRiffDir, "$slug.json").writeText(compact)
        java.io.File(userRiffDir, "$slug.meta").writeText("$name\n$tempo\n")
        f.delete()
        loadUserRiffs()
        return true
    }

    /** La recherche des pianos Bluetooth MIDI. */
    val bleScanner by lazy { com.pianoorchestra.midi.BleMidiScanner(this) }

    fun bluetoothAllowed(): Boolean = com.pianoorchestra.midi.BleMidiScanner.permissions().all {
        checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** Rejoindre ce piano Bluetooth, et s'en souvenir pour les prochaines fois. */
    fun useBluetoothPiano(f: com.pianoorchestra.midi.BleMidiScanner.Found) {
        bleScanner.stop()
        prefs.bluetoothPiano = f.address
        midi.bluetoothAddress = f.address
        midi.connectBluetooth(f.device)
    }

    fun forgetBluetoothPiano() {
        prefs.bluetoothPiano = ""
        midi.forgetBluetooth()
    }

    /** Les 192 styles de Riffmaker (48 genres × 4), pour le jeu libre. */
    val riffIndex: List<com.pianoorchestra.band.RiffEntry> by lazy {
        runCatching { com.pianoorchestra.band.RiffEntry.parseIndex(assets.open("riffstyles/index.json").bufferedReader().readText()) }
            .getOrDefault(emptyList())
    }
    /** Vrai seulement pendant que l'écran du jeu libre est ouvert : ailleurs, un accord ne relance pas le groupe. */
    @Volatile var bandListening = false

    /** Arrête toute la musique de la tablette (groupe du jeu libre et lecteur). */
    fun stopAllMusic() { band.stop(); player.stop() }

    /** Les airs possibles sous le message d'accueil. */
    val welcomeTunes = listOf("H02", "A26", "A25", "A28", "A27", "H08")

    /** Jouer un air d'accueil (une leçon, toutes les pistes, piano compris). */
    fun playTune(id: String) {
        val l = com.pianoorchestra.learn.Lessons.byId(id) ?: return
        band.stop()
        player.load(com.pianoorchestra.player.Song.parse(com.pianoorchestra.learn.Lessons.midi(l), l.titleFr))
        player.play()
    }
    val live = LiveInput()

    private val _soundState = MutableStateFlow(SoundState.LOADING)
    val soundState: StateFlow<SoundState> = _soundState

    @Volatile var synth: Synth? = null
        private set

    /** Canal de la tablette pour l'écho du piano et le clavier à l'écran. */
    private val echoChannel = Synth.PRIVATE_CHANNEL

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        midi = MidiInput(this)
        library = SongLibrary(this)
        catalog = com.pianoorchestra.library.Catalog(this, library)
        updater = Updater(this)
        audio = AudioEngine(this)
        // le son par l'instrument n'a pas le retard de la sortie audio de la tablette
        player.outputLatency = { if (synth?.external != null) 0.0 else audio.outputLatency }
        // les points des temps en jeu libre : allumés quand le son sort, pas quand il est calculé
        band.latency = { if (synth?.external != null) 0.0 else audio.outputLatency }
        val ui = android.os.Handler(android.os.Looper.getMainLooper())
        band.onPulse = { b, ms -> ui.postDelayed({ band.showPulse(b) }, ms) }
        player.inputOffset = prefs.inputOffsetMs / 1000.0

        midi.addListener { s, a, b ->
            live.onMidi(s, a, b)
            player.onLive(s, a, b)
            // le groupe n'écoute le piano que sur l'écran du jeu libre
            if (bandListening) band.onLive(s, a, b)
            recorder.onMidi(s, a, b)
            val s2 = synth ?: return@addListener
            if (!prefs.echo) return@addListener
            val kind = s and 0xF0
            if ((s and 0x0F) == 9) return@addListener
            if (kind == 0x90 || kind == 0x80 || (kind == 0xB0 && (a == 64 || a == 7))) {
                s2.sendOn(kind, echoChannel, a, b)
            }
        }
        // le piano en Bluetooth : l'adresse retenue, et l'appareil pour cette adresse (si on a l'autorisation)
        midi.bluetoothAddress = prefs.bluetoothPiano.ifBlank { null }
        midi.bluetoothDevice = { a -> if (bluetoothAllowed()) bleScanner.remote(a) else null }
        midi.start()
        // l'instrument qui arrive ou s'en va : l'orchestre change de haut-parleurs
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            midi.canSend.collect { applyExternal() }
        }
        player.onRecorded = { bytes, title -> saveTake(bytes, title) }
        player.onReport = { r ->
            lastReport = r to System.currentTimeMillis()
            attach(r)
            currentEntry?.let { (id, title) ->
                // un déchiffrage ne revient jamais : on garde les étoiles par niveau, sans passages à revoir
                if (id.startsWith("sight:")) {
                    val level = id.split(':').getOrNull(1) ?: "1"
                    progress.record("sight:$level", "Déchiffrage $level", com.pianoorchestra.player.Report(r.accuracy, r.stars, r.expected,
                        r.correct, r.wrong, r.missed, r.hesitations, emptyList(), r.start, r.end, r.tempo, r.waitMode, r.hand, r.seconds))
                } else progress.record(id, title, r)
            }
        }
        library.registerLessons(cacheDir)
        band.onStart = { player.stop() }
        band.riffLoader = { id ->
            if (id.startsWith("user_")) com.pianoorchestra.band.RiffStyle.parse(id, java.io.File(userRiffDir, id.removePrefix("user_") + ".json").readText())
            else com.pianoorchestra.band.RiffStyle.parse(id, assets.open("riffstyles/$id.json").bufferedReader().readText())
        }
        Thread { loadUserRiffs() }.start()
        Thread { for (e in riffIndex) band.riffTempo[e.id] = e.tempo }.start()
        loadSounds()
        updater.check(quiet = true)
    }

    private fun loadSounds() {
        Thread {
            try {
                val bytes = assets.open("sounds.sf2").use { it.readBytes() }
                val sf = SoundFont(bytes)
                val s = Synth(sf, audio.sampleRate)
                s.masterGain = prefs.masterVolume
                s.sequencer = com.pianoorchestra.audio.Sequencer { sy, f, r -> player.advance(sy, f, r); band.advance(sy, f, r) }
                s.sendOn(0xC0, echoChannel, prefs.echoProgram, 0)
                synth = s
                applyOutput()
                applyExternal()
                audio.start(s)
                _soundState.value = SoundState.READY
            } catch (e: Throwable) {
                Log.e("PianoOrchestra", "sons", e)
                _soundState.value = SoundState.ERROR
            }
        }.start()
    }

    /** L'orchestre par l'instrument branché (MIDI) plutôt que par la tablette, si c'est choisi et possible. */
    fun applyExternal() {
        val s = synth ?: return
        val want = prefs.externalSound && midi.canSend.value
        val now = s.external != null
        if (want == now) return
        s.allNotesOff()
        if (want) {
            s.silenceExternal { a, b, c -> midi.send(a, b, c) }
            s.external = { a, b, c -> midi.send(a, b, c) }
        } else {
            s.external?.let { s.silenceExternal(it) }
            s.external = null
        }
    }

    fun applyOutput() {
        val type = prefs.outputType
        audio.setOutputDevice(if (type < 0) null else audio.outputs().firstOrNull { it.type == type })
    }

    fun setEchoProgram(program: Int) {
        prefs.echoProgram = program
        synth?.sendOn(0xC0, echoChannel, program, 0)
    }

    fun setMasterVolume(v: Float) {
        prefs.masterVolume = v
        synth?.masterGain = v
    }

    /** Le dernier enregistrement gardé (pour l'annoncer à l'écran). */
    val lastSaved = MutableStateFlow<String?>(null)
    /** Captures d'écran automatiques : ouvrir le lecteur directement en « notes qui tombent ». */
    var demoFalling = false
    /** Captures d'écran : la main travaillée (0 les deux) et le plan « Apprendre » ouvert. */
    var demoHand = 0
    var demoLearn = false

    // ------------------------------------------------------------------ échange avec l'ordinateur
    data class ExchangeLog(val kind: com.pianoorchestra.exchange.ExchangeServer.Kind, val name: String, val from: String, val time: Long)
    val exchangeLog = MutableStateFlow<List<ExchangeLog>>(emptyList())
    /** Change quand des morceaux arrivent : les listes se relisent. */
    val libraryVersion = MutableStateFlow(0)
    private var multicastLock: android.net.wifi.WifiManager.MulticastLock? = null
    val exchange by lazy {
        com.pianoorchestra.exchange.ExchangeServer(
            com.pianoorchestra.exchange.FolderStore(library.songsDir),
            code = { prefs.exchangeCode },
            info = { mapOf("app" to "Piano Orchestra", "name" to getString(R.string.exchange_device_name),
                "version" to BuildConfig.VERSION_NAME) },
            page = { assets.open("exchange/index.html").use { it.readBytes() } },
            settings = { name, value ->
                when (name) {
                    "ai-key" -> { prefs.aiKey = value; prefs.aiEnabled = true; true }     // collée depuis le navigateur de l'ordinateur
                    else -> false
                }
            },
            onEvent = { e ->
                exchangeLog.value = (listOf(ExchangeLog(e.kind, e.name, e.from, System.currentTimeMillis())) + exchangeLog.value).take(60)
                if (e.kind == com.pianoorchestra.exchange.ExchangeServer.Kind.RECEIVED) {
                    if (e.name.endsWith(com.pianoorchestra.library.Lists.FILE)) lists.reload()     // ses listes, restaurées
                    if (e.name.endsWith(com.pianoorchestra.library.Progress.FILE)) progress.reload()
                    // un style Riffmaker (« 🎹 En faire un style ») : il rejoint le jeu libre
                    if (com.pianoorchestra.exchange.FolderStore.extension(e.name) == "json") importRiffStyle(java.io.File(library.songsDir, e.name))
                    libraryVersion.value++
                }
            })
    }

    // ------------------------------------------------------------------ le compositeur
    /** Le résultat d'une composition : le plan, et pourquoi l'IA en ligne n'a pas servi (s'il y a lieu). */
    class Composed(val plan: com.pianoorchestra.compose.Plan, val note: String?)

    val aiReady: Boolean get() = prefs.aiEnabled && prefs.aiKey.isNotBlank()

    /** Composer d'après une demande : l'IA en ligne si possible, sinon le compositeur de la tablette. Hors du fil principal. */
    fun compose(request: String, seed: Long = System.nanoTime()): Composed {
        if (aiReady) {
            try {
                return Composed(com.pianoorchestra.compose.OnlineComposer.compose(request, prefs.aiKey, prefs.aiFast), null)
            } catch (e: com.pianoorchestra.compose.OnlineComposer.Failure) {
                val offline = com.pianoorchestra.compose.Composer.compose(com.pianoorchestra.compose.Composer.read(request), seed)
                return Composed(offline, e.message)
            }
        }
        return Composed(com.pianoorchestra.compose.Composer.compose(com.pianoorchestra.compose.Composer.read(request), seed), null)
    }

    /** Modifier le morceau en cours. Null : la tablette n'a pas compris (sans IA). */
    fun modify(plan: com.pianoorchestra.compose.Plan, request: String): Composed? {
        if (aiReady) {
            try {
                return Composed(com.pianoorchestra.compose.OnlineComposer.modify(plan, request, prefs.aiKey, prefs.aiFast), null)
            } catch (e: com.pianoorchestra.compose.OnlineComposer.Failure) {
                return com.pianoorchestra.compose.Composer.modify(plan, request)?.let { Composed(it, e.message) }
            }
        }
        return com.pianoorchestra.compose.Composer.modify(plan, request)?.let { Composed(it, null) }
    }

    /**
     * La feuille de secours d'un morceau (PDF « accords + indications ») : rangée avec ses morceaux (elle la retrouve
     * dans la liste), puis proposée au partage — imprimante, e-mail, Drive… Hors du fil principal.
     */
    fun makeSheet(title: String, data: Pair<String, List<com.pianoorchestra.library.Sheet.Block>>, lang: String): SongLibrary.Entry? {
        val clean = title.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "Morceau" }
        val f = java.io.File(library.songsDir, "$clean - " + getString(R.string.sheet_file) + ".pdf")
        com.pianoorchestra.library.Sheet.write(f, title, data.first, data.second, lang, "Piano Orchestra · $clean")
        libraryVersion.value++
        return library.entryFor(f)
    }

    /** Garder un morceau composé dans « Mes morceaux » : le MIDI et sa grille. Renvoie l'identifiant à ouvrir. */
    fun saveComposition(plan: com.pianoorchestra.compose.Plan, midi: ByteArray, planJson: String): String {
        val name = library.saveNamed(midi, plan.title, "mid")
        runCatching { java.io.File(library.songsDir, "$name.plan.json").writeText(planJson) }
        libraryVersion.value++
        return "file:$name.mid"
    }

    fun startExchange(): Int {
        val port = exchange.start()
        if (multicastLock == null) runCatching {
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as android.net.wifi.WifiManager
            multicastLock = wifi.createMulticastLock("piano-orchestra").apply { setReferenceCounted(false); acquire() }
        }
        return port
    }

    fun stopExchange() {
        exchange.stop()
        runCatching { multicastLock?.release() }
        multicastLock = null
    }
    val recorder = FreeRecorder()

    private fun saveTake(bytes: ByteArray, title: String) {
        val prefix = getString(R.string.take_prefix)
        val name = library.saveRecording(bytes, "$prefix - $title")
        lastSaved.value = name
        // le bilan du même passage arrive juste avant ou juste après la prise : on les relie
        val now = System.currentTimeMillis()
        lastTake = Triple("file:$name.mid", name, now)
        val r = lastReport
        if (r != null && now - r.second < 8000) attach(r.first)
        else progress.attachTake(com.pianoorchestra.library.Progress.Take("file:$name.mid", name, now, -1, 0, currentEntry?.first ?: ""))
    }

    @Volatile private var lastTake: Triple<String, String, Long>? = null
    @Volatile private var lastReport: Pair<com.pianoorchestra.player.Report, Long>? = null

    private fun attach(r: com.pianoorchestra.player.Report) {
        val t = lastTake ?: return
        if (System.currentTimeMillis() - t.third > 8000) return
        progress.attachTake(com.pianoorchestra.library.Progress.Take(t.first, t.second, t.third, r.accuracy, r.stars, currentEntry?.first ?: ""))
    }

    /** Enregistrement libre (écran Clavier) : démarrer, arrêter et garder. */
    fun toggleFreeRecording() {
        if (recorder.active) {
            val bytes = recorder.stop() ?: return
            saveTake(bytes, getString(R.string.take_free))
        } else recorder.start()
    }

    /** Un morceau à ouvrir dès que possible (fichier reçu d'une autre application). */
    val pendingOpen = MutableStateFlow<String?>(null)

    /** La dernière idée enregistrée en jeu libre, et celle que le compositeur doit continuer en s'ouvrant. */
    val lastIdea = MutableStateFlow<com.pianoorchestra.compose.Idea?>(null)
    @Volatile var pendingIdea: com.pianoorchestra.compose.Idea? = null

    /** La suite de son idée : l'IA en ligne si possible (son idée reste intacte), sinon la tablette. Hors du fil principal. */
    fun continueIdea(idea: com.pianoorchestra.compose.Idea, lang: String, seed: Long = System.nanoTime()): Composed {
        if (aiReady) {
            try {
                val p = com.pianoorchestra.compose.OnlineComposer.continueIdea(com.pianoorchestra.compose.IdeaComposer.toJson(idea), lang == "ru", prefs.aiKey, prefs.aiFast)
                return Composed(com.pianoorchestra.compose.IdeaComposer.keep(p, idea).copy(
                    request = if (lang == "ru") "Продолжение моей идеи" else "La suite de mon idée", seed = seed), null)
            } catch (e: Exception) {
                return Composed(com.pianoorchestra.compose.IdeaComposer.compose(idea, seed, lang), e.message)
            }
        }
        return Composed(com.pianoorchestra.compose.IdeaComposer.compose(idea, seed, lang), null)
    }

    /** Jeu libre : enregistrer une composition (Bermet + le groupe), puis la garder avec sa grille d'accords. */
    fun toggleComposition() {
        if (band.state.value.recording) {
            band.stopRecording { comp ->
                if (comp == null) return@stopRecording
                lastIdea.value = comp.idea?.takeIf { it.bars >= 2 }
                val name = library.saveRecording(comp.midi, getString(R.string.composition_prefix))
                runCatching { java.io.File(library.songsDir, "$name.plan.json").writeText(comp.planJson) }
                libraryVersion.value++
                lastSaved.value = name
            }
        } else band.startRecording()
    }

    /** Le clavier à l'écran joue sur la tablette. */
    fun screenNoteOn(note: Int) {
        synth?.sendOn(0x90, echoChannel, note, 96)
        player.onLive(0x90, note, 96)
        band.onLive(0x90, note, 96)
        live.onMidi(0x90, note, 96)
    }
    fun screenNoteOff(note: Int) {
        synth?.sendOn(0x80, echoChannel, note, 0)
        player.onLive(0x80, note, 0)
        band.onLive(0x80, note, 0)
        live.onMidi(0x80, note, 0)
    }
}

/**
 * Un exercice tout réglé : quel morceau, quelle partie, où boucler, à quel tempo, avec ou sans attente.
 * [part] -1 : la partie choisie d'habitude.
 */
class Practice(
    val entryId: String,
    val start: Double = -1.0,
    val end: Double = -1.0,
    val tempo: Double = 1.0,
    val wait: Boolean = true,
    val part: Int = -1,
)
