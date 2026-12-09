package com.pianoorchestra.compose

import com.pianoorchestra.band.Chord
import com.pianoorchestra.band.ChordName
import com.pianoorchestra.band.Style
import com.pianoorchestra.player.MidiWriter
import kotlin.random.Random

/**
 * L'arrangeur : joue le plan avec le groupe de la tablette (les mêmes styles que le jeu libre) et écrit
 * un fichier MIDI complet — mélodie, piano, basse, batterie, nappe — avec les parties en marqueurs.
 * La mélodie, si l'IA en ligne ne l'a pas écrite, est inventée ici : des motifs de deux mesures, les notes de
 * l'accord sur les temps forts, des pas de gamme entre les deux ; un couplet revient avec la même mélodie.
 */
object Arranger {

    class Result(val midi: ByteArray, val planJson: String, val seconds: Double)

    private const val MEL = 0; private const val PIANO = 1; private const val BASS = 2; private const val PAD = 3
    private const val GTR = 4; private const val LAYER = 5; private const val DRUMS = 9

    fun render(plan: Plan): Result {
        val style = Style.byId(plan.style)
        val beats = style.beats
        val beat = 60.0 / plan.tempo
        val stepDur = beat / 4
        // les notes écrites ; les musiciens les « jouent » ensuite (Feel)
        val written = ArrayList<Feel.N>()
        var curEnergy = 2
        var curPart = 0
        var curBar = 0.0
        fun on(ch: Int, t: Double, n: Int, v: Int, len: Double) {
            if (n !in 0..127) return
            written.add(Feel.N(ch, t, n, v.coerceIn(1, 127), len.coerceAtLeast(0.03), curEnergy, ((t - curBar) / beat).coerceAtLeast(0.0), curPart))
        }
        // les accords enchaînés au plus près (voix qui bougent peu), avec des couleurs selon le style
        val lastVoicing = HashMap<Int, List<Int>>()
        fun led(ch: Int, c: Chord, low: Int, color: Boolean): List<Int> {
            val base = colored(c, plan, color)
            val prev = lastVoicing[ch]
            val cands = (-7..7).map { off -> base.map { iv -> low + off + Math.floorMod(c.root + iv - (low + off), 12) }.distinct().sorted() }
            val best = if (prev == null) cands[7] else cands.minByOrNull { cand ->
                cand.sumOf { n -> prev.minOf { kotlin.math.abs(it - n) } } + kotlin.math.abs(cand.first() - low) / 2
            }!!
            lastVoicing[ch] = best
            return best
        }
        // la façon de jouer de chaque musicien, tirée au sort pour chaque type de partie (repris de Riffmaker)
        fun jeu(part: Plan.Part, who: Int) = Random(plan.seed * 131 + part.type.hashCode() * 7 + who).nextInt(3)
        val pianoIsComp = style.compProgram in 0..7
        val markers = ArrayList<Pair<Double, String>>()
        var bar0 = 0
        val scale = if (plan.minor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val mels = melodies(plan)
        // pour l'orchestre (cordes, réponses, violoncelle) : les mesures jouées et la mélodie en secondes
        val orchBars = ArrayList<Orchestra.Bar>()
        val orchMel = ArrayList<Orchestra.Mel>()

        plan.parts.forEachIndexed { pi, part ->
            val t0 = bar0 * beats * beat
            curEnergy = part.energy
            curPart = pi
            markers.add(t0 to part.name)
            val bassJeu = jeu(part, 1)
            val compJeu = jeu(part, 2)
            val drumJeu = jeu(part, 3)
            val next = plan.parts.getOrNull(pi + 1)
            // la façon de jouer de la batterie : un groove calme ou fort du style, tiré au sort pour ce type de partie
            val loudPart = part.energy >= 3
            val pool = if (loudPart) style.loudGrooves else style.calmGrooves
            val variation = pool[drumJeu % pool.size]
            val bassIdx = bassJeu + (if (loudPart) 1 else 0)
            val compIdx = compJeu + (if (loudPart) 1 else 0)
            for (b in 0 until part.bars) {
                val barStart = t0 + b * beats * beat
                curBar = barStart
                val names = (part.chords.getOrNull(b) ?: "").split(' ').filter { it.isNotBlank() }
                val chords = names.mapNotNull { ChordName.parse(it) }.ifEmpty { listOf(Chord(plan.key, if (plan.minor) intArrayOf(0, 3, 7) else intArrayOf(0, 4, 7), "") to null) }
                fun chordAtStep(s: Int) = chords[(s * chords.size) / style.steps]
                orchBars.add(Orchestra.Bar(barStart, pi, chords.map { it.first }))
                val lastBar = b == part.bars - 1
                val fill = lastBar && next != null && next.energy >= part.energy && part.drums && part.energy >= 2
                for (s in 0 until style.steps) {
                    val swing = if (style.swing && s % 4 == 2) stepDur * 0.33 else 0.0
                    val t = barStart + s * stepDur + swing
                    val (c, slashBass) = chordAtStep(s)
                    // batterie
                    if (part.drums) {
                        if (fill && s >= style.steps - 4) {
                            val toms = intArrayOf(50, 48, 45, 43)
                            on(DRUMS, t, if (s % 2 == 0) Style.SNARE else toms[(s / 2) % toms.size], 80 + (s % 4) * 8, 0.2)
                        } else if (part.energy == 1) {
                            if (s == 0) on(DRUMS, t, Style.KICK, 70, 0.2)
                            if (s % 4 == 0) on(DRUMS, t, if (plan.style == "jazz") Style.RIDE else Style.HAT, 45, 0.2)
                        } else {
                            for ((inst, pat) in style.drumsAt(variation)) {
                                if (s >= pat.length) continue
                                val vel = when (pat[s]) { 'X' -> 118; 'x' -> 90; 'o' -> 55; else -> 0 }
                                if (vel > 0) on(DRUMS, t, inst, vel - (3 - part.energy) * 8, 0.2)
                            }
                        }
                        if (s == 0 && b == 0 && part.energy >= 3) on(DRUMS, t, Style.CRASH, 105, 2.0)
                    }
                    // basse
                    if (part.bass) {
                        if (part.energy == 1) {
                            if (s == 0 || (chords.size > 1 && s == style.steps / 2)) on(BASS, t, bassNote(c, slashBass, 'R', b), 85, beat * beats / chords.size * 0.95)
                        } else if (bassJeu == 2 && beats == 4) {
                            // la basse se cale sur la grosse caisse
                            val kick = style.drumsAt(variation)[Style.KICK] ?: ""
                            if (s < kick.length && kick[s] != '.') {
                                var len = 1
                                while (s + len < style.steps && (s + len >= kick.length || kick[s + len] == '.') && len < 8) len++
                                on(BASS, t, bassNote(c, slashBass, if (s == 0) 'R' else if (s >= 8) '5' else 'R', b), 92 + part.energy * 4, stepDur * len * 0.9)
                            }
                        } else for ((st, deg, len) in style.bassAt(bassIdx)) if (st == s) {
                            on(BASS, t, bassNote(c, slashBass, deg, b), 92 + part.energy * 4, stepDur * len * 0.92)
                        }
                    }
                    // accompagnement (piano, ou guitare pour le rock et la bossa)
                    if (part.comp) {
                        val ch = if (pianoIsComp) PIANO else GTR
                        if (part.energy == 1 && style.compMode != Style.CompMode.ARPEGGIO) {
                            if (s == 0 || (chords.size > 1 && s == style.steps / 2))
                                for (v in led(ch, c, 55, true)) on(ch, t, v, 64, beat * beats / chords.size * 0.98)
                        } else if (compJeu == 2 && style.compMode == Style.CompMode.CHORD && part.energy == 2 && pianoIsComp) {
                            // façon « arpège » : la main gauche pose la basse, la droite égrène l'accord
                            if (s % 2 == 0) {
                                val v = led(ch, c, 55, true)
                                val line = listOf(v.first() - 12) + v + v.drop(1).reversed()
                                on(ch, t, line[(s / 2) % line.size], 64 + part.energy * 4, stepDur * 3)
                            }
                        } else for ((st, len) in style.compAt(compIdx)) if (st == s) {
                            val dur = stepDur * len * 0.9
                            when (style.compMode) {
                                Style.CompMode.CHORD -> for (v in led(ch, c, 55, true)) on(ch, t, v, 70 + part.energy * 5, dur)
                                Style.CompMode.ARPEGGIO -> {
                                    val v = led(ch, c, if (part.energy == 1) 52 else 55, true)
                                    // aller-retour (jeu 1) ou montée sur deux octaves
                                    val line = if (compJeu == 1) listOf(v.first() - 12) + v + v.map { it + 12 }.take(1) + v.drop(1).reversed()
                                        else v + v.map { it + 12 }
                                    on(ch, t, line[(s / 2) % line.size], 62 + part.energy * 6, stepDur * 4)
                                }
                                Style.CompMode.POWER -> {
                                    val r = 40 + Math.floorMod(c.root - 4, 12)
                                    for (v in intArrayOf(r, r + 7, r + 12)) on(ch, t, v, 84, dur)
                                }
                            }
                        }
                        // quand la guitare accompagne, le piano de Bermet joue les accords (blanches)
                        if (!pianoIsComp && (s == 0 || s == style.steps / 2)) for (v in led(PIANO, c, 57, true)) on(PIANO, t, v, 66, beat * beats / 2 * 0.95)
                    }
                    // les cuivres (ou les cors) dans les parties fortes
                    if (loudPart && part.comp && style.layerProgram >= 0) for ((st, len) in style.layer) if (st == s) {
                        for (v in led(LAYER, c, 62, false)) on(LAYER, t, v, 82, stepDur * len * 0.85)
                    }
                    // nappe
                    if (part.pad && (s == 0 || (chords.size > 1 && s == style.steps / 2))) {
                        val before = lastVoicing[PAD]
                        val vs = led(PAD, c, 60, part.energy <= 2)
                        val len = beat * beats / chords.size * 0.98
                        // le retard des cordes (4-3, 9-8) : la voix du dessus garde sa note un demi-temps, puis descend
                        val top = vs.last()
                        val held = before?.last()
                        val pcs = vs.map { Math.floorMod(it, 12) }
                        for (v in vs) {
                            if (v == top && held != null && part.energy <= 2 && held - top in 1..2 && Math.floorMod(held, 12) !in pcs) {
                                on(PAD, t, held, 48, beat * 0.5)
                                on(PAD, t + beat * 0.5, top, 46, len - beat * 0.5)
                            } else on(PAD, t, v, 50, len)
                        }
                    }
                }
            }
            // la mélodie
            val notes = mels[pi]
            if (notes != null) {
                for (n in notes) {
                    if (n.bar >= part.bars) continue
                    val t = t0 + (n.bar * beats + n.beat) * beat
                    orchMel.add(Orchestra.Mel(t, n.length * beat * 0.95, n.pitch, pi))
                    on(MEL, t, n.pitch, 88 + part.energy * 6 + (if (n.beat % 1.0 == 0.0) 4 else 0), n.length * beat * 0.95)
                }
            }
            bar0 += part.bars
        }
        // l'orchestre : cordes legato aux refrains, réponses quand la mélodie respire, contre-chant du violoncelle
        for (o in Orchestra.write(plan, orchBars, orchMel, beat, beats)) {
            curPart = o.part
            curEnergy = plan.parts[o.part].energy
            curBar = orchBars.lastOrNull { it.start <= o.t + 1e-6 }?.start ?: 0.0
            on(o.ch, o.t, o.n, o.v, o.len)
        }
        // la fin : un dernier accord tenu, une cymbale
        val end = bar0 * beats * beat
        curBar = end
        curPart = plan.parts.size
        curEnergy = 2
        plan.parts.lastOrNull()?.let { last ->
            val (c, _) = ChordName.parse(last.chords.lastOrNull() ?: "") ?: (Chord(plan.key, intArrayOf(0, 4, 7), "") to null)
            for (v in led(PIANO, c, 55, false)) on(PIANO, end, v, 70, beat * beats * 1.5)
            on(BASS, end, bassNote(c, null, 'R', 0), 90, beat * beats * 1.5)
            if (last.drums || plan.parts.any { it.drums }) { on(DRUMS, end, Style.CRASH, 100, 2.0); on(DRUMS, end, Style.KICK, 100, 0.3) }
        }
        // les musiciens jouent ce qui est écrit
        val ev = HashMap<Int, ArrayList<MidiWriter.Event>>()
        val played = Feel.apply(written, plan.style, plan.seed)
        // une note ne déborde jamais sur la même note jouée juste après par le même musicien
        for (same in played.groupBy { it.ch * 128 + it.n }.values) {
            val ordered = same.sortedBy { it.t }
            for (i in 0 until ordered.size - 1) {
                val a = ordered[i]; val b = ordered[i + 1]
                if (a.t + a.len > b.t - 0.004) a.len = (b.t - a.t - 0.004).coerceAtLeast(0.02)
            }
        }
        for (x in played) {
            val l = ev.getOrPut(x.ch) { ArrayList() }
            l.add(MidiWriter.Event(x.t, 0x90, x.n, x.v.coerceIn(1, 127)))
            l.add(MidiWriter.Event(x.t + x.len.coerceAtLeast(0.03), 0x80, x.n, 0))
        }
        for (l in ev.values) l.sortBy { it.time }
        val responder = Orchestra.responder(plan.style, plan.seed, plan.melodyProgram)
        val programs = mapOf(MEL to plan.melodyProgram, PIANO to 0, BASS to style.bassProgram, PAD to (if (style.padProgram >= 0) style.padProgram else 48),
            GTR to style.compProgram, LAYER to maxOf(style.layerProgram, 61), DRUMS to 0,
            Orchestra.STRINGS to 49, Orchestra.ANSWER to responder.program, Orchestra.CELLO to 42)
        val compName = when (style.compProgram) { in 24..31 -> "Guitare"; in 16..23 -> "Orgue"; in 4..7 -> "Piano électrique"; in 40..55 -> "Cordes"; in 80..95 -> "Synthé"; else -> "Accompagnement" }
        val names = mapOf(MEL to "Mélodie", PIANO to "Piano", BASS to "Basse", PAD to "Nappe", GTR to compName,
            LAYER to (if (style.layerProgram in 56..59 || style.layerProgram == 61) "Cuivres" else "Cors"), DRUMS to "Batterie",
            Orchestra.STRINGS to "Cordes legato", Orchestra.ANSWER to "Réponses (${responder.fr.lowercase()})", Orchestra.CELLO to "Violoncelle")
        val tracks = listOf(MEL, PIANO, BASS, GTR, LAYER, PAD, Orchestra.STRINGS, Orchestra.CELLO, Orchestra.ANSWER, DRUMS).mapNotNull { ch ->
            val e = ev[ch] ?: return@mapNotNull null
            MidiWriter.Track(names.getValue(ch), ch, programs.getValue(ch), e)
        }
        val midi = MidiWriter.write(tracks, plan.title, plan.tempo.toDouble(), beats, markers)
        return Result(midi, plan.toJson(), end + beat * beats * 1.5)
    }

    /**
     * La mélodie de chaque partie (null : pas de mélodie) : celle qui est écrite (IA en ligne, son idée),
     * sinon celle que la tablette invente ; une partie qui revient reprend la mélodie de la première du même type.
     */
    fun melodies(plan: Plan): List<List<Plan.Note>?> {
        val beats = Style.byId(plan.style).beats
        val scale = if (plan.minor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val byType = HashMap<String, List<Plan.Note>>()
        var lastPitch = 67 + plan.key % 5
        return plan.parts.map { part ->
            if (!part.melody) null else {
                val notes = part.notes?.also { byType[part.type] = it } ?: byType.getOrPut(part.type) {
                    melody(plan, part, beats, scale, lastPitch, Random(plan.seed * 31 + part.type.hashCode()))
                }
                notes.lastOrNull()?.let { lastPitch = it.pitch }
                notes
            }
        }
    }

    private fun bassNote(c: Chord, slash: Int?, deg: Char, bar: Int): Int {
        val rootPc = if (deg == 'R' && slash != null) slash else c.root
        val root = 36 + rootPc
        val third = if (c.isMinor) 3 else 4
        val fifth = if (6 in c.intervals && 7 !in c.intervals) 6 else if (8 in c.intervals) 8 else 7
        val n = when (deg) {
            '3' -> 36 + c.root + third
            '5' -> 36 + c.root + fifth
            '8' -> 36 + c.root + 12
            'A' -> if (bar % 2 == 0) root else 36 + c.root + fifth - 12
            'C' -> 36 + c.root - 1
            '2' -> 36 + c.root + 2
            '6' -> 36 + c.root + if (c.isMinor) 8 else 9
            '7' -> 36 + c.root + if (11 in c.intervals) 11 else 10
            else -> root
        }
        return if (n > 50) n - 12 else if (n < 28) n + 12 else n
    }

    private fun voicing(c: Chord, low: Int): List<Int> =
        c.intervals.map { iv -> low + Math.floorMod(c.root + iv - low, 12) }.distinct().sorted()

    /**
     * Les couleurs de l'harmonie (repris de Riffmaker) : un accord parfait s'enrichit selon le style —
     * septièmes et neuvièmes en jazz et en bossa, neuvième douce dans la ballade et la pop calme.
     */
    private fun colored(c: Chord, plan: Plan, color: Boolean): IntArray {
        val iv = c.intervals
        if (!color || iv.size != 3) return iv
        val major = 4 in iv && 7 in iv
        val minor = 3 in iv && 7 in iv
        val deg = Math.floorMod(c.root - plan.key, 12)
        val dominant = major && deg == (if (plan.minor) 7 else 7)
        return when (plan.style) {
            "jazz" -> when {
                dominant -> intArrayOf(0, 4, 10, 14)
                major -> intArrayOf(0, 4, 11, 14)
                minor -> intArrayOf(0, 3, 10, 14)
                else -> iv
            }
            "bossa" -> when {
                dominant -> intArrayOf(0, 4, 7, 10)
                major -> intArrayOf(0, 4, 7, 11)
                minor -> intArrayOf(0, 3, 7, 10)
                else -> iv
            }
            "ballade", "pop", "valse" -> if ((major || minor) && !dominant && (deg == 0 || deg == 5 || (plan.minor && deg == 8))) iv + 14 else iv
            else -> iv
        }
    }

    /** Des rythmes d'une mesure (temps, durée), du plus calme au plus vif. */
    private val RHYTHMS4 = listOf(
        listOf(listOf(0.0 to 2.0, 2.0 to 2.0), listOf(0.0 to 3.0, 3.0 to 1.0), listOf(0.0 to 1.0, 1.0 to 1.0, 2.0 to 2.0)),
        listOf(listOf(0.0 to 1.0, 1.0 to 1.0, 2.0 to 1.5, 3.5 to 0.5), listOf(0.0 to 1.5, 1.5 to 0.5, 2.0 to 2.0),
            listOf(0.0 to 1.0, 1.0 to 0.5, 1.5 to 0.5, 2.0 to 1.0, 3.0 to 1.0), listOf(0.5 to 0.5, 1.0 to 1.0, 2.0 to 1.0, 3.0 to 1.0)),
        listOf(listOf(0.0 to 0.5, 0.5 to 0.5, 1.0 to 1.0, 2.0 to 0.5, 2.5 to 0.5, 3.0 to 1.0), listOf(0.0 to 1.0, 1.0 to 1.0, 2.0 to 1.0, 3.0 to 1.0),
            listOf(0.5 to 0.5, 1.0 to 1.0, 2.0 to 1.5, 3.5 to 0.5), listOf(0.0 to 0.75, 0.75 to 0.75, 1.5 to 0.5, 2.0 to 2.0)),
    )
    private val RHYTHMS3 = listOf(
        listOf(listOf(0.0 to 2.0, 2.0 to 1.0), listOf(0.0 to 3.0)),
        listOf(listOf(0.0 to 1.0, 1.0 to 1.0, 2.0 to 1.0), listOf(0.0 to 2.0, 2.0 to 1.0), listOf(0.0 to 1.5, 1.5 to 0.5, 2.0 to 1.0)),
        listOf(listOf(0.0 to 1.0, 1.0 to 0.5, 1.5 to 0.5, 2.0 to 1.0), listOf(0.0 to 1.0, 1.0 to 1.0, 2.0 to 1.0)),
    )

    /** Une mélodie pour une partie : phrases de 4 mesures (A B A' cadence), notes de l'accord aux temps forts. */
    private fun melody(plan: Plan, part: Plan.Part, beats: Int, scale: IntArray, start: Int, rnd: Random): List<Plan.Note> {
        val high = part.type == "refrain" || part.type == "solo"
        val lo = if (high) 64 else 60
        val hi = if (high) 86 else 79
        val pool = (if (beats == 3) RHYTHMS3 else RHYTHMS4)[(part.energy - 1).coerceIn(0, 2)]
        val ra = pool.random(rnd)
        val rb = pool.random(rnd)
        val rc = pool.random(rnd)
        val scaleNotes = (lo..hi).filter { Math.floorMod(it - plan.key, 12) in scale }
        var prev = (start.coerceIn(lo + 3, hi - 3)).let { p -> scaleNotes.minByOrNull { kotlin.math.abs(it - p - (if (high) 3 else 0)) } ?: p }
        val out = ArrayList<Plan.Note>()
        val motif = ArrayList<Int>()        // les écarts de la mesure A, pour la répéter
        for (b in 0 until part.bars) {
            val inPhrase = b % 4
            val lastOfPart = b == part.bars - 1
            val rhythm = when {
                inPhrase == 3 || lastOfPart -> if (beats == 3) listOf(0.0 to 3.0) else listOf(0.0 to 1.0, 1.0 to 3.0).takeIf { rnd.nextBoolean() } ?: listOf(0.0 to 4.0)
                inPhrase == 0 || inPhrase == 2 -> ra
                else -> if (b % 8 == 5) rc else rb
            }
            val names = (part.chords.getOrNull(b) ?: "").split(' ').filter { it.isNotBlank() }
            val chords = names.mapNotNull { ChordName.parse(it)?.first }
            rhythm.forEachIndexed { k, (bt, len) ->
                val c = chords.getOrNull(((bt / beats) * chords.size).toInt().coerceAtMost(chords.size - 1)) ?: chords.firstOrNull()
                val strong = bt % 1.0 == 0.0 && (bt == 0.0 || (beats == 4 && bt == 2.0))
                var p: Int
                if (inPhrase == 2 && motif.size > k && rnd.nextInt(3) != 0) {
                    // A' : le même dessin que la mesure A, recalé sur l'accord
                    p = nearest(scaleNotes, prev + motif[k])
                    if (strong && c != null) p = nearestChordTone(c, p, lo, hi)
                } else if ((strong || lastOfPart && k == rhythm.size - 1) && c != null) {
                    val target = if (lastOfPart && k == rhythm.size - 1) {
                        // la fin de la partie : la tonique (ou la quinte avant un refrain)
                        nearest((lo..hi).filter { Math.floorMod(it - plan.key, 12) == 0 }, prev)
                    } else nearestChordTone(c, prev + listOf(-3, -2, 0, 2, 3, 4).random(rnd), lo, hi)
                    p = target
                } else {
                    val step = listOf(-2, -1, -1, 1, 1, 2, 0).random(rnd)
                    val i = scaleNotes.indexOf(nearest(scaleNotes, prev))
                    p = scaleNotes[(i + step).coerceIn(0, scaleNotes.size - 1)]
                }
                // pas de grands sauts : une sixte au plus
                if (kotlin.math.abs(p - prev) > 9) p = nearest(scaleNotes, prev + (if (p > prev) 4 else -4))
                if (inPhrase == 0) { if (k == 0) motif.clear(); motif.add(p - prev) }
                out.add(Plan.Note(b, bt, len, p))
                prev = p
            }
        }
        return out
    }

    private fun nearest(cands: List<Int>, p: Int) = cands.minByOrNull { kotlin.math.abs(it - p) } ?: p

    private fun nearestChordTone(c: Chord, p: Int, lo: Int, hi: Int): Int {
        val tones = (lo..hi).filter { Math.floorMod(it - c.root, 12) in c.intervals.map { iv -> iv % 12 } }
        return nearest(tones, p)
    }
}
