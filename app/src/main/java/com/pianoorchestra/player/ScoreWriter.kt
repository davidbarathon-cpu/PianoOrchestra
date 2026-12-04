package com.pianoorchestra.player

import kotlin.math.roundToInt

/**
 * Écrit la partition (MusicXML) d'un morceau MIDI, pour la lire pendant qu'on joue (comme la vue partition
 * de Flowkey) : notes calées à la double croche, une voix par portée, deux portées pour le piano,
 * armure devinée d'après les notes. Pas parfait comme une gravure, mais lisible.
 */
object ScoreWriter {

    private class Item(val on: Int, var len: Int, val pitches: List<Int>)   // pitches vide : silence

    fun musicXml(song: Song, title: String, partIndexes: List<Int>): String {
        val q = (song.ticksPerQuarter / 4.0).coerceAtLeast(1.0)          // une double croche, en ticks
        val bpb = song.beatsPerBar
        val measureLen = bpb * 4

        // les notes de chaque partie, en doubles croches
        class N(val on: Int, val len: Int, val pitch: Int, val weight: Double)
        val notesOf = HashMap<Int, List<N>>()
        var end16 = 0
        for (pi in partIndexes) {
            val open = HashMap<Int, ArrayDeque<Double>>()
            val list = ArrayList<N>()
            for (e in song.events) {
                if (e.part != pi) continue
                val k = e.status and 0xF0
                if (k == 0x90 && e.d2 > 0) open.getOrPut(e.d1) { ArrayDeque() }.addLast(e.time)
                else if (k == 0x80 || k == 0x90) {
                    val t0 = open[e.d1]?.removeFirstOrNull() ?: continue
                    val on = (song.tickAt(t0) / q).roundToInt()
                    val off = (song.tickAt(e.time) / q).roundToInt()
                    list.add(N(on, maxOf(1, off - on), e.d1, e.time - t0))
                }
            }
            notesOf[pi] = list
            for (n in list) end16 = maxOf(end16, n.on + n.len)
        }
        val measures = maxOf(1, (end16 + measureLen - 1) / measureLen)
        val fifths = guessKey(notesOf.values.flatten().map { it.pitch to it.weight })

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<score-partwise version=\"3.1\">\n<work><work-title>").append(esc(title)).append("</work-title></work>\n<part-list>\n")
        partIndexes.forEachIndexed { k, pi ->
            val p = song.parts[pi]
            val name = p.name.ifBlank { "Partie ${k + 1}" }
            sb.append("<score-part id=\"P${k + 1}\"><part-name>").append(esc(name)).append("</part-name>")
            sb.append("<score-instrument id=\"P${k + 1}-I1\"><instrument-name>").append(esc(name)).append("</instrument-name></score-instrument>")
            sb.append("<midi-instrument id=\"P${k + 1}-I1\"><midi-channel>${p.channel + 1}</midi-channel><midi-program>${p.program + 1}</midi-program></midi-instrument>")
            sb.append("</score-part>\n")
        }
        sb.append("</part-list>\n")

        partIndexes.forEachIndexed { k, pi ->
            val p = song.parts[pi]
            val notes = notesOf[pi] ?: emptyList()
            val avg = if (notes.isEmpty()) 60.0 else notes.sumOf { it.pitch.toDouble() } / notes.size
            val twoStaves = p.program < 8 && notes.any { it.pitch >= 60 } && notes.any { it.pitch < 57 }
            val staves: List<List<N>> = if (twoStaves) listOf(notes.filter { it.pitch >= 60 }, notes.filter { it.pitch < 60 }) else listOf(notes)
            val voices = staves.map { st -> timeline(st.map { Triple(it.on, it.len, it.pitch) }, measures * measureLen) }
            sb.append("<part id=\"P${k + 1}\">\n")
            for (m in 0 until measures) {
                sb.append("<measure number=\"${m + 1}\">\n")
                if (m == 0) {
                    sb.append("<attributes><divisions>4</divisions><key><fifths>$fifths</fifths></key>")
                    sb.append("<time><beats>$bpb</beats><beat-type>4</beat-type></time>")
                    if (twoStaves) sb.append("<staves>2</staves><clef number=\"1\"><sign>G</sign><line>2</line></clef><clef number=\"2\"><sign>F</sign><line>4</line></clef>")
                    else if (avg < 55) sb.append("<clef><sign>F</sign><line>4</line></clef>")
                    else sb.append("<clef><sign>G</sign><line>2</line></clef>")
                    sb.append("</attributes>\n")
                    if (k == 0) sb.append("<direction placement=\"above\"><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>${song.bpm}</per-minute></metronome></direction-type><sound tempo=\"${song.bpm}\"/></direction>\n")
                }
                voices.forEachIndexed { si, items ->
                    if (si > 0) sb.append("<backup><duration>$measureLen</duration></backup>\n")
                    writeMeasure(sb, items, m * measureLen, measureLen, if (si == 0) 1 else 5, if (twoStaves) si + 1 else 0, fifths)
                }
                sb.append("</measure>\n")
            }
            sb.append("</part>\n")
        }
        sb.append("</score-partwise>\n")
        return sb.toString()
    }

    /** Une voix sans chevauchement : les accords tiennent jusqu'à l'attaque suivante au plus, des silences entre. */
    private fun timeline(notes: List<Triple<Int, Int, Int>>, total: Int): List<Item> {
        val byOn = notes.groupBy { it.first }.toSortedMap()
        val ons = byOn.keys.toList()
        val out = ArrayList<Item>()
        var t = 0
        ons.forEachIndexed { i, on ->
            if (on < t) return@forEachIndexed
            if (on > t) out.add(Item(t, on - t, emptyList()))
            val group = byOn[on]!!
            var len = group.minOf { it.second }
            if (i + 1 < ons.size) len = minOf(len, ons[i + 1] - on)
            len = len.coerceAtLeast(1)
            out.add(Item(on, len, group.map { it.third }.distinct().sorted()))
            t = on + len
        }
        if (t < total) out.add(Item(t, total - t, emptyList()))
        return out
    }

    private fun writeMeasure(sb: StringBuilder, items: List<Item>, from: Int, len: Int, voice: Int, staff: Int, fifths: Int) {
        val to = from + len
        val inside = items.filter { it.on < to && it.on + it.len > from }
        if (inside.all { it.pitches.isEmpty() }) {
            sb.append("<note><rest measure=\"yes\"/><duration>$len</duration><voice>$voice</voice>")
            if (staff > 0) sb.append("<staff>$staff</staff>")
            sb.append("</note>\n")
            return
        }
        for (it in inside) {
            val a = maxOf(it.on, from)
            val b = minOf(it.on + it.len, to)
            val tiedIn = it.on < from
            val tiedOut = it.on + it.len > to
            val pieces = split(a - from, b - a)
            pieces.forEachIndexed { pi, d ->
                val tieStop = pi > 0 || tiedIn
                val tieStart = pi < pieces.size - 1 || tiedOut
                if (it.pitches.isEmpty()) {
                    sb.append("<note><rest/><duration>$d</duration><voice>$voice</voice>").append(typeOf(d))
                    if (staff > 0) sb.append("<staff>$staff</staff>")
                    sb.append("</note>\n")
                } else it.pitches.forEachIndexed { ci, pitch ->
                    sb.append("<note>")
                    if (ci > 0) sb.append("<chord/>")
                    sb.append(pitchXml(pitch, fifths)).append("<duration>$d</duration>")
                    if (tieStop) sb.append("<tie type=\"stop\"/>")
                    if (tieStart) sb.append("<tie type=\"start\"/>")
                    sb.append("<voice>$voice</voice>").append(typeOf(d))
                    if (staff > 0) sb.append("<staff>$staff</staff>")
                    if (tieStop || tieStart) {
                        sb.append("<notations>")
                        if (tieStop) sb.append("<tied type=\"stop\"/>")
                        if (tieStart) sb.append("<tied type=\"start\"/>")
                        sb.append("</notations>")
                    }
                    sb.append("</note>\n")
                }
            }
        }
    }

    /** Découpe une durée en valeurs écrivables, en respectant les temps (une noire ne chevauche pas un temps). */
    internal fun split(pos: Int, len: Int): List<Int> {
        val out = ArrayList<Int>()
        var p = pos
        var left = len
        while (left > 0) {
            val d = VALUES.first { v ->
                v <= left && when {
                    v >= 8 -> p % 8 == 0 || (v == 8 && p % 4 == 0 && (p % 16) + 8 <= 16)  // blanche sur un temps fort
                    v >= 4 -> p % 4 == 0 || (v == 6 && p % 2 == 0 && p % 4 + 6 <= 8)
                    v >= 2 -> p % 2 == 0 || v == 3
                    else -> true
                }
            }
            out.add(d); p += d; left -= d
        }
        return out
    }

    private val VALUES = listOf(16, 12, 8, 6, 4, 3, 2, 1)

    private fun typeOf(d: Int): String = when (d) {
        16 -> "<type>whole</type>"
        12 -> "<type>half</type><dot/>"
        8 -> "<type>half</type>"
        6 -> "<type>quarter</type><dot/>"
        4 -> "<type>quarter</type>"
        3 -> "<type>eighth</type><dot/>"
        2 -> "<type>eighth</type>"
        else -> "<type>16th</type>"
    }

    private val SHARP = listOf("C" to 0, "C" to 1, "D" to 0, "D" to 1, "E" to 0, "F" to 0, "F" to 1, "G" to 0, "G" to 1, "A" to 0, "A" to 1, "B" to 0)
    private val FLAT = listOf("C" to 0, "D" to -1, "D" to 0, "E" to -1, "E" to 0, "F" to 0, "G" to -1, "G" to 0, "A" to -1, "A" to 0, "B" to -1, "B" to 0)

    private fun pitchXml(pitch: Int, fifths: Int): String {
        val (step, alter) = (if (fifths >= 0) SHARP else FLAT)[pitch % 12]
        val octave = pitch / 12 - 1
        return "<pitch><step>$step</step>" + (if (alter != 0) "<alter>$alter</alter>" else "") + "<octave>$octave</octave></pitch>"
    }

    /** L'armure la plus probable (gamme majeure ou sa relative mineure) : de -6 à +6 dièses. */
    internal fun guessKey(notes: List<Pair<Int, Double>>): Int {
        val hist = DoubleArray(12)
        for ((p, w) in notes) hist[p % 12] += w.coerceIn(0.05, 4.0)
        var best = 0
        var bestScore = -1.0
        for (f in listOf(0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5, 6, -6)) {
            val tonic = ((f * 7) % 12 + 12) % 12
            val score = intArrayOf(0, 2, 4, 5, 7, 9, 11).sumOf { hist[(tonic + it) % 12] }
            if (score > bestScore + 1e-9) { bestScore = score; best = f }
        }
        return best
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
