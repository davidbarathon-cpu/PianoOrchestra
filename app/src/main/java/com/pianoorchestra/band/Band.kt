package com.pianoorchestra.band

import com.pianoorchestra.audio.Sequencer
import com.pianoorchestra.audio.Synth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Le groupe qui suit : Bermet joue des accords (main gauche), la batterie, la basse, l'accompagnement
 * et la nappe suivent, dans le style choisi. Comme un clavier arrangeur : démarrage au premier accord,
 * variation A/B avec un break, fin propre.
 */
class Band : Sequencer {

    enum class PartKind { DRUMS, BASS, COMP, PAD }

    data class State(
        val running: Boolean = false,
        val armed: Boolean = true,
        val chord: String? = null,
        val style: String = "pop",
        val variation: Int = 0,
        val bpm: Int = 104,
        val beat: Int = 0,
        val bar: Int = 0,
        val parts: Set<PartKind> = PartKind.entries.toSet(),
        val leftHandOnly: Boolean = true,
        val ending: Boolean = false,
        /** Le groupe change tout seul de façon de jouer toutes les 8 mesures. */
        val autoVary: Boolean = true,
        /** Le nombre de façons de jouer (grooves) du style. */
        val grooves: Int = 2,
        /** Une composition est en cours d'enregistrement (Bermet + le groupe). */
        val recording: Boolean = false,
        /** Durée de la prise en secondes. */
        val recordSeconds: Int = 0,
        /** Style Riffmaker : la partie qui joue (intro, A, B, C, D, fin) et celle qui vient. */
        val riffPart: String? = null,
        val riffNext: String? = null,
        /** Le style Riffmaker en cours de chargement. */
        val loading: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private val commands = ConcurrentLinkedQueue<(Synth) -> Unit>()
    private val live = ConcurrentLinkedQueue<IntArray>()

    // --- fil audio
    private var style = Style.byId("pop")

    // --- les styles de Riffmaker (chargés hors du fil audio)
    /** Charge un style Riffmaker par son identifiant (« blues_2 »). Fourni par l'application (fichiers de l'app). */
    @Volatile var riffLoader: ((String) -> RiffStyle?)? = null
    private var riff: RiffStyle? = null
    private var riffId: String? = null
    private var riffChannels = IntArray(0)
    private var riffPart = "A"
    private var riffNext: String? = null
    private var riffBar = 0                 // la mesure dans la partie en cours
    private var riffBreakFrom = -1          // le break joue à partir de ce pas de la mesure en cours
    private var riffStartIntro = false
    @Volatile private var loading = false
    private var bpm = style.bpm
    private var running = false
    private var armed = true
    private var variation = 0
    private var pendingVariation = -1
    private var fillFrom = -1
    private var endingRequested = false
    private var endingBar = -1
    private var crashNext = true
    private var parts = PartKind.entries.toMutableSet()
    private var leftHandOnly = true
    private var autoVary = true
    private var split = 60
    private val held = BooleanArray(128)
    private var chord: Chord? = null
    private var chordChanged = false

    private var clock = 0.0
    private var step = 0
    private var stepStart = 0.0
    private class Off(val time: Double, val channel: Int, val note: Int, val vel: Int = 80)
    private val offs = ArrayList<Off>()
    // des musiciens, pas des machines : les attaques un peu décalées attendent ici leur moment
    private class On(val time: Double, val channel: Int, val note: Int, val vel: Int, val len: Double)
    private val ons = ArrayList<On>()
    private val rnd = kotlin.random.Random(System.nanoTime())
    private val drift = DoubleArray(16)
    private val lastVoicing = HashMap<Int, List<Int>>()
    private val padNotes = ArrayList<Int>()
    private var arpIndex = 0
    private var lastPublishStep = -1

    // --- la composition en cours d'enregistrement (fil audio)
    private class Take(val bpm: Int, val beats: Int, val styleName: String, val programs: Map<Int, Int>, val names: Map<Int, String> = emptyMap()) {
        val events = HashMap<Int, ArrayList<com.pianoorchestra.player.MidiWriter.Event>>()
        val chords = ArrayList<Pair<Double, String>>()
        /** Style Riffmaker : le début de chaque partie jouée (intro, A, B…), pour découper le morceau. */
        val marks = ArrayList<Pair<Double, String>>()
        var t0 = -1.0
    }
    private var take: Take? = null
    private var eventTime = 0.0

    /** Ce qui sort du groupe passe par ici : joué, et noté si on enregistre. */
    private fun out(synth: Synth, status: Int, d1: Int, d2: Int) {
        synth.handle(status, d1, d2)
        take?.let { t ->
            t.events.getOrPut(status and 0x0F) { ArrayList() }.add(com.pianoorchestra.player.MidiWriter.Event(eventTime, status, d1, d2))
        }
    }

    /** Une composition finie : le MIDI (une piste par musicien) et sa grille d'accords pour l'app et Riffmaker. */
    class Composition(val midi: ByteArray, val planJson: String, val bars: Int, val idea: com.pianoorchestra.compose.Idea? = null)

    /** Commence à enregistrer : Bermet et tout le groupe, calés sur les mesures. */
    fun startRecording() = post {
        val r = riff
        val t = if (r != null) Take(bpm, 4, "riff:${r.id}",
            mapOf(0 to 0) + r.tracks.indices.associate { riffChannels[it] to r.tracks[it].program },
            r.tracks.indices.associate { riffChannels[it] to r.tracks[it].name })
        else Take(bpm, style.beats, style.id, mapOf(
            0 to 0, BASS_CH to style.bassProgram, COMP_CH to style.compProgram,
            PAD_CH to (if (style.padProgram >= 0) style.padProgram else 89), LAYER_CH to maxOf(style.layerProgram, 61)))
        if (running) {
            val stepDur = 60.0 / bpm / 4
            t.t0 = stepStart - (step % style.steps) * stepDur        // le début de la mesure en cours
            chord?.let { c -> t.chords.add(clock to c.name) }
            if (riff != null) t.marks.add(t.t0 to riffPart)
        }
        take = t
        publish()
    }

    /** Arrête l'enregistrement ; [done] reçoit la composition (ou null si rien n'a été joué), hors du fil audio. */
    fun stopRecording(done: (Composition?) -> Unit) = post {
        val t = take
        take = null
        publish()
        Thread { done(t?.let { build(it) }) }.start()
    }

    private fun build(t: Take): Composition? {
        if (t.events.values.none { l -> l.any { (it.status and 0xF0) == 0x90 } }) return null
        val t0 = if (t.t0 >= 0) t.t0 else t.events.values.flatten().minOf { it.time }
        val end = t.events.values.flatten().maxOf { it.time } - t0
        val names = mapOf(0 to "Bermet (piano)", 9 to "Batterie", BASS_CH to "Basse", COMP_CH to "Accompagnement", PAD_CH to "Nappe", LAYER_CH to "Cuivres") + t.names + (0 to "Bermet (piano)")
        val tracks = (listOf(0, 9) + t.events.keys.filter { it != 0 && it != 9 }.sorted()).mapNotNull { ch ->
            val ev = t.events[ch] ?: return@mapNotNull null
            if (ev.none { (it.status and 0xF0) == 0x90 }) return@mapNotNull null
            com.pianoorchestra.player.MidiWriter.Track(names[ch] ?: "Piste", ch, t.programs[ch] ?: 0,
                ev.map { com.pianoorchestra.player.MidiWriter.Event(it.time - t0, it.status, it.d1, it.d2) })
        }
        val midi = com.pianoorchestra.player.MidiWriter.write(tracks, "Composition", t.bpm.toDouble(), t.beats)
        // la grille : l'accord au début (et au milieu) de chaque mesure
        val barDur = 60.0 / t.bpm * t.beats
        val bars = maxOf(1, kotlin.math.ceil((end - 0.05) / barDur).toInt())
        fun chordAt(time: Double): String? = t.chords.lastOrNull { it.first - t0 <= time + 0.08 }?.second ?: t.chords.firstOrNull()?.second
        val grid = (0 until bars).map { b ->
            val a = chordAt(b * barDur)
            val m = chordAt(b * barDur + barDur / 2)
            when { a == null -> ""; m != null && m != a -> "$a $m"; else -> a }
        }
        // les parties : avec un style Riffmaker, celles qu'elle a jouées (Intro, Couplet = A, Pré-refrain = B,
        // Refrain = C, Pont = D, Fin), comme « Enregistrer ce que je joue » de Riffmaker ; sinon un seul couplet
        val cuts = ArrayList<Pair<Int, String>>()
        for ((time, part) in t.marks) {
            val b = maxOf(0, kotlin.math.round((time - t0) / barDur).toInt()).coerceAtMost(bars - 1)
            val type = SECTION_OF[part] ?: "couplet"
            if (cuts.isNotEmpty() && cuts.last().first == b) cuts[cuts.size - 1] = b to type
            else if (cuts.isEmpty() || cuts.last().second != type) cuts.add(b to type)
        }
        if (cuts.isEmpty()) cuts.add(0 to "couplet") else if (cuts.first().first > 0) cuts[0] = 0 to cuts.first().second
        val sections = cuts.mapIndexed { i, (b, type) ->
            val e = if (i + 1 < cuts.size) cuts[i + 1].first else bars
            Triple(type, e - b, grid.subList(b, maxOf(b, e)))
        }.filter { it.second > 0 }
        val plan = "{\"titre\":\"Composition\",\"tempo\":${t.bpm},\"style\":\"${t.styleName}\",\"source\":\"Piano Orchestra\"," +
            "\"sections\":[" + sections.joinToString(",") { (type, n, g) ->
                "{\"type\":\"$type\",\"mesures\":$n,\"accords\":[" + g.joinToString(",") { "\"" + it.replace("\"", "") + "\"" } + "]}"
            } + "]}"
        // son idée, pour « la suite de mon idée » : ses accords et les notes de sa main droite
        val mine = t.events[0].orEmpty().sortedBy { it.time }
        val open = HashMap<Int, Double>()
        val notes = ArrayList<Triple<Double, Double, Int>>()
        for (e in mine) {
            val k = e.status and 0xF0
            if (k == 0x90 && e.d2 > 0) open[e.d1] = e.time - t0
            else if (k == 0x80 || k == 0x90) open.remove(e.d1)?.let { s0 -> notes.add(Triple(s0, e.time - t0 - s0, e.d1)) }
        }
        for ((p, s0) in open) notes.add(Triple(s0, (end - s0).coerceAtLeast(0.1), p))     // encore tenues à l'arrêt
        val idea = com.pianoorchestra.compose.Idea.fromTake(t.styleName, t.bpm, t.beats, grid, notes, split)
        return Composition(midi, plan, bars, idea)
    }

    /** Appelé quand le groupe démarre (pour arrêter le lecteur de morceaux). */
    @Volatile var onStart: (() -> Unit)? = null

    fun setStyle(id: String) {
        if (id.startsWith("riff:")) {
            // un style Riffmaker : lu dans les fichiers de l'app (hors du fil audio), puis confié au groupe
            val rid = id.removePrefix("riff:")
            loading = true
            post { publish() }
            Thread {
                val st = runCatching { riffLoader?.invoke(rid) }.getOrNull()
                loading = false
                post { synth ->
                    if (st == null) { publish(); return@post }
                    if (running) for (ch in riffChannels) out(synth, 0xB0 or ch, 123, 0)
                    riff = st
                    riffId = rid
                    riffChannels = channelsFor(st)
                    style = Style.byId("pop")
                    bpm = riffTempo[rid] ?: bpm
                    if (running) { setupPrograms(synth); riffNext = riffPart; riffBreakFrom = (step % 16) + 1 }
                    publish()
                }
            }.start()
            return
        }
        post { synth ->
            if (riff != null && running) for (ch in riffChannels) out(synth, 0xB0 or ch, 123, 0)
            riff = null
            riffId = null
            style = Style.byId(id)
            bpm = style.bpm
            variation = 0
            if (running) setupPrograms(synth)
            publish()
        }
    }

    /** Les tempos des styles Riffmaker (de l'index), pour régler le tempo au choix du style. */
    val riffTempo = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /**
     * Les parties du style Riffmaker : « intro », « A » à « D », « break », « fin ». En jeu, le changement se fait à la
     * mesure suivante et le break joue le reste de la mesure en cours (comme sur un clavier arrangeur).
     */
    fun riffPart(p: String) = post {
        val r = riff ?: return@post
        if (!running) {
            when (p) {
                "intro" -> riffStartIntro = !riffStartIntro
                "break", "fin" -> {}
                else -> if (r.parts.containsKey(p)) { riffPart = p; riffStartIntro = false }
            }
            publish(); return@post
        }
        val s = step % 16
        when (p) {
            "break" -> riffBreakFrom = s + 1
            "fin" -> { riffNext = "fin"; if (riffPart != "fin") riffBreakFrom = s + 1 }
            "intro" -> riffNext = "intro"
            else -> if (r.parts.containsKey(p) && (p != riffPart || riffNext != null)) { riffNext = p; riffBreakFrom = s + 1 }
        }
        publish()
    }

    /** Un canal pour chaque instrument du style (la batterie sur le 10), jamais le 1 (le piano de Bermet). */
    private fun channelsFor(st: RiffStyle): IntArray {
        val free = ArrayDeque(listOf(BASS_CH, COMP_CH, PAD_CH, LAYER_CH, 14, 15, 1, 2, 3, 4, 5, 6, 7, 8))
        return IntArray(st.tracks.size) { i -> if (st.tracks[i].kind == RiffStyle.Kind.DRUMS) 9 else (free.removeFirstOrNull() ?: 15) }
    }
    fun setTempo(value: Int) = post { bpm = value.coerceIn(40, 240); publish() }
    fun setArmed(on: Boolean) = post { armed = on; publish() }
    fun setLeftHandOnly(on: Boolean) = post { leftHandOnly = on; publish() }
    fun setPart(kind: PartKind, on: Boolean) = post { synth ->
        if (on) parts.add(kind) else { parts.remove(kind); if (kind == PartKind.PAD) releasePad(synth) }
        publish()
    }
    fun startStop() = post { synth -> if (running) stopNow(synth) else startNow(synth) }
    /** Le style Riffmaker en cours (pour l'écran : les parties qu'il a). */
    val currentRiff: RiffStyle? get() = riff
    fun stop() = post { synth -> stopNow(synth) }
    /** La façon de jouer suivante (A, B, C…), avec un break de batterie pour y entrer. */
    fun variation() {
        val r = riff
        if (r != null) {
            // style Riffmaker : la partie principale suivante (A, B, C, D)
            val mains = listOf("A", "B", "C", "D").filter { r.parts.containsKey(it) }
            val cur = riffNext?.takeIf { it in mains } ?: riffMain
            riffPart(mains[(mains.indexOf(cur) + 1) % mains.size])
            return
        }
        post { nextVariation(); publish() }
    }
    fun setAutoVary(on: Boolean) = post { autoVary = on; publish() }
    private fun nextVariation() {
        val next = (variation + 1) % style.drums.size
        if (running) { pendingVariation = next; fillFrom = maxOf(step % style.steps, style.steps / 2) } else variation = next
    }
    fun ending() {
        if (riff != null) { riffPart("fin"); return }
        post { if (running) endingRequested = true; publish() }
    }

    /** Les notes jouées (piano ou clavier à l'écran). */
    fun onLive(status: Int, d1: Int, d2: Int) {
        if ((status and 0x0F) == 9) return
        val kind = status and 0xF0
        if (kind == 0x90 || kind == 0x80 || (kind == 0xB0 && d1 == 64)) live.add(intArrayOf(status, d1, d2))
    }

    private fun post(cmd: (Synth) -> Unit) { commands.add(cmd) }

    override fun advance(synth: Synth, frames: Int, sampleRate: Int) {
        while (true) {
            val c = commands.poll() ?: break
            c(synth)
        }
        var noteOn = false
        eventTime = clock
        while (true) {
            val m = live.poll() ?: break
            take?.let { t ->      // ce que joue Bermet : piste 1, son de piano
                t.events.getOrPut(0) { ArrayList() }.add(com.pianoorchestra.player.MidiWriter.Event(clock, (m[0] and 0xF0), m[1], m[2]))
            }
            if ((m[0] and 0xF0) == 0xB0) continue
            val on = (m[0] and 0xF0) == 0x90 && m[2] > 0
            held[m[1]] = on
            if (on && (!leftHandOnly || m[1] < split)) noteOn = true
        }
        if (noteOn) {
            val notes = (0 until 128).filter { held[it] && (!leftHandOnly || it < split) }
            val c = ChordDetector.detect(notes)
            if (c != null && c != chord) {
                chord = c
                chordChanged = true
                take?.chords?.add(clock to c.name)
                publish()
            }
            if (!running && armed && c != null) startNow(synth)
        }
        if (!running) return

        if (chordChanged) {
            chordChanged = false
            chord?.let { followChord(synth, it) }
            if (riff == null && PartKind.PAD in parts && style.padProgram >= 0) playPad(synth)
        }
        val tEnd = clock + frames.toDouble() / sampleRate
        curEnd = tEnd
        val stepDur = 60.0 / bpm / 4
        while (true) {
            val swingOff = if (riff == null && style.swing && step % 4 == 2) stepDur * 0.33 else 0.0
            if (stepStart + swingOff >= tEnd) break
            doStep(synth, stepStart + swingOff)
            if (!running) break
            step++
            stepStart += stepDur
        }
        // attaques un peu décalées (le « feel »)
        if (ons.isNotEmpty()) {
            val it = ons.iterator()
            while (it.hasNext()) {
                val o = it.next()
                if (o.time < tEnd) { eventTime = o.time; out(synth, 0x90 or o.channel, o.note, o.vel); offs.add(Off(o.time + o.len, o.channel, o.note, o.vel)); it.remove() }
            }
        }
        // fins de notes
        if (offs.isNotEmpty()) {
            val it = offs.iterator()
            while (it.hasNext()) {
                val o = it.next()
                if (o.time < tEnd) { eventTime = o.time; out(synth, 0x80 or o.channel, o.note, 0); it.remove() }
            }
        }
        clock = tEnd
        if (step != lastPublishStep && step % 4 == 0) { lastPublishStep = step; publish() }
    }

    private fun doStep(synth: Synth, time: Double) {
        eventTime = time
        // le point du temps, affiché quand on l'entend (pas quand il est calculé, un peu avant)
        val inBar = step % (if (riff != null) 16 else style.steps)
        if (inBar % 4 == 0) pulse(inBar / 4, time)
        riff?.let { riffStep(synth, it, time); return }
        val c = chord ?: Chord(0, intArrayOf(0, 4, 7), "")
        val n = style.steps
        val s = step % n
        val bar = step / n
        val stepDur = 60.0 / bpm / 4

        if (s == 0) {
            if (pendingVariation >= 0) { variation = pendingVariation; pendingVariation = -1; fillFrom = -1; crashNext = true }
            if (endingBar >= 0 && bar > endingBar) { stopNow(synth); return }
            if (endingRequested) {
                endingRequested = false
                endingBar = bar
                // la fin : un dernier accord tenu, cymbale et grosse caisse
                if (PartKind.DRUMS in parts) { hit(synth, 9, Style.CRASH, 115, 8.0); hit(synth, 9, Style.KICK, 115, 0.5) }
                if (PartKind.BASS in parts) note(synth, BASS_CH, bassNote(c, 'R', bar), 105, time, stepDur * n)
                if (PartKind.COMP in parts) for (v in voicing(c, 55)) note(synth, COMP_CH, v, 85, time, stepDur * n)
                publish()
                return
            }
            if (crashNext && PartKind.DRUMS in parts) { hit(synth, 9, Style.CRASH, 100, 3.0); crashNext = false }
            publish()
        }
        // le groupe varie tout seul : un break à la fin de chaque bloc de 8 mesures, puis une autre façon de jouer
        if (autoVary && pendingVariation < 0 && bar % 8 == 7 && s == n / 2 && style.drums.size > 1) {
            // une autre façon de jouer, au hasard, comme le batteur de Riffmaker
            var next = rnd.nextInt(style.drums.size - 1)
            if (next >= variation) next++
            pendingVariation = next
            fillFrom = s
        }
        if (endingBar >= 0) return

        // batterie (avec un break quand la variation change)
        if (PartKind.DRUMS in parts) {
            if (fillFrom >= 0 && s >= fillFrom && pendingVariation >= 0) {
                val toms = intArrayOf(50, 48, 47, 45, 43, 41)
                val k = s - fillFrom
                hit(synth, 9, if (k % 2 == 0) Style.SNARE else toms[(k / 2) % toms.size], 80 + k * 4, 0.3)
                if (s == 0 || k == 0) hit(synth, 9, Style.KICK, 100, 0.3)
            } else {
                for ((inst, pat) in style.drumsAt(variation)) {
                    if (s >= pat.length) continue
                    var vel = when (pat[s]) { 'X' -> 120; 'x' -> 92; 'o' -> 55; else -> 0 }
                    if (vel == 0) continue
                    // temps forts appuyés, charleston qui respire, caisse claire un peu derrière dans les styles posés
                    val onBeat = s % 4 == 0
                    if (inst == Style.HAT || inst == Style.RIDE || inst == Style.PEDAL_HAT) vel += if (onBeat) 4 else -6
                    if (inst == Style.KICK && s == 0) vel += 6
                    val behind = if ((inst == Style.SNARE || inst == Style.RIM) && style.id in setOf("ballade", "bossa", "jazz", "valse", "gospel", "soul", "blues", "folk")) 0.008 else 0.0
                    note(synth, 9, inst, vel, time + behind, 0.3)
                }
            }
        }
        // basse
        if (PartKind.BASS in parts) {
            for ((st, deg, len) in style.bassAt(variation)) if (st == s) {
                note(synth, BASS_CH, bassNote(c, deg, bar), if (st == 0) 106 else 98, time, stepDur * len * 0.92)
            }
        }
        // accompagnement
        if (PartKind.COMP in parts) {
            for ((st, len) in style.compAt(variation)) if (st == s) {
                val dur = stepDur * len * 0.9
                when (style.compMode) {
                    Style.CompMode.CHORD -> {
                        // accords enchaînés au plus près, égrenés à peine, la note du dessus chantée
                        val vs = led(COMP_CH, c, 55)
                        val guitar = style.compProgram in 24..31
                        val up = guitar && s % 4 != 0
                        val order = if (up) vs.reversed().dropLast(1) else vs
                        order.forEachIndexed { i, v ->
                            val accent = if (v == vs.last()) 6 else if (v != vs.first()) -5 else 0
                            note(synth, COMP_CH, v, 78 + accent - (if (up) 12 else 0), time + i * (if (guitar) 0.008 else 0.004), dur)
                        }
                    }
                    Style.CompMode.ARPEGGIO -> {
                        val v = led(COMP_CH, c, 55)
                        val line = v + v.map { it + 12 }
                        val k = (s / 2) % (line.size)
                        note(synth, COMP_CH, line[if (k < line.size) k else 0], 72, time, stepDur * 4)
                    }
                    Style.CompMode.POWER -> {
                        val r = 40 + Math.floorMod(c.root - 4, 12)
                        intArrayOf(r, r + 7, r + 12).forEachIndexed { i, v -> note(synth, COMP_CH, v, 82, time + i * 0.004, dur) }
                    }
                }
            }
        }
        // la couche de cuivres (ou de cors) dans les façons de jouer fortes
        if (PartKind.COMP in parts && style.layerProgram >= 0 && variation in style.loud) {
            for ((st, len) in style.layer) if (st == s) {
                val vs = led(LAYER_CH, c, 62)
                vs.forEachIndexed { i, v -> note(synth, LAYER_CH, v, 84, time + i * 0.003, stepDur * len * 0.85) }
            }
        }
        // nappe : tenue tant que l'accord ne change pas
        if (PartKind.PAD in parts && style.padProgram >= 0 && s == 0 && padNotes.isEmpty()) playPad(synth)
    }

    /** Un pas (double croche) d'un style Riffmaker : les notes de la mesure qui tombent dans ce pas, sur l'accord joué. */
    private fun riffStep(synth: Synth, r: RiffStyle, time: Double) {
        val s = step % 16
        if (s == 0) {
            if (step > 0) riffBar++
            // la fin jouée jusqu'au bout (plus une mesure pour laisser sonner) : le groupe s'arrête
            val cur = r.parts[riffPart]
            if (riffPart == "fin" && cur != null && riffBar >= cur.bars + 1) { stopNow(synth); return }
            if (riffPart == "fin" && cur != null && riffBar >= cur.bars) { publish(); return }
            // l'intro finie : la partie choisie
            if (riffPart == "intro" && cur != null && riffBar >= cur.bars && riffNext == null) riffNext = riffMain
            val next = riffNext
            if (next != null) {
                riffPart = if (r.parts.containsKey(next)) next else "A"
                if (riffPart != "intro" && riffPart != "fin") riffMain = riffPart
                riffNext = null
                riffBar = 0
            }
            riffBreakFrom = -1
            if (riffBar == 0) take?.marks?.add(time to riffPart)
            // tout seul : un break à la dernière mesure de chaque bloc de 8
            if (autoVary && riffPart in MAINS && riffBar % 8 == 7) riffBreakFrom = 0
            publish()
        }
        if (riffPart == "fin" && (r.parts["fin"]?.let { riffBar >= it.bars } == true)) return
        val p = r.parts[riffPart] ?: r.parts["A"] ?: return
        val tps = r.ticksPerBar / 16
        val tick = 60.0 / bpm / 4 / tps
        val c = chord ?: Chord(0, intArrayOf(0, 4, 7), "")
        val useBreak = riffBreakFrom in 0..s && p.brk != null && riffPart != "fin" && riffPart != "intro"
        val (notes, off) = if (useBreak) (p.brk!! to 0) else r.barOf(p, riffBar)
        val from = off + s * tps
        val to = from + tps
        var i = 0
        while (i < notes.size) {
            val d = notes[i + 1]
            if (d >= from && d < to) {
                val tr = r.tracks[notes[i]]
                val kind = when (tr.kind) { RiffStyle.Kind.DRUMS -> PartKind.DRUMS; RiffStyle.Kind.BASS -> PartKind.BASS; RiffStyle.Kind.PAD -> PartKind.PAD; else -> PartKind.COMP }
                if (kind in parts) {
                    val h = RiffStyle.realize(notes[i + 4], notes[i + 5], notes[i + 6], c, tr.low, tr.high)
                    val at = time + (d - from) * tick
                    val len = (notes[i + 2] * tick).coerceAtLeast(0.03)
                    val ch = riffChannels[notes[i]]
                    if (at <= clock) { eventTime = at; out(synth, 0x90 or ch, h, notes[i + 3].coerceIn(1, 127)); offs.add(Off(at + len, ch, h, notes[i + 3].coerceIn(1, 127))) }
                    else ons.add(On(at, ch, h, notes[i + 3].coerceIn(1, 127), len))
                }
            }
            i += RiffStyle.NOTE
        }
    }

    private var riffMain = "A"

    private fun bassNote(c: Chord, deg: Char, bar: Int): Int {
        val root = 36 + c.root
        val third = if (c.isMinor) 3 else 4
        val fifth = if (6 in c.intervals && 7 !in c.intervals) 6 else if (8 in c.intervals) 8 else 7
        val n = when (deg) {
            '3' -> root + third
            '5' -> root + fifth
            '8' -> root + 12
            'A' -> if (bar % 2 == 0) root else root + fifth - 12
            'C' -> root - 1
            '2' -> root + 2
            '6' -> root + if (c.isMinor) 8 else 9
            '7' -> root + if (11 in c.intervals) 11 else 10
            else -> root
        }
        return if (n > 50) n - 12 else if (n < 28) n + 12 else n
    }

    /** Les notes de l'accord rangées dans une octave à partir de [low] (renversement le plus proche). */
    private fun voicing(c: Chord, low: Int): List<Int> =
        c.intervals.map { iv -> low + Math.floorMod(c.root + iv - low, 12) }.distinct().sorted()

    private fun playPad(synth: Synth) {
        releasePad(synth)
        val c = chord ?: return
        for (v in led(PAD_CH, c, 60)) {
            out(synth, 0x90 or PAD_CH, v, 62)
            padNotes.add(v)
        }
    }

    private fun releasePad(synth: Synth) {
        for (v in padNotes) out(synth, 0x80 or PAD_CH, v, 0)
        padNotes.clear()
    }

    private fun hit(synth: Synth, ch: Int, n: Int, vel: Int, len: Double) {
        out(synth, 0x90 or ch, n, vel.coerceIn(1, 127))
        offs.add(Off(clock + len, ch, n))
    }

    /**
     * Une note jouée comme par un musicien : une force jamais tout à fait la même, et une petite dérive lente
     * du placement (quelques millisecondes), propre à chaque musicien. Les attaques en retard attendent dans [ons].
     */
    private fun note(synth: Synth, ch: Int, n: Int, vel: Int, time: Double, len: Double) {
        drift[ch] = (drift[ch] * 0.9 + (rnd.nextDouble() * 2 - 1) * 0.0015).coerceIn(-0.006, 0.008)
        val v = (vel + rnd.nextInt(-5, 6)).coerceIn(1, 127)
        val at = time + drift[ch].coerceAtLeast(0.0) + (if (ch == PAD_CH) 0.006 else 0.0)
        if (at <= clock) {
            out(synth, 0x90 or ch, n, v)
            offs.add(Off(at + len, ch, n, v))
        } else ons.add(On(at, ch, n, v, len))
    }

    /** L'accord le plus proche du précédent (les voix bougent peu), comme un pianiste. */
    private fun led(ch: Int, c: Chord, low: Int): List<Int> {
        val prev = lastVoicing[ch]
        val cands = (-7..7).map { off -> c.intervals.map { iv -> low + off + Math.floorMod(c.root + iv - (low + off), 12) }.distinct().sorted() }
        val best = if (prev == null) cands[7] else cands.minByOrNull { cand ->
            cand.sumOf { n -> prev.minOf { kotlin.math.abs(it - n) } } + kotlin.math.abs(cand.first() - low) / 2
        }!!
        lastVoicing[ch] = best
        return best
    }

    private fun setupPrograms(synth: Synth) {
        val r = riff
        if (r != null) {
            r.tracks.forEachIndexed { i, t ->
                val ch = riffChannels[i]
                if (ch != 9) out(synth, 0xC0 or ch, t.program, 0)
                out(synth, 0xB0 or ch, 7, if (ch == 9) 100 else 96)
                out(synth, 0xB0 or ch, 11, 127)
                out(synth, 0xB0 or ch, 10, 64)
                synth.channelMix[ch] = 1f
            }
            return
        }
        out(synth, 0xC0 or BASS_CH, style.bassProgram, 0)
        out(synth, 0xC0 or COMP_CH, style.compProgram, 0)
        if (style.padProgram >= 0) out(synth, 0xC0 or PAD_CH, style.padProgram, 0)
        if (style.layerProgram >= 0) out(synth, 0xC0 or LAYER_CH, style.layerProgram, 0)
        out(synth, 0xB0 or LAYER_CH, 7, 78)
        out(synth, 0xB0 or 9, 7, 100)
        out(synth, 0xB0 or BASS_CH, 7, 108)
        out(synth, 0xB0 or COMP_CH, 7, if (style.compMode == Style.CompMode.POWER) 80 else 92)
        out(synth, 0xB0 or PAD_CH, 7, 66)
        for (ch in intArrayOf(9, BASS_CH, COMP_CH, PAD_CH, LAYER_CH)) {
            out(synth, 0xB0 or ch, 11, 127)
            out(synth, 0xB0 or ch, 10, 64)
            synth.channelMix[ch] = 1f
        }
    }

    private fun startNow(synth: Synth) {
        onStart?.let { cb -> Thread { cb() }.start() }
        eventTime = clock
        setupPrograms(synth)
        running = true
        step = 0
        stepStart = clock + 0.02
        crashNext = true
        endingBar = -1
        endingRequested = false
        pendingVariation = -1
        fillFrom = -1
        arpIndex = 0
        if (chord == null) chord = Chord(0, intArrayOf(0, 4, 7), "")
        chordChanged = true
        // style Riffmaker : on part sur l'intro si elle est demandée, sinon sur la partie choisie
        riffBar = 0
        riffBreakFrom = -1
        riffMain = if (riffPart in MAINS) riffPart else "A"
        riffNext = null
        riffPart = if (riffStartIntro && riff?.parts?.containsKey("intro") == true) "intro" else riffMain
        riffStartIntro = false
        take?.let { t -> if (t.t0 < 0) t.t0 = stepStart; if (t.chords.isEmpty()) chord?.let { t.chords.add(stepStart to it.name) } }
        publish()
    }

    private fun stopNow(synth: Synth) {
        running = false
        pulse(-1, clock)
        releasePad(synth)
        ons.clear()
        lastVoicing.clear()
        for (o in offs) out(synth, 0x80 or o.channel, o.note, 0)
        offs.clear()
        for (ch in intArrayOf(BASS_CH, COMP_CH, PAD_CH)) out(synth, 0xB0 or ch, 123, 0)
        for (ch in riffChannels) out(synth, 0xB0 or ch, 123, 0)
        if (riffPart == "fin" || riffPart == "intro") riffPart = riffMain
        riffNext = null
        endingBar = -1
        publish()
    }

    /**
     * L'accord change : comme un clavier arrangeur, les notes de l'accompagnement qui tiennent encore passent tout de
     * suite sur le nouvel accord (la basse sur la nouvelle fondamentale), au lieu d'attendre leur prochaine attaque.
     */
    private fun followChord(synth: Synth, c: Chord) {
        val pcs = c.intervals.map { Math.floorMod(c.root + it, 12) }.toSet()
        fun target(n: Int, bass: Boolean): Int {
            val ok = if (bass) setOf(Math.floorMod(c.root, 12)) else pcs
            return (0..6).flatMap { listOf(n - it, n + it) }.first { Math.floorMod(it, 12) in ok }
        }
        val now = clock
        val moved = ArrayList<Off>()
        val it = offs.iterator()
        while (it.hasNext()) {
            val o = it.next()
            if (o.channel == 9 || o.channel == PAD_CH && riff == null) continue     // batterie ; la nappe a déjà suivi
            if (o.time - now < 0.12 || Math.floorMod(o.note, 12) in pcs) continue   // elle finit, ou elle va déjà
            val bass = o.channel == BASS_CH || o.note < 48
            val n = target(o.note, bass)
            eventTime = now
            out(synth, 0x80 or o.channel, o.note, 0)
            it.remove()
            if (offs.any { x -> x.channel == o.channel && x.note == n } || moved.any { x -> x.channel == o.channel && x.note == n }) continue
            out(synth, 0x90 or o.channel, n, (o.vel * 0.85).toInt().coerceIn(1, 127))
            moved.add(Off(o.time, o.channel, n, o.vel))
        }
        offs.addAll(moved)
        // les attaques déjà prévues (quelques millisecondes plus tard) suivent aussi
        for (i in ons.indices) {
            val o = ons[i]
            if (o.channel != 9 && Math.floorMod(o.note, 12) !in pcs) ons[i] = On(o.time, o.channel, target(o.note, o.channel == BASS_CH || o.note < 48), o.vel, o.len)
        }
    }

    /** Le temps de la mesure qu'on entend : le point qui s'allume sous l'accord (-1 : arrêté). */
    private val _pulse = MutableStateFlow(-1)
    val pulse: StateFlow<Int> = _pulse
    private var curEnd = 0.0
    /** Fourni par l'application : afficher ce temps dans [delayMs] (le temps que le son sorte du haut-parleur). */
    @Volatile var onPulse: ((Int, Long) -> Unit)? = null
    /** Le retard du son (secondes) : du calcul de la note à sa sortie du haut-parleur. */
    @Volatile var latency: () -> Double = { 0.0 }
    fun showPulse(beat: Int) { _pulse.value = beat }
    private fun pulse(beat: Int, time: Double) {
        val delay = ((latency() - (curEnd - time)) * 1000).toLong().coerceAtLeast(0)
        val cb = onPulse
        if (cb == null) _pulse.value = beat else cb(beat, delay)
    }

    private fun publish() {
        val n = style.steps
        _state.value = State(
            running = running, armed = armed, chord = chord?.name, style = style.id,
            variation = if (pendingVariation >= 0) pendingVariation else variation, bpm = bpm,
            beat = (step % n) / 4, bar = step / n, parts = parts.toSet(), leftHandOnly = leftHandOnly,
            ending = endingRequested || endingBar >= 0 || (riff != null && (riffNext == "fin" || riffPart == "fin")), autoVary = autoVary, grooves = style.drums.size,
            recording = take != null,
            recordSeconds = take?.let { t -> if (t.t0 >= 0) (clock - t.t0).coerceAtLeast(0.0).toInt() else 0 } ?: 0,
            riffPart = if (riff != null) (if (!running && riffStartIntro) "intro" else riffPart) else null,
            riffNext = if (riff != null) riffNext else null,
            loading = loading,
        ).let { if (riffId != null) it.copy(style = "riff:$riffId") else it }
    }

    companion object {
        const val BASS_CH = 10
        const val COMP_CH = 11
        const val PAD_CH = 12
        const val LAYER_CH = 13
        private val MAINS = setOf("A", "B", "C", "D")
        /** Les parties d'un style et les sections d'un morceau (celles de Riffmaker). */
        private val SECTION_OF = mapOf("intro" to "intro", "A" to "couplet", "B" to "prerefrain", "C" to "refrain", "D" to "pont", "fin" to "outro")
    }
}
