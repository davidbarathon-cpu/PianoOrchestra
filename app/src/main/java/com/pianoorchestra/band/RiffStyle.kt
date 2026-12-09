package com.pianoorchestra.band

import com.pianoorchestra.player.Json

/**
 * Un style de Riffmaker (« Jouer en direct », v7.20) : comme un style Yamaha, pour chaque partie (intro, A, B, C,
 * D, fin) quelques mesures par instrument, plus un break. Chaque note garde son RÔLE dans l'accord où elle a été
 * écrite (fondamentale, tierce, quinte, septième, ou une note à tant de demi-tons) : sur l'accord que joue
 * Bermet, elle prend le même rôle, à la hauteur la plus proche, sans sortir de la tessiture de l'instrument.
 * La batterie ne bouge pas. Fabriqués par Riffmaker (tools/riff_styles.py), rangés dans assets/riffstyles.
 */
class RiffStyle(val id: String, val ticksPerBar: Int, val tracks: List<Track>, val parts: Map<String, Part>) {

    enum class Kind { DRUMS, BASS, PAD, COMP }

    class Track(val name: String, val channel: Int, val program: Int, val low: Int, val high: Int) {
        val kind: Kind = when {
            channel == 9 -> Kind.DRUMS
            name.startsWith("Basse") -> Kind.BASS
            PAD_WORDS.any { name.contains(it, ignoreCase = true) } -> Kind.PAD
            else -> Kind.COMP
        }
    }

    /** Une partie : [bars] mesures ; motif (et sa 2e variante) et break, 7 entiers par note. */
    class Part(val bars: Int, val motif: IntArray, val motif2: IntArray?, val brk: IntArray?)

    /** Les notes de la mesure [k] de la partie (1re variante, puis 2e, puis 1re…) et leur décalage en ticks. */
    fun barOf(p: Part, k: Int): Pair<IntArray, Int> {
        val nb = maxOf(1, p.bars)
        val tour = k / nb
        val notes = if (p.motif2 != null && tour % 2 == 1) p.motif2 else p.motif
        return notes to (k % nb) * ticksPerBar
    }

    companion object {
        val PARTS = listOf("intro", "A", "B", "C", "D", "fin")
        private val PAD_WORDS = listOf("Cordes", "Nappe", "Orgue", "Chœur", "Choeur", "Pad", "Violon", "Synth")
        const val NOTE = 7

        /**
         * Un style tel que Riffmaker le range (profils/styles, « 🎹 En faire un style ») → le format compact de l'app.
         * Renvoie (compact, nom, tempo) ou null si ce n'est pas un style Riffmaker.
         */
        fun fromRiffmaker(text: String): Triple<String, String, Int>? {
            val m = runCatching { Json.parse(text) as? Map<*, *> }.getOrNull() ?: return null
            val pistes = m["pistes"] as? List<*> ?: return null
            val parties = m["parties"] as? Map<*, *> ?: return null
            val L = (m["ticks_mesure"] as? Double)?.toInt() ?: return null
            if ((m["signature"] as? String ?: "4/4") != "4/4") return null       // le jeu libre est à 4 temps
            fun role(r: Any?): Int {
                val l = r as? List<*> ?: return -1
                return when (l.firstOrNull()) { "r" -> 0; "t" -> 1; "q" -> 2; "s" -> 3; else -> 100 + ((l.getOrNull(1) as? Double)?.toInt() ?: 0) }
            }
            fun flat(x: Any?): String? {
                val notes = x as? List<*> ?: return null
                return notes.joinToString(",", "[", "]") { n ->
                    val a = n as List<*>
                    listOf((a[0] as Double).toInt(), (a[1] as Double).toInt(), (a[2] as Double).toInt(), (a[3] as Double).toInt(),
                        (a[4] as Double).toInt(), role(a[5]), (a.getOrNull(6) as? Double)?.toInt() ?: 0).joinToString(",")
                }
            }
            fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
            val tracks = pistes.joinToString(",", "[", "]") { p ->
                val o = p as Map<*, *>
                val pl = o["plage"] as? List<*>
                "[" + q(o["nom"] as? String ?: "Piste") + "," + ((o["canal"] as? Double)?.toInt() ?: 0) + "," +
                    ((o["programme"] as? Double)?.toInt() ?: 0) + "," + ((pl?.getOrNull(0) as? Double)?.toInt() ?: 24) + "," +
                    ((pl?.getOrNull(1) as? Double)?.toInt() ?: 108) + "]"
            }
            val parts = parties.entries.joinToString(",", "{", "}") { (k, v) ->
                val o = v as Map<*, *>
                val n = (o["mesures"] as? Double)?.toInt() ?: 1
                val de = o["de"] as? String
                if (de != null) q(k as String) + ":{\"n\":$n,\"de\":" + q(de) + "}"
                else q(k as String) + ":{\"n\":$n,\"m\":" + (flat(o["motif"]) ?: "[]") +
                    (flat(o["motif2"])?.let { ",\"m2\":$it" } ?: "") + (flat(o["break"])?.takeIf { it != "[]" }?.let { ",\"b\":$it" } ?: "") + "}"
            }
            if (!parties.containsKey("A")) return null
            val compact = "{\"L\":$L,\"pistes\":$tracks,\"parties\":$parts}"
            return Triple(compact, m["nom"] as? String ?: "Mon style", (m["tempo"] as? Double)?.toInt() ?: 100)
        }

        fun parse(id: String, text: String): RiffStyle {
            val m = Json.parse(text) as Map<*, *>
            val L = (m["L"] as Double).toInt()
            val tracks = (m["pistes"] as List<*>).map { t ->
                val a = t as List<*>
                Track(a[0] as String, (a[1] as Double).toInt(), (a[2] as Double).toInt(), (a[3] as Double).toInt(), (a[4] as Double).toInt())
            }
            fun ints(x: Any?): IntArray? = (x as? List<*>)?.let { l -> IntArray(l.size) { (l[it] as Double).toInt() } }
            val raw = m["parties"] as Map<*, *>
            val parts = HashMap<String, Part>()
            for ((k, v) in raw) {
                val o = v as Map<*, *>
                if (o["de"] == null) parts[k as String] = Part((o["n"] as Double).toInt(), ints(o["m"]) ?: IntArray(0), ints(o["m2"]), ints(o["b"]))
            }
            for ((k, v) in raw) {
                val o = v as Map<*, *>
                val de = o["de"] as? String ?: continue
                parts[de]?.let { parts[k as String] = it }
            }
            return RiffStyle(id, L, tracks, parts)
        }

        /**
         * La hauteur d'une note sur l'accord [c] : le même rôle (fondamentale, tierce…), au plus près de la note écrite
         * transposée de moins d'une demi-octave, dans la tessiture [low]..[high].
         */
        fun realize(h: Int, role: Int, fond: Int, c: Chord, low: Int, high: Int): Int {
            if (role < 0) return h
            val iv = c.intervals.map { it % 12 }.toSet()
            val third = when { 3 in iv && 4 !in iv -> 3; 4 in iv -> 4; 5 in iv -> 5; 2 in iv -> 2; else -> 4 }
            val fifth = when { 7 in iv -> 7; 6 in iv -> 6; 8 in iv -> 8; else -> 7 }
            val seventh = when { 10 in iv -> 10; 11 in iv -> 11; 9 in iv && c.suffix.contains("6") -> 9; else -> 0 }
            val pc = Math.floorMod(c.root + when (role) {
                0 -> 0; 1 -> third; 2 -> fifth; 3 -> seventh
                else -> role - 100
            }, 12)
            var d = Math.floorMod(c.root - fond, 12)
            if (d > 6) d -= 12
            val around = h + d
            var lo = low
            var hi = high
            if (hi - lo < 11) { lo = minOf(lo, hi - 11); hi = maxOf(hi, lo + 11) }
            var best = -1
            for (x in lo..hi) if (Math.floorMod(x, 12) == pc && (best < 0 || kotlin.math.abs(x - around) < kotlin.math.abs(best - around))) best = x
            return if (best >= 0) best else around.coerceIn(lo, hi)
        }
    }
}

/** Un style de la bibliothèque Riffmaker : genre, famille, variante (1 posé, 2 classique, 3 autre couleur, 4 qui pousse). */
class RiffEntry(val id: String, val genre: String, val family: String, val variant: Int,
                val nameFr: String, val nameRu: String, val varFr: String, val varRu: String, val tempo: Int) {
    fun name(lang: String) = if (lang == "ru") nameRu else nameFr
    fun variantName(lang: String) = if (lang == "ru") varRu else varFr

    companion object {
        val FAMILIES = listOf("rock", "metal", "pop", "monde")

        fun parseIndex(text: String): List<RiffEntry> = (Json.parse(text) as List<*>).map { x ->
            val o = x as Map<*, *>
            RiffEntry(o["id"] as String, o["genre"] as String, o["fam"] as String, (o["v"] as Double).toInt(),
                o["nom"] as String, o["ru"] as String, o["var"] as String, o["var_ru"] as String, (o["tempo"] as Double).toInt())
        }
    }
}
