package com.pianoorchestra.learn

import com.pianoorchestra.learn.Lessons.Lesson
import com.pianoorchestra.learn.Lessons.Note
import kotlin.random.Random

/**
 * Le déchiffrage : une petite pièce nouvelle à chaque fois (jamais la même), à lire sur la partition
 * sans aide. Trois niveaux :
 * 1 — main droite, tons simples (do, sol, fa, la mineur), noires et blanches, mouvement conjoint ;
 * 2 — deux mains, jusqu'à trois altérations, croches et notes pointées, sauts jusqu'à la quinte, parfois à 3/4 ;
 * 3 — deux mains, jusqu'à six altérations, doubles croches, sauts jusqu'à l'octave, broderies chromatiques,
 *     main gauche en accords brisés.
 * Tout est construit sur une grille d'accords (cadence à la fin) : chaque pièce sonne comme de la musique.
 */
object SightReading {

    class Key(val root: Int, val minor: Boolean, val fifths: Int, val fr: String, val ru: String)

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)

    val keys = listOf(
        Key(0, false, 0, "do majeur", "до мажор"), Key(7, false, 1, "sol majeur", "соль мажор"), Key(5, false, -1, "fa majeur", "фа мажор"),
        Key(9, true, 0, "la mineur", "ля минор"),
        Key(2, false, 2, "ré majeur", "ре мажор"), Key(10, false, -2, "si bémol majeur", "си-бемоль мажор"), Key(9, false, 3, "la majeur", "ля мажор"),
        Key(3, false, -3, "mi bémol majeur", "ми-бемоль мажор"), Key(4, true, 1, "mi mineur", "ми минор"), Key(2, true, -1, "ré mineur", "ре минор"),
        Key(7, true, -2, "sol mineur", "соль минор"), Key(11, true, 2, "si mineur", "си минор"),
        Key(4, false, 4, "mi majeur", "ми мажор"), Key(8, false, -4, "la bémol majeur", "ля-бемоль мажор"), Key(11, false, 5, "si majeur", "си мажор"),
        Key(1, false, -5, "ré bémol majeur", "ре-бемоль мажор"), Key(6, false, 6, "fa dièse majeur", "фа-диез мажор"), Key(6, false, -6, "sol bémol majeur", "соль-бемоль мажор"),
        Key(0, true, -3, "do mineur", "до минор"), Key(5, true, -4, "fa mineur", "фа минор"), Key(6, true, 3, "fa dièse mineur", "фа-диез минор"),
        Key(1, true, 4, "do dièse mineur", "до-диез минор"),
    )

    /** Les tons d'un niveau. */
    fun keysFor(level: Int): List<Key> = when (level) {
        1 -> keys.take(4)
        2 -> keys.take(12)
        else -> keys
    }

    // grilles en degrés (0 = I) : quatre mesures pour ouvrir, quatre pour conclure (cadence)
    private val OPEN = listOf(listOf(0, 3, 4, 0), listOf(0, 5, 3, 4), listOf(0, 4, 5, 3), listOf(0, 1, 4, 0), listOf(0, 3, 0, 4), listOf(5, 3, 0, 4))
    private val CLOSE = listOf(listOf(3, 0, 4, 0), listOf(1, 4, 0, 0), listOf(5, 1, 4, 0), listOf(3, 4, 0, 0), listOf(0, 3, 4, 0))

    private val RHYTHM4 = mapOf(
        1 to listOf(listOf(4.0), listOf(2.0, 2.0), listOf(1.0, 1.0, 2.0), listOf(2.0, 1.0, 1.0), listOf(1.0, 1.0, 1.0, 1.0), listOf(3.0, 1.0)),
        2 to listOf(listOf(2.0, 2.0), listOf(1.0, 1.0, 2.0), listOf(1.5, 0.5, 1.0, 1.0), listOf(0.5, 0.5, 1.0, 2.0), listOf(1.0, 0.5, 0.5, 1.0, 1.0),
            listOf(1.0, 1.0, 0.5, 0.5, 1.0), listOf(1.0, 1.0, 1.0, 1.0), listOf(3.0, 1.0), listOf(0.5, 0.5, 0.5, 0.5, 2.0)),
        3 to listOf(listOf(1.0, 0.5, 0.5, 1.0, 1.0), listOf(0.75, 0.25, 1.0, 0.5, 0.5, 1.0), listOf(0.25, 0.25, 0.5, 1.0, 2.0),
            listOf(0.5, 0.25, 0.25, 1.0, 1.5, 0.5), listOf(1.5, 0.5, 0.25, 0.25, 0.5, 1.0), listOf(0.5, 0.5, 0.5, 0.5, 0.25, 0.25, 0.25, 0.25, 1.0),
            listOf(1.0, 1.0, 1.5, 0.5), listOf(2.0, 0.5, 0.5, 0.5, 0.5)),
    )
    private val RHYTHM3 = mapOf(
        2 to listOf(listOf(3.0), listOf(2.0, 1.0), listOf(1.0, 1.0, 1.0), listOf(1.0, 0.5, 0.5, 1.0), listOf(1.5, 0.5, 1.0), listOf(0.5, 0.5, 1.0, 1.0)),
        3 to listOf(listOf(1.0, 0.5, 0.5, 1.0), listOf(0.75, 0.25, 1.0, 1.0), listOf(0.5, 0.25, 0.25, 0.5, 0.5, 1.0), listOf(1.5, 0.5, 0.5, 0.5),
            listOf(2.0, 0.5, 0.5), listOf(0.25, 0.25, 0.25, 0.25, 1.0, 1.0)),
    )

    fun lesson(level: Int, seed: Int): Lesson {
        val rnd = Random(seed * 31 + level)
        val key = keysFor(level).random(rnd)
        val beats = if (level >= 2 && rnd.nextInt(3) == 0) 3 else 4
        val scale = if (key.minor) MINOR else MAJOR
        val bars = OPEN.random(rnd) + CLOSE.random(rnd)
        val rootPc = key.root

        // le degré d (diatonique, 0 = tonique de l'octave 4) en hauteur MIDI ; en mineur, la sensible haussée sur l'accord de V
        fun pitchOf(d: Int, chordDeg: Int): Int {
            val oct = Math.floorDiv(d, 7)
            val k = Math.floorMod(d, 7)
            // la tonique entre do 4 et sol 4, ou entre la bémol 3 et si 3 : la main droite reste dans la portée
            var p = (if (rootPc <= 7) 60 else 48) + rootPc + oct * 12 + scale[k]
            if (key.minor && k == 6 && chordDeg == 4) p += 1
            return p
        }
        // la tessiture de la main droite, en hauteurs réelles : elle reste lisible quel que soit le ton
        val (lowP, highP) = when (level) { 1 -> 57 to 79; 2 -> 55 to 80; else -> 52 to 83 }
        val inRange = (-14..21).filter { pitchOf(it, 0) in lowP..highP }
        val lowD = inRange.first()
        val highD = inRange.last()
        val maxLeap = when (level) { 1 -> 2; 2 -> 4; else -> 7 }

        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        val chords = StringBuilder()
        var d = listOf(0, 2, 4).map { x -> if (x > highD) x - 7 else if (x < lowD) x + 7 else x }.random(rnd)
        var t = 0.0
        bars.forEachIndexed { b, cd ->
            val tones = listOf(cd, cd + 2, cd + 4)
            val last = b == bars.size - 1
            val pattern = when {
                last -> listOf(beats.toDouble())
                beats == 3 -> RHYTHM3[level.coerceIn(2, 3)]!!.random(rnd)
                else -> RHYTHM4[level]!!.random(rnd)
            }
            var pos = 0.0
            for ((i, len) in pattern.withIndex()) {
                val strong = pos == 0.0 || (beats == 4 && pos == 2.0)
                d = if (last) {
                    // la fin : la tonique la plus proche
                    listOf(-14, -7, 0, 7, 14).filter { pitchOf(it, 0) in (lowP - 2)..(highP + 2) }.minByOrNull { kotlin.math.abs(it - d) }!!
                } else if (strong || i == 0) {
                    // un temps fort : une note de l'accord, la plus proche (parfois un saut)
                    val cands = (lowD..highD).filter { x -> tones.any { Math.floorMod(x - it, 7) == 0 } && kotlin.math.abs(x - d) <= maxLeap }
                    if (cands.isEmpty()) d else if (rnd.nextInt(4) == 0) cands.random(rnd) else cands.minByOrNull { kotlin.math.abs(it - d) + rnd.nextDouble() }!!
                } else {
                    // un temps faible : un pas (note de passage, broderie), parfois une note de l'accord
                    val step = if (rnd.nextBoolean()) 1 else -1
                    var nd = d + step
                    if (nd > highD || nd < lowD) nd = d - step
                    if (level >= 2 && rnd.nextInt(5) == 0) nd = d + (if (rnd.nextBoolean()) 2 else -2)
                    nd.coerceIn(lowD, highD)
                }
                var p = pitchOf(d, cd)
                // niveau 3 : une broderie chromatique (la note un demi-ton en dessous, sur une valeur brève)
                if (level >= 3 && !strong && len <= 0.5 && rnd.nextInt(6) == 0 && i + 1 < pattern.size) p -= 1
                rh.add(Note(t + pos, len, p))
                pos += len
            }
            // la main gauche
            val root = 48 + rootPc + scale[Math.floorMod(cd, 7)] - (if (scale[Math.floorMod(cd, 7)] + rootPc >= 7) 12 else 0)
            var third = pitchOf(cd + 2, cd) - 12
            while (third - root > 12) third -= 12
            while (third < root) third += 12
            val fifth = root + 7
            when {
                level == 1 -> {}
                last -> lh.add(Note(t, beats.toDouble(), root))
                level == 2 -> if (beats == 4 && rnd.nextBoolean()) { lh.add(Note(t, 2.0, root)); lh.add(Note(t + 2, 2.0, fifth)) } else lh.add(Note(t, beats.toDouble(), root))
                else -> {
                    val fig = if (rnd.nextBoolean()) listOf(root, fifth, third + 12, fifth) else listOf(root, fifth, root + 12, fifth)
                    for (k in 0 until beats * 2) lh.add(Note(t + k * 0.5, 0.5, fig[k % 4]))
                }
            }
            val nameRoot = (rootPc + scale[Math.floorMod(cd, 7)]) % 12
            val quality = when {
                key.minor && cd == 4 -> ""                     // V majeur en mineur
                key.minor && cd == 1 -> "dim"
                key.minor -> if (cd in listOf(0, 3)) "m" else ""
                cd in listOf(1, 2, 5) -> "m"
                cd == 6 -> "dim"
                else -> ""
            }
            chords.append(noteName(nameRoot, key.fifths)).append(quality).append(':').append(beats).append(' ')
            t += beats
        }
        val voices = if (lh.isEmpty()) listOf(rh) else listOf(rh, lh)
        val bpm = when (level) { 1 -> 72; 2 -> 80; else -> 88 }
        val n = Math.floorMod(seed, 1000)
        return Lesson(
            "S$level-$seed", 0,
            "Déchiffrage $n — ${key.fr}", "Чтение с листа $n — ${key.ru}",
            "Niveau $level, ${key.fr}, ${if (beats == 3) "à trois temps" else "à quatre temps"}. Lis la partition sans regarder le clavier ; la tablette attend chaque note.",
            "Уровень $level, ${key.ru}, ${if (beats == 3) "на три" else "на четыре"}. Читай ноты, не глядя на клавиатуру; планшет ждёт каждую ноту.",
            bpm, emptyList(), chords.toString().trim(), bass = level == 1, beatsPerBar = beats, gen = { voices },
        )
    }

    /** L'armure de la pièce (pour écrire la partition dans le bon ton : sol bémol et non fa dièse). */
    fun fifthsOf(level: Int, seed: Int): Int {
        val rnd = Random(seed * 31 + level)
        return keysFor(level).random(rnd).fifths
    }

    private fun noteName(pc: Int, fifths: Int): String =
        (if (fifths >= 0) listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        else listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"))[pc]
}
