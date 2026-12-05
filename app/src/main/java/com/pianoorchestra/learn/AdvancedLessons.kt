package com.pianoorchestra.learn

import com.pianoorchestra.learn.Lessons.Lesson
import com.pianoorchestra.learn.Lessons.Note
import com.pianoorchestra.learn.Lessons.chord
import com.pianoorchestra.learn.Lessons.parse
import com.pianoorchestra.learn.Lessons.pitch

/**
 * Les cours pour une pianiste qui joue déjà bien : technique (Hanon, gammes, arpèges), harmonie (renversements,
 * II-V-I, cycle des quintes), styles d'accompagnement (Alberti, stride, ballade, bossa, walking bass),
 * rythme (triolets, deux contre trois, lecture dans les tons éloignés), improvisation et répertoire
 * du domaine public (Bach, Petzold, Beethoven, Satie, Pachelbel).
 * Les exercices réguliers sont écrits par programme : chaque note est juste par construction.
 */
object AdvancedLessons {

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val HARMONIC_MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 11)

    /** Le degré [d] (0 = la tonique [root]) d'une gamme, sur plusieurs octaves. */
    private fun deg(root: Int, d: Int, scale: IntArray = MAJOR): Int =
        root + Math.floorDiv(d, 7) * 12 + scale[Math.floorMod(d, 7)]

    private fun seq(pitches: List<Int>, len: Double, from: Double): List<Note> =
        pitches.mapIndexed { i, p -> Note(from + i * len, len, p) }

    // --- technique

    /** Hanon n° 1 : le motif monte sur la gamme de do, puis redescend ; la main gauche une octave plus bas. */
    private fun hanon(): List<List<Note>> {
        val rh = ArrayList<Note>()
        var t = 0.0
        for (s in 0 until 8) for (k in intArrayOf(0, 2, 3, 4, 5, 4, 3, 2)) { rh.add(Note(t, 0.25, deg(60, s + k))); t += 0.25 }
        for (s in 12 downTo 5) for (k in intArrayOf(0, -2, -3, -4, -5, -4, -3, -2)) { rh.add(Note(t, 0.25, deg(60, s + k))); t += 0.25 }
        rh.add(Note(t, 4.0, 60))
        return listOf(rh, rh.map { Note(it.beat, it.len, it.pitch - 12) })
    }

    /** Gammes sur deux octaves, à deux mains à l'octave, en croches : montée, descente, tonique tenue (4 mesures chacune). */
    private fun scales(roots: List<Int>, scale: IntArray): List<List<Note>> {
        val rh = ArrayList<Note>()
        var t = 0.0
        for (r in roots) {
            val up = (0..14).map { deg(r, it, scale) }
            val down = (13 downTo 1).map { deg(r, it, scale) }
            rh.addAll(seq(up + down, 0.5, t))
            rh.add(Note(t + 14, 2.0, r))
            t += 16.0
        }
        return listOf(rh, rh.map { Note(it.beat, it.len, it.pitch - 12) })
    }

    /** Arpèges sur deux octaves en doubles croches : une mesure par accord. */
    private fun arpeggios(chords: List<Pair<Int, List<Int>>>): List<List<Note>> {
        val rh = ArrayList<Note>()
        var t = 0.0
        for ((root, iv) in chords) {
            val tones = listOf(0, 12).flatMap { o -> iv.take(3).map { root + o + it } } + (root + 24)
            val line = tones + tones.dropLast(1).reversed()
            rh.addAll(seq(line, 0.25, t))
            rh.add(Note(t + line.size * 0.25, 4.0 - line.size * 0.25, root))
            t += 4.0
        }
        return listOf(rh, rh.map { Note(it.beat, it.len, it.pitch - 12) })
    }

    /** Gamme de do en mouvement contraire : les mains partent du même do et s'écartent de deux octaves. */
    private fun contrary(): List<List<Note>> {
        val up = (0..14).map { deg(60, it) } + (13 downTo 0).map { deg(60, it) }
        val down = (0..14).map { deg(60, -it) } + (13 downTo 0).map { deg(60, -it) }
        val rh = seq(up, 0.5, 0.0) + Note(14.5, 1.5, 60)
        val lh = seq(down, 0.5, 0.0) + Note(14.5, 1.5, 48)
        return listOf(rh.filter { it.beat < 14.5 } + Note(14.5, 1.5, 60), lh.filter { it.beat < 14.5 } + Note(14.5, 1.5, 48))
    }

    /** Gamme chromatique : deux octaves à la main droite, en doubles croches, et retour. */
    private fun chromatic(): List<List<Note>> {
        val line = (60..84).toList() + (83 downTo 61).toList()
        val rh = seq(line, 0.25, 0.0)
        val end = line.size * 0.25
        return listOf(rh + Note(end, 16.0 - end, 60))
    }

    // --- harmonie

    /** Les trois positions de quatre accords, en noires ; la main gauche tient la fondamentale. */
    private fun inversions(): List<List<Note>> {
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        var t = 0.0
        for (name in listOf("C", "F", "G", "Am")) {
            val (root, iv) = chord(name)!!
            val r = 60 + root
            val pos = listOf(iv.map { r + it }, listOf(r + iv[1], r + iv[2], r + 12), listOf(r + iv[2], r + 12, r + 12 + iv[1]), iv.map { r + 12 + it })
            pos.forEachIndexed { k, ch -> ch.forEach { rh.add(Note(t + k, 1.0, if (it > 79) it - 12 else it)) } }
            lh.add(Note(t, 4.0, 36 + root + (if (root < 5) 12 else 0)))
            t += 4.0
        }
        return listOf(rh, lh)
    }

    /** II-V-I dans quatre tons, voicings sans fondamentale à la main droite (3-5-7-9 / 7-9-3-13). */
    private fun twoFiveOne(): List<List<Note>> {
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        var t = 0.0
        for (key in listOf(0, 5, 10, 3)) {           // do, fa, si bémol, mi bémol
            var shift = key
            if (77 + shift > 79) shift -= 12
            val ii = listOf(65, 69, 72, 76).map { it + shift }        // Dm7 : fa la do mi
            val v = listOf(65, 69, 71, 76).map { it + shift }         // G7 : fa la si mi
            val i = listOf(64, 67, 71, 74).map { it + shift }         // Cmaj7 : mi sol si ré
            ii.forEach { rh.add(Note(t, 2.0, it)) }; v.forEach { rh.add(Note(t + 2, 2.0, it)) }; i.forEach { rh.add(Note(t + 4, 4.0, it)) }
            val low = { p: Int -> var x = p; while (x > 50) x -= 12; while (x < 38) x += 12; x }
            lh.add(Note(t, 2.0, low(38 + key))); lh.add(Note(t + 2, 2.0, low(43 + key))); lh.add(Note(t + 4, 4.0, low(36 + key)))
            t += 8.0
        }
        return listOf(rh, lh)
    }

    /** Cadences à quatre voix (I - IV - V7 - I) dans quatre tons : do, sol, ré, fa. */
    private fun cadences(): List<List<Note>> {
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        var t = 0.0
        val upper = listOf(listOf(64, 67, 72), listOf(65, 69, 72), listOf(65, 67, 71), listOf(64, 67, 72))
        val bass = listOf(48, 41, 43, 36)
        for (key in listOf(0, 7, 2, 5)) {
            val s = if (key > 4) key - 12 else key
            upper.forEachIndexed { k, ch -> ch.forEach { rh.add(Note(t + k * 2, 2.0, it + s)) } }
            bass.forEachIndexed { k, b -> lh.add(Note(t + k * 2, 2.0, b + s)) }
            t += 8.0
        }
        return listOf(rh, lh)
    }

    /** Le cycle des quintes en septièmes de dominante : la tierce et la septième descendent d'un demi-ton à chaque accord. */
    private fun cycle(): List<List<Note>> {
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        val roots = listOf(48, 41, 46, 39, 44, 37, 42, 47, 40, 45, 38, 43)
        roots.forEachIndexed { k, r ->
            val a = 64 - k
            val b = 70 - k
            rh.add(Note(k * 2.0, 2.0, a)); rh.add(Note(k * 2.0, 2.0, b))
            lh.add(Note(k * 2.0, 2.0, r))
        }
        rh.add(Note(24.0, 4.0, 64)); rh.add(Note(24.0, 4.0, 70)); lh.add(Note(24.0, 4.0, 48))
        return listOf(rh, lh)
    }

    // --- accompagnement

    /** Basse d'Alberti (grave, aigu, médium, aigu) sous une mélodie classique. */
    private fun alberti(): List<List<Note>> {
        val pat = mapOf(
            "C" to listOf(48, 55, 52, 55), "G7" to listOf(47, 53, 50, 53), "F" to listOf(48, 57, 53, 57),
        )
        val bars = listOf("C", "G7", "C", "F", "C", "G7", "G7", "C")
        val lh = ArrayList<Note>()
        bars.forEachIndexed { b, c -> repeat(2) { h -> pat[c]!!.forEachIndexed { i, p -> lh.add(Note(b * 4.0 + h * 2 + i * 0.5, 0.5, p)) } } }
        val rh = parse("E5:2 G5:1 E5:1 D5:2 F5:1 D5:1 C5:1 E5:1 G5:1 C6:1 A5:2 F5:2 G5:1 E5:1 C5:1 E5:1 D5:1 F5:1 B4:1 D5:1 D5:2 G4:2 C5:4")
        return listOf(rh, lh.filter { it.beat < 28.0 } + listOf(Note(28.0, 4.0, 48), Note(28.0, 4.0, 55), Note(28.0, 4.0, 64)))
    }

    /** Stride : la basse grave sur 1 et 3, l'accord au médium sur 2 et 4 ; la mélodie par-dessus. */
    private fun stride(): List<List<Note>> {
        val prog = listOf("C" to listOf(36, 43), "A7" to listOf(33, 40), "Dm7" to listOf(38, 45), "G7" to listOf(31, 38))
        val chordsMid = mapOf("C" to listOf(52, 55, 60), "A7" to listOf(49, 55, 57), "Dm7" to listOf(53, 57, 60), "G7" to listOf(53, 55, 59))
        val lh = ArrayList<Note>()
        for (rep in 0 until 2) prog.forEachIndexed { i, (name, low) ->
            val t = (rep * 4 + i) * 4.0
            lh.add(Note(t, 1.0, low[0])); chordsMid[name]!!.forEach { lh.add(Note(t + 1, 1.0, it)) }
            lh.add(Note(t + 2, 1.0, low[1])); chordsMid[name]!!.forEach { lh.add(Note(t + 3, 1.0, it)) }
        }
        val rh = parse("E5:1 G5:1 C6:2 C#6:1 A5:1 E5:2 F5:1 A5:1 D6:1 C6:1 B5:2 G5:2 " +
            "E5:1/2 F5:1/2 G5:1 E5:1 C5:1 E5:1 C#5:1 G5:2 F5:1 E5:1 D5:1 A5:1 G5:4")
        return listOf(rh, lh)
    }

    /** Ballade : la main gauche en arpèges larges (1-5-8-10), la main droite chante. */
    private fun ballad(): List<List<Note>> {
        val roots = listOf(45, 41, 48, 43, 45, 41, 48, 43)
        val minor = setOf(0, 4)
        val lh = ArrayList<Note>()
        roots.forEachIndexed { b, r ->
            val third = if (b in minor) 15 else 16
            listOf(0, 7, 12, third, 12, 7, 12, 7).forEachIndexed { i, iv -> lh.add(Note(b * 4.0 + i * 0.5, 0.5, r + iv)) }
        }
        val rh = parse("E5:2 C5:1 B4:1 A4:2 C5:2 G4:2 E5:1 D5:1 D5:4 E5:2 C5:1 B4:1 A4:2 F5:2 E5:2 G5:2 D5:4")
        return listOf(rh, lh)
    }

    /** Bossa nova : basse fondamentale-quinte, accords syncopés à la main droite. */
    private fun bossa(): List<List<Note>> {
        val prog = listOf(
            Triple(38, 45, listOf(65, 69, 72, 76)),   // Dm7
            Triple(43, 50, listOf(65, 69, 71, 76)),   // G7
            Triple(36, 43, listOf(64, 67, 71, 74)),   // Cmaj7
            Triple(36, 43, listOf(64, 67, 71, 74)),
        )
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        for (rep in 0 until 2) prog.forEachIndexed { i, (root, fifth, voicing) ->
            val t = (rep * 4 + i) * 4.0
            lh.add(Note(t, 1.5, root)); lh.add(Note(t + 1.5, 0.5, fifth)); lh.add(Note(t + 2, 2.0, fifth))
            val hits = if (i % 2 == 0) listOf(0.0, 1.5, 3.0) else listOf(0.5, 2.0, 3.5)
            for (h in hits) voicing.forEach { rh.add(Note(t + h, 0.5, it)) }
        }
        return listOf(rh, lh)
    }

    /** Blues en fa : walking bass à la main gauche, accords « shell » (tierce et septième) sur 2 et 4. */
    private fun walking(): List<List<Note>> {
        val bars = listOf("F7", "Bb7", "F7", "F7", "Bb7", "Bb7", "F7", "F7", "C7", "Bb7", "F7", "C7")
        val rootOf = mapOf("F7" to 41, "Bb7" to 46, "C7" to 36)
        val shell = mapOf("F7" to listOf(63, 69), "Bb7" to listOf(62, 68), "C7" to listOf(64, 70))
        val lh = ArrayList<Note>()
        val rh = ArrayList<Note>()
        bars.forEachIndexed { b, c ->
            val r = rootOf[c]!!
            val next = rootOf[bars[(b + 1) % bars.size]]!!
            val walk = listOf(r, r + 4, r + 7, next + (if (next > r + 7) -1 else 1))
            walk.forEachIndexed { i, p -> lh.add(Note(b * 4.0 + i, 1.0, p)) }
            for (h in listOf(1.0, 3.0)) shell[c]!!.forEach { rh.add(Note(b * 4.0 + h, if (b == bars.size - 1 && h == 3.0) 1.0 else 0.5, it)) }
        }
        return listOf(rh, lh)
    }

    // --- rythme

    /** Triolets de croches : accords brisés montants et descendants, la main gauche en blanches. */
    private fun triplets(): List<List<Note>> {
        val chords = listOf("C", "Am", "F", "G", "C", "Am", "Dm", "G")
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        chords.forEachIndexed { b, n ->
            val (root, iv) = chord(n)!!
            val r = 60 + root - (if (root > 7) 12 else 0)
            val tones = iv.map { r + it }
            val line = tones + (tones[0] + 12) + tones.drop(1).reversed() + tones + (tones[0] + 12) + tones.drop(1).reversed()
            line.take(12).forEachIndexed { i, p -> rh.add(Note(b * 4.0 + i / 3.0, 1.0 / 3, p)) }
            lh.add(Note(b * 4.0, 2.0, 36 + root + (if (root < 4) 12 else 0)))
            lh.add(Note(b * 4.0 + 2, 2.0, 43 + root - (if (root > 4) 12 else 0)))
        }
        return listOf(rh, lh)
    }

    /** Deux contre trois : main droite en croches, main gauche en triolets. */
    private fun twoAgainstThree(): List<List<Note>> {
        val chords = listOf("C", "G", "Am", "F", "C", "G", "F", "C")
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        chords.forEachIndexed { b, n ->
            val (root, iv) = chord(n)!!
            val r = 48 + root - (if (root > 7) 12 else 0)
            val arp = listOf(r, r + iv[1], r + iv[2])
            for (beat in 0 until 4) arp.forEachIndexed { i, p -> lh.add(Note(b * 4.0 + beat + i / 3.0, 1.0 / 3, p)) }
            val top = 72 + root - (if (root > 4) 12 else 0)
            val mel = listOf(top + iv[2] - 12, top, top + iv[1], top, top + iv[2] - 12, top + iv[1], top, top + iv[1] - 12)
            mel.forEachIndexed { i, p -> rh.add(Note(b * 4.0 + i * 0.5, 0.5, p)) }
        }
        return listOf(rh, lh)
    }

    // --- répertoire

    /** Bach, Prélude en do majeur (Clavier bien tempéré, livre I, BWV 846), mesures 1 à 11, et un accord final. */
    private fun bachPrelude(): List<List<Note>> {
        val bars = listOf(
            "C4 E4 G4 C5 E5", "C4 D4 A4 D5 F5", "B3 D4 G4 D5 F5", "C4 E4 G4 C5 E5", "C4 E4 A4 E5 A5",
            "C4 D4 F#4 A4 D5", "B3 D4 G4 D5 G5", "B3 C4 E4 G4 C5", "A3 C4 E4 G4 C5", "D3 A3 D4 F#4 C5", "G3 B3 D4 G4 B4",
        )
        val rh = ArrayList<Note>()
        val lh = ArrayList<Note>()
        bars.forEachIndexed { b, s ->
            val p = s.split(" ").map { pitch(it) }
            for (h in 0 until 2) {
                val t = b * 4.0 + h * 2
                lh.add(Note(t, 2.0, p[0]))
                lh.add(Note(t + 0.25, 1.75, p[1]))
                listOf(p[2], p[3], p[4], p[2], p[3], p[4]).forEachIndexed { i, x -> rh.add(Note(t + 0.5 + i * 0.25, 0.25, x)) }
            }
        }
        val end = bars.size * 4.0
        listOf("C3", "C4").forEach { lh.add(Note(end, 4.0, pitch(it))) }
        listOf("E4", "G4", "C5").forEach { rh.add(Note(end, 4.0, pitch(it))) }
        return listOf(rh, lh)
    }

    /** Pachelbel, Canon en ré : la basse obstinée à gauche, deux variations à droite. */
    private fun canon(): List<List<Note>> {
        val bass = "D3:2 A2:2 B2:2 F#2:2 G2:2 D2:2 G2:2 A2:2"
        val lh = parse(bass) + parse(bass, 16.0) + parse("D3:4", 32.0)
        val rh = ArrayList<Note>()
        rh.addAll(parse("F#5:2 E5:2 D5:2 C#5:2 B4:2 A4:2 B4:2 C#5:2"))
        val chords = listOf(listOf(62, 66, 69), listOf(61, 64, 69), listOf(59, 62, 66), listOf(61, 66, 69),
            listOf(59, 62, 67), listOf(62, 66, 69), listOf(59, 62, 67), listOf(61, 64, 69))
        chords.forEachIndexed { i, c ->
            listOf(c[0], c[1], c[2], c[1]).forEachIndexed { k, p -> rh.add(Note(16.0 + i * 2 + k * 0.5, 0.5, p + 12)) }
        }
        listOf(66, 69, 74).forEach { rh.add(Note(32.0, 4.0, it)) }
        return listOf(rh, lh)
    }

    val list = listOf(
        // 6. technique
        Lesson("A01", 6, "Hanon n° 1", "Ганон, упражнение № 1",
            "L’exercice de délié le plus célèbre : le motif monte degré par degré puis redescend, les deux mains à l’octave. Doigts 1-2-3-4-5-4-3-2 en montant (5-4-3-2-1-2-3-4 à gauche). Commence à 70 %, active « tempo progressif » sur une boucle, vise l’égalité parfaite des doubles croches.",
            "Самое известное упражнение на беглость: мотив поднимается по ступеням и спускается, руки в октаву. Пальцы 1-2-3-4-5-4-3-2 вверх (левая 5-4-3-2-1-2-3-4). Начни с 70 %, включи «постепенный темп» на петле, добивайся идеально ровных шестнадцатых.",
            76, emptyList(), "C:4 C:4 C:4 C:4 C:4 C:4 C:4 C:4 C:4", bass = false, gen = ::hanon),
        Lesson("A02", 6, "Gammes majeures : sol, ré, fa, si bémol", "Мажорные гаммы: соль, ре, фа, си-бемоль",
            "Deux octaves, deux mains à l’octave, en croches. Sol et ré : pouce sur la tonique, passage après le 3 et après le 4. Fa : à droite 1-2-3-4 puis pouce sur do. Si bémol : à droite on commence avec le 4, à gauche avec le 3 ; les pouces se retrouvent sur do et fa.",
            "Две октавы, руки в октаву, восьмыми. Соль и ре: большой палец на тонике, подкладывание после 3-го и после 4-го. Фа: правая 1-2-3-4, затем большой на «до». Си-бемоль: правая начинает 4-м пальцем, левая 3-м; большие пальцы встречаются на «до» и «фа».",
            84, emptyList(), "G:16 D:16 F:16 Bb:16", bass = false, gen = { scales(listOf(67, 62, 65, 58), intArrayOf(0, 2, 4, 5, 7, 9, 11)) }),
        Lesson("A03", 6, "Gammes mineures harmoniques : la, mi, ré", "Гармонические минорные гаммы: ля, ми, ре",
            "La septième haussée (sol dièse, ré dièse, do dièse) donne l’intervalle d’un ton et demi entre les deux derniers degrés : garde la main souple sur ce saut. Même doigté que les gammes majeures correspondantes.",
            "Повышенная седьмая ступень (соль-диез, ре-диез, до-диез) даёт увеличенную секунду между последними ступенями — держи руку свободной на этом шаге. Аппликатура как в одноимённых мажорных гаммах.",
            80, emptyList(), "Am:16 Em:16 Dm:16", bass = false, gen = { scales(listOf(57, 64, 62), intArrayOf(0, 2, 3, 5, 7, 8, 11)) }),
        Lesson("A04", 6, "Arpèges sur deux octaves", "Арпеджио на две октавы",
            "Do, sol, fa, la mineur, ré mineur, mi mineur : 1-2-3 puis le pouce passe sous le 3 (sous le 4 quand la main l’exige). Le coude guide le déplacement latéral, le poignet reste souple, pas de « trou » au passage du pouce.",
            "До, соль, фа, ля минор, ре минор, ми минор: 1-2-3, затем большой палец подкладывается под 3-й (или под 4-й, если нужно). Локоть ведёт руку вбок, запястье свободно, без «провала» при подкладывании.",
            72, emptyList(), "C:4 G:4 F:4 Am:4 Dm:4 Em:4", bass = false,
            gen = { arpeggios(listOf("C", "G", "F", "Am", "Dm", "Em").map { n -> chord(n)!!.let { (r, iv) -> (60 + r - (if (r > 7) 12 else 0)) to iv } }) }),
        Lesson("A05", 6, "Mouvement contraire et gamme chromatique", "Противоположное движение и хроматическая гамма",
            "D’abord la gamme de do en mouvement contraire : les mains partent du même do, s’écartent de deux octaves et reviennent ; les pouces passent en même temps. Puis la chromatique (leçon suivante dans la même série) : 3 sur les touches noires, pouce sur les blanches, 2 entre mi-fa et si-do à la montée.",
            "Сначала гамма до мажор в противоположном движении: руки начинают с одного «до», расходятся на две октавы и возвращаются; большие пальцы подкладываются одновременно. Затем хроматическая гамма: 3-й палец на чёрных, большой на белых, 2-й между ми-фа и си-до.",
            80, emptyList(), "C:16", bass = false, gen = ::contrary),
        Lesson("A06", 6, "Gamme chromatique", "Хроматическая гамма",
            "Deux octaves à la main droite en doubles croches, et retour. Doigté 1-3 sur chaque paire blanche-noire, 1-2 sur mi-fa et si-do. Garde la main près des touches noires.",
            "Две октавы правой рукой шестнадцатыми и обратно. Аппликатура 1-3 на каждой паре белая-чёрная, 1-2 на ми-фа и си-до. Держи руку ближе к чёрным клавишам.",
            72, emptyList(), "C:16", bass = false, gen = ::chromatic),

        // 7. harmonie
        Lesson("A07", 7, "Les trois positions des accords", "Три положения аккордов",
            "Chaque accord dans ses trois positions, en remontant : état fondamental, premier renversement, deuxième, puis à l’octave. Écoute comme la couleur change avec la note du dessus ; c’est la base des enchaînements fluides.",
            "Каждый аккорд в трёх положениях вверх: основной вид, секстаккорд, квартсекстаккорд и снова от октавы. Слушай, как меняется окраска с верхней нотой — это основа плавного голосоведения.",
            80, emptyList(), "C:4 F:4 G:4 Am:4", bass = false, gen = ::inversions),
        Lesson("A08", 7, "Cadences à quatre voix", "Каденции в четырёхголосии",
            "I – IV – V7 – I en do, sol, ré et fa, en conduisant les voix au plus court : la note commune reste, les autres bougent d’un degré. La sensible monte à la tonique, la septième descend.",
            "I – IV – V7 – I в до, соль, ре и фа с плавным голосоведением: общий звук остаётся, остальные движутся на ступень. Вводный тон идёт вверх к тонике, септима — вниз.",
            72, emptyList(), "-:32", bass = false, gen = ::cadences),
        Lesson("A09", 7, "II – V – I jazz dans quatre tons", "Джазовый II – V – I в четырёх тональностях",
            "Voicings sans fondamentale à la main droite (3-5-7-9 puis 7-9-3-13), la basse à gauche : do, fa, si bémol, mi bémol. Entre II et V une seule note bouge (le do descend au si) : c’est tout le secret de ces enchaînements.",
            "Аккорды без основного тона в правой руке (3-5-7-9, затем 7-9-3-13), бас в левой: до, фа, си-бемоль, ми-бемоль. Между II и V двигается одна нота (до спускается в си) — в этом весь секрет.",
            84, emptyList(), "-:32", bass = false, drums = true, gen = ::twoFiveOne),
        Lesson("A10", 7, "Le cycle des quintes", "Квинтовый круг",
            "Douze septièmes de dominante en descendant par quintes : C7, F7, B♭7, E♭7… La main droite ne joue que la tierce et la septième, qui descendent d’un demi-ton à chaque accord. Un réflexe à acquérir pour tous les standards.",
            "Двенадцать доминантсептаккордов по квинтам вниз: C7, F7, B♭7, E♭7… Правая рука играет только терцию и септиму, которые спускаются на полтона с каждым аккордом. Нужный рефлекс для любых стандартов.",
            80, emptyList(), "-:28", bass = false, drums = true, gen = ::cycle),

        // 8. accompagnement
        Lesson("A11", 8, "Basse d’Alberti", "Альбертиевы басы",
            "L’accompagnement de Mozart et Haydn : grave, aigu, médium, aigu, très égal et piano, la mélodie chantée au-dessus. La main gauche ne bouge presque pas : do-sol-mi-sol, si-fa-ré-fa, do-la-fa-la.",
            "Аккомпанемент Моцарта и Гайдна: нижний, верхний, средний, верхний — очень ровно и тихо, мелодия поёт сверху. Левая рука почти не двигается: до-соль-ми-соль, си-фа-ре-фа, до-ля-фа-ля.",
            92, emptyList(), "-:32", bass = false, gen = ::alberti),
        Lesson("A12", 8, "Ballade : arpèges larges à la main gauche", "Баллада: широкие арпеджио левой рукой",
            "Fondamentale, quinte, octave, dixième : la main gauche s’ouvre sur plus d’une octave et fait sonner tout le piano, avec la pédale à chaque accord. La droite chante par-dessus, legato.",
            "Основной тон, квинта, октава, децима: левая рука раскрывается шире октавы и наполняет звуком весь рояль, педаль на каждый аккорд. Правая поёт сверху, легато.",
            76, emptyList(), "Am:4 F:4 C:4 G:4 Am:4 F:4 C:4 G:4", bass = false, gen = ::ballad),
        Lesson("A13", 8, "Stride", "Страйд",
            "Le piano de Harlem : basse grave sur 1 et 3, accord au médium sur 2 et 4. La main gauche saute sans regarder ; vise d’abord la basse, l’accord vient tout seul. Grille I – VI – II – V.",
            "Гарлемский рояль: низкий бас на 1 и 3, аккорд в середине на 2 и 4. Левая рука прыгает не глядя — сначала цель бас, аккорд найдётся сам. Гармония I – VI – II – V.",
            96, emptyList(), "-:32", bass = false, drums = true, gen = ::stride),
        Lesson("A14", 8, "Bossa nova", "Босса-нова",
            "Basse fondamentale-quinte à gauche, accords à quatre sons syncopés à droite (une mesure sur le temps, une à contretemps). Léger, sans accent, le pouce droit très doux.",
            "Бас «основной тон – квинта» в левой, синкопированные четырёхзвучные аккорды в правой (такт на долю, такт против доли). Легко, без акцентов, большой палец правой руки очень мягкий.",
            120, emptyList(), "-:32", bass = false, drums = true, gen = ::bossa),
        Lesson("A15", 8, "Blues en fa : walking bass", "Блюз в фа: walking bass",
            "Douze mesures : la main gauche marche en noires (fondamentale, tierce, quinte, note d’approche), la droite place la tierce et la septième sur 2 et 4. C’est l’accompagnement de base du jazz.",
            "Двенадцать тактов: левая рука «шагает» четвертями (основной тон, терция, квинта, подход), правая ставит терцию и септиму на 2 и 4. Это основа джазового аккомпанемента.",
            108, emptyList(), "-:48", bass = false, drums = true, gen = ::walking),

        // 9. rythme et lecture
        Lesson("A16", 9, "Triolets", "Триоли",
            "Accords brisés en triolets de croches à droite, blanches à gauche. Compte « 1-et-a, 2-et-a » : trois notes parfaitement égales par temps, sans accentuer la première.",
            "Ломаные аккорды триолями восьмых в правой, половинные в левой. Считай «раз-и-а, два-и-а»: три абсолютно ровные ноты на долю, без акцента на первой.",
            72, emptyList(), "C:4 Am:4 F:4 G:4 C:4 Am:4 Dm:4 G:4", bass = false, gen = ::triplets),
        Lesson("A17", 9, "Deux contre trois", "Два против трёх",
            "Main droite en croches, main gauche en triolets : la première note tombe ensemble, la deuxième croche tombe entre la deuxième et la troisième note du triolet. Pense « nice cup of tea » ou « pas-sez la mon-naie ».",
            "Правая рука восьмыми, левая триолями: первые ноты вместе, вторая восьмая — между второй и третьей нотой триоли. Помогает фраза «не-сла-дко-е».",
            60, emptyList(), "C:4 G:4 Am:4 F:4 C:4 G:4 F:4 C:4", bass = false, gen = ::twoAgainstThree),
        Lesson("A18", 9, "Syncopes", "Синкопы",
            "Des notes qui tombent entre les temps et se prolongent sur le temps suivant. Garde la pulsation dans la main gauche (noires bien régulières) et laisse la droite « respirer » en avance.",
            "Ноты, которые звучат между долями и продолжаются на следующую. Держи пульс в левой руке (ровные четверти), а правая пусть «дышит» с опережением.",
            88, listOf(
                "E5:1/2 G5:1 E5:1 D5:1 C5:1/2 C5:1/2 E5:1 C5:1 B4:1 A4:1/2 A4:1/2 C5:1 F5:1 E5:1 D5:1/2 D5:1/2 G5:1 F5:1 D5:1 B4:1/2 " +
                    "E5:1/2 G5:1 E5:1 D5:1 C5:1/2 C5:1/2 E5:1 C5:1 B4:1 A4:1/2 A4:1/2 C5:1 F5:1 E5:1 D5:1/2 C5:4",
                "C3:1 C3:1 C3:1 C3:1 A2:1 A2:1 A2:1 A2:1 F2:1 F2:1 F2:1 F2:1 G2:1 G2:1 G2:1 G2:1 C3:1 C3:1 C3:1 C3:1 A2:1 A2:1 A2:1 A2:1 F2:1 F2:1 F2:1 F2:1 C3:4"),
            "C:4 Am:4 F:4 G:4 C:4 Am:4 F:4 C:4", bass = false, drums = true),
        Lesson("A19", 9, "Lire en mi majeur (4 dièses)", "Чтение в ми мажоре (4 диеза)",
            "Fa, do, sol et ré dièses. Lis la partition (bouton « Partition ») avec « Sans aide » activé : la tablette n’allume plus les touches, elle attend juste la bonne note.",
            "Фа, до, соль и ре-диез. Читай по нотам (кнопка «Ноты») с включённым «Без подсказок»: планшет больше не подсвечивает клавиши, а только ждёт правильную ноту.",
            84, listOf(
                "E4:1 G#4:1 B4:1 E5:1 D#5:1 C#5:1 B4:1 A4:1 G#4:1 B4:1 E5:1 G#5:1 F#5:4 E5:1 C#5:1 A4:1 C#5:1 B4:1 G#4:1 E4:1 G#4:1 F#4:1 A4:1 D#5:1 F#5:1 E5:4",
                "E3:4 B2:4 E3:4 B2:4 A2:4 E3:4 B2:4 E3:4"),
            "E:4 B:4 E:4 B:4 A:4 E:4 B:4 E:4", bass = false),
        Lesson("A20", 9, "Lire en la bémol majeur (4 bémols)", "Чтение в ля-бемоль мажоре (4 бемоля)",
            "Si, mi, la et ré bémols : la même mélodie qu’en mi majeur, quatre demi-tons plus haut, mais une toute autre géographie sous les doigts. Toujours avec « Sans aide ».",
            "Си, ми, ля и ре-бемоль: та же мелодия, что в ми мажоре, на четыре полутона выше, но совсем другая «география» под пальцами. Снова «Без подсказок».",
            84, listOf(
                "E4:1 G#4:1 B4:1 E5:1 D#5:1 C#5:1 B4:1 A4:1 G#4:1 B4:1 E5:1 G#5:1 F#5:4 E5:1 C#5:1 A4:1 C#5:1 B4:1 G#4:1 E4:1 G#4:1 F#4:1 A4:1 D#5:1 F#5:1 E5:4",
                "E3:4 B2:4 E3:4 B2:4 A2:4 E3:4 B2:4 E3:4"),
            "E:4 B:4 E:4 B:4 A:4 E:4 B:4 E:4", bass = false, transpose = 4),

        // 10. improviser plus loin
        Lesson("A21", 10, "Blues en do : la gamme blues", "Блюз в до: блюзовая гамма",
            "Do, mi bémol, fa, fa dièse, sol, si bémol : six notes qui sonnent sur toute la grille de douze mesures. Joue la phrase d’exemple, puis enlève « Attends-moi », relance et réponds-lui avec tes propres phrases ; laisse de l’air entre elles.",
            "До, ми-бемоль, фа, фа-диез, соль, си-бемоль: шесть нот, которые звучат на всей двенадцатитактовой сетке. Сыграй пример, потом выключи «Подожди меня», запусти снова и отвечай своими фразами — с паузами между ними.",
            96, listOf("G4:1/2 Bb4:1/2 C5:1 Eb5:1/2 C5:1/2 Bb4:1 C5:4 R:4 G4:1/2 Bb4:1/2 C5:1 Eb5:1/2 F5:1/2 F#5:1/2 G5:1/2 Eb5:1 C5:3 R:4 " +
                "Eb5:1/2 F5:1/2 Eb5:1/2 C5:1/2 Bb4:1 G4:1 C5:4 R:4 G5:1 F#5:1/2 F5:1/2 Eb5:1 C5:1 Bb4:1/2 G4:1/2 Bb4:1 C5:2 C5:4"),
            "C7:4 F7:4 C7:4 C7:4 F7:4 F7:4 C7:4 C7:4 G7:4 F7:4 C7:4 G7:4", drums = true),
        Lesson("A22", 10, "Le mode dorien", "Дорийский лад",
            "Sur Dm7 puis Em7, la gamme de ré dorien (les touches blanches de ré à ré) et sa sixte majeure (si) qui donne la couleur « modale ». Joue l’exemple puis improvise en t’appuyant sur ré, fa, la et si.",
            "На Dm7 и Em7 — ре дорийский (белые клавиши от ре до ре) с большой секстой (си), которая даёт «модальную» окраску. Сыграй пример, затем импровизируй, опираясь на ре, фа, ля и си.",
            100, listOf("D5:1 F5:1/2 A5:1/2 B5:1 A5:1 G5:1/2 F5:1/2 E5:1 D5:2 R:4 E5:1 G5:1/2 B5:1/2 C6:1 B5:1 A5:1/2 G5:1/2 F#5:1 E5:2 R:4 " +
                "A5:1/2 B5:1/2 A5:1/2 F5:1/2 D5:1 B4:1 C5:1 D5:1 F5:2 R:4 B4:1 C5:1 D5:1 E5:1 F5:2 E5:1 D5:1 D5:4"),
            "Dm7:8 Em7:16 Dm7:24", drums = true),

        // 11. répertoire (domaine public)
        Lesson("A23", 11, "Bach : Prélude en do majeur (BWV 846)", "Бах: Прелюдия до мажор (BWV 846)",
            "Les onze premières mesures du premier prélude du Clavier bien tempéré. La main gauche tient ses deux notes, la droite déroule le même dessin deux fois par mesure : tout est dans l’égalité et dans la conduite de la note du dessus d’un accord à l’autre.",
            "Первые одиннадцать тактов первой прелюдии «Хорошо темперированного клавира». Левая рука держит свои две ноты, правая дважды за такт повторяет один рисунок: всё дело в ровности и в ведении верхнего голоса от аккорда к аккорду.",
            66, emptyList(), "-:48", bass = false, gen = ::bachPrelude),
        Lesson("A24", 11, "Menuet en sol (Petzold)", "Менуэт соль мажор (Петцольд)",
            "Le menuet du Petit livre d’Anna Magdalena Bach, à trois temps, avec une basse simplifiée. Croches legato, noires légèrement détachées ; la première note de chaque mesure un peu plus appuyée.",
            "Менуэт из «Нотной тетради Анны Магдалены Бах», на три, с упрощённым басом. Восьмые легато, четверти слегка отрывисто; первая нота такта чуть весомее.",
            108, listOf(
                "D5:1 G4:1/2 A4:1/2 B4:1/2 C5:1/2 D5:1 G4:1 G4:1 E5:1 C5:1/2 D5:1/2 E5:1/2 F#5:1/2 G5:1 G4:1 G4:1 " +
                    "C5:1 D5:1/2 C5:1/2 B4:1/2 A4:1/2 B4:1 C5:1/2 B4:1/2 A4:1/2 G4:1/2 F#4:1 G4:1/2 A4:1/2 B4:1/2 G4:1/2 A4:3 " +
                    "D5:1 G4:1/2 A4:1/2 B4:1/2 C5:1/2 D5:1 G4:1 G4:1 E5:1 C5:1/2 D5:1/2 E5:1/2 F#5:1/2 G5:1 G4:1 G4:1 " +
                    "C5:1 D5:1/2 C5:1/2 B4:1/2 A4:1/2 B4:1 C5:1/2 B4:1/2 A4:1/2 G4:1/2 A4:1 B4:1/2 A4:1/2 G4:1/2 F#4:1/2 G4:3",
                "G3:3 B3:3 C4:3 B3:3 A3:3 G3:3 D3:3 D3:3 G3:3 B3:3 C4:3 B3:3 A3:3 G3:3 D3:3 G2:3"),
            "-:48", bass = false, beatsPerBar = 3),
        Lesson("A25", 11, "Beethoven : Lettre à Élise (début)", "Бетховен: «К Элизе» (начало)",
            "Le thème, écrit ici en croches à trois temps (l’original est en doubles croches à 3/8). Le mi – ré dièse doit rester léger, les arpèges de la main gauche passent le relais à la droite sans trou.",
            "Тема, записанная здесь восьмыми на три (в оригинале шестнадцатые в 3/8). Ми – ре-диез лёгкие, арпеджио левой руки передают звук правой без провалов.",
            132, listOf(
                "R:2 E5:1/2 D#5:1/2 E5:1/2 D#5:1/2 E5:1/2 B4:1/2 D5:1/2 C5:1/2 A4:1 R:1/2 C4:1/2 E4:1/2 A4:1/2 B4:1 R:1/2 E4:1/2 G#4:1/2 B4:1/2 " +
                    "C5:1 R:1/2 E4:1/2 E5:1/2 D#5:1/2 E5:1/2 D#5:1/2 E5:1/2 B4:1/2 D5:1/2 C5:1/2 A4:1 R:1/2 C4:1/2 E4:1/2 A4:1/2 B4:1 R:1/2 E4:1/2 C5:1/2 B4:1/2 A4:3",
                "R:6 A2:1/2 E3:1/2 A3:1/2 R:3/2 E2:1/2 E3:1/2 G#3:1/2 R:3/2 A2:1/2 E3:1/2 A3:1/2 R:3/2 R:3 A2:1/2 E3:1/2 A3:1/2 R:3/2 E2:1/2 E3:1/2 G#3:1/2 R:3/2 A2:1/2 E3:1/2 A3:1/2 R:3/2"),
            "-:27", bass = false, beatsPerBar = 3),
        Lesson("A26", 11, "Satie : Gymnopédie n° 1 (début)", "Сати: Гимнопедия № 1 (начало)",
            "Lent et douloureux. La main gauche alterne basse et accord (sol – accord de sol majeur 7, ré – accord de ré majeur 7) ; la droite entre à la cinquième mesure, très chantée. Pédale à chaque basse.",
            "Медленно и скорбно. Левая рука чередует бас и аккорд (соль — G maj7, ре — D maj7); правая вступает в пятом такте, очень певуче. Педаль на каждый бас.",
            72, listOf(
                "R:12 R:1 F#5:1 A5:1 G5:1 F#5:1 C#5:1 B4:1 C#5:1 D5:1 A4:3 F#4:12",
                "G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2 G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2 G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2 " +
                    "G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2 G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2 G2:1 B3+D4+F#4:2 D2:1 A3+C#4+F#4:2"),
            "-:36", bass = false, beatsPerBar = 3),
        Lesson("A27", 11, "Pachelbel : Canon en ré", "Пахельбель: Канон ре мажор",
            "La basse obstinée de huit notes à gauche, et à droite deux variations : la ligne en blanches qui descend, puis les accords brisés en croches. Fais chanter la basse, elle porte tout le morceau.",
            "Остинатный бас из восьми нот в левой руке, а в правой — две вариации: нисходящая линия половинными и ломаные аккорды восьмыми. Пусть бас поёт — на нём держится вся пьеса.",
            72, emptyList(), "D:2 A:2 Bm:2 F#m:2 G:2 D:2 G:2 A:2 D:2 A:2 Bm:2 F#m:2 G:2 D:2 G:2 A:2 D:4", bass = false, gen = ::canon),
        Lesson("A28", 11, "Greensleeves (air anglais)", "«Greensleeves» (английская песня)",
            "L’air anglais du XVIᵉ siècle, en la mineur, à 6/8 (écrit ici à 3/4 en croches). La main droite chante avec ses rythmes pointés, la main gauche pose la basse en noires pointées ; le sol dièse donne la couleur ancienne.",
            "Английская песня XVI века, ля минор, на 6/8 (здесь записана на 3/4 восьмыми). Правая рука поёт с пунктирным ритмом, левая ставит бас четвертями с точкой; соль-диез даёт старинную окраску.",
            100, listOf(
                "R:5/2 A4:1/2 C5:1 D5:1/2 E5:3/4 F5:1/4 E5:1/2 D5:1 B4:1/2 G4:3/4 A4:1/4 B4:1/2 C5:1 A4:1/2 A4:3/4 G#4:1/4 A4:1/2 B4:1 G#4:1/2 E4:1 A4:1/2 " +
                    "C5:1 D5:1/2 E5:3/4 F5:1/4 E5:1/2 D5:1 B4:1/2 G4:3/4 A4:1/4 B4:1/2 C5:3/4 B4:1/4 A4:1/2 G#4:3/4 F#4:1/4 G#4:1/2 A4:3/2 A4:3/2",
                "R:3 A2:3/2 E3:3/2 G2:3/2 D3:3/2 A2:3/2 E3:3/2 E2:3/2 B2:3/2 A2:3/2 E3:3/2 G2:3/2 D3:3/2 A2:3/2 E2:3/2 A2:3"),
            "-:3 Am:3 G:3 Am:3 E:3 Am:3 G:3 Am:3/2 E:3/2 Am:3", bass = false, beatsPerBar = 3),
    )
}
