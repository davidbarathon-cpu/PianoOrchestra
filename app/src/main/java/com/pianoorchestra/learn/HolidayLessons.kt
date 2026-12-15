package com.pianoorchestra.learn

import com.pianoorchestra.learn.Lessons.Lesson
import com.pianoorchestra.learn.Lessons.Note
import com.pianoorchestra.learn.Lessons.chord
import com.pianoorchestra.learn.Lessons.dur
import com.pianoorchestra.learn.Lessons.parse

/**
 * Les fêtes de fin d'année : Noël et le Nouvel An, en français et en russe. Des airs du domaine public
 * (Gruber 1818, Pierpont 1857, chant anglais traditionnel, Bekman 1905), chacun en deux versions :
 * la mélodie seule (l'orchestre fait le reste) et un arrangement à deux mains écrit par programme
 * (la main droite chante avec une seconde voix sur les notes longues, la gauche fait la valse ou le « boum-tchac »).
 */
object HolidayLessons {

    const val CHAPTER = 12

    private enum class Left { WALTZ, OOMPAH }

    /** Les accords posés sur le temps : (début, fin, fondamentale, intervalles) ; « - » : pas d'accord. */
    private fun timeline(chords: String): List<Triple<Double, Double, Pair<Int, List<Int>>?>> {
        var t = 0.0
        return chords.trim().split(Regex("\\s+")).map { tok ->
            val d = dur(tok.substringAfter(':'))
            Triple(t, t + d, chord(tok.substringBefore(':'))).also { t += d }
        }
    }

    private fun tones(c: Pair<Int, List<Int>>, lo: Int, hi: Int, pcs: List<Int> = c.second) =
        (lo..hi).filter { Math.floorMod(it - c.first, 12) in pcs.map { iv -> iv % 12 } }

    /**
     * L'arrangement à deux mains. [offset] : où commence la première mesure (une levée d'un demi-temps : 0.5).
     */
    private fun arrange(melody: String, chords: String, beatsPerBar: Int, left: Left, offset: Double = 0.0): List<List<Note>> {
        val mel = parse(melody)
        val tl = timeline(chords)
        val total = tl.last().second
        fun at(t: Double) = tl.firstOrNull { t >= it.first - 1e-9 && t < it.second - 1e-9 }?.third
        // main droite : la mélodie, et une seconde voix (tierce ou sixte dessous) sur les notes longues
        val rh = ArrayList<Note>()
        for (n in mel) {
            rh.add(n)
            val c = at(n.beat) ?: continue
            if (n.len >= 1.5) {
                val below = tones(c, n.pitch - 9, n.pitch - 3).maxOrNull()
                if (below != null) rh.add(Note(n.beat, n.len, below))
            }
        }
        // main gauche : la basse sur le temps fort, l'accord ensuite
        val lh = ArrayList<Note>()
        var t = offset
        var k = 0
        while (t < total - 1e-9) {
            val c = at(t)
            if (c != null) {
                val pos = k % beatsPerBar
                val len = minOf(1.0, total - t)
                val strong = when (left) { Left.WALTZ -> pos == 0; Left.OOMPAH -> pos % 2 == 0 }
                if (strong) {
                    // la fondamentale, et la quinte dans les mesures suivantes (comme un vrai pianiste)
                    val fifth = left == Left.OOMPAH && pos == 2
                    val root = tones(c, 41, 52, listOf(if (fifth) 7 else 0)).first()
                    lh.add(Note(t, len, root))
                } else {
                    val pcs = if (c.second.size >= 4) listOf(c.second[0], c.second[1], c.second[3]) else c.second
                    for (p in tones(c, 52, 63, pcs).take(3)) lh.add(Note(t, len * 0.9, p))
                }
            }
            t += 1.0
            k++
        }
        return listOf(rh, lh)
    }

    private const val SILENT_NIGHT = "G4:3/2 A4:1/2 G4:1 E4:3 G4:3/2 A4:1/2 G4:1 E4:3 D5:2 D5:1 B4:3 C5:2 C5:1 G4:3 " +
        "A4:2 A4:1 C5:3/2 B4:1/2 A4:1 G4:3/2 A4:1/2 G4:1 E4:3 A4:2 A4:1 C5:3/2 B4:1/2 A4:1 G4:3/2 A4:1/2 G4:1 E4:3 " +
        "D5:2 D5:1 F5:3/2 D5:1/2 B4:1 C5:3 E5:3 C5:1 G4:1 E4:1 G4:3/2 F4:1/2 D4:1 C4:6"
    private const val SILENT_NIGHT_CHORDS = "C:12 G7:6 C:6 F:6 C:6 F:6 C:6 G7:6 C:6 C:3 G7:3 C:6"

    private const val JINGLE_A = "E4:1 E4:1 E4:2 E4:1 E4:1 E4:2 E4:1 G4:1 C4:3/2 D4:1/2 E4:4 " +
        "F4:1 F4:1 F4:3/2 F4:1/2 F4:1 E4:1 E4:1 E4:1/2 E4:1/2 "
    private const val JINGLE = JINGLE_A + "E4:1 D4:1 D4:1 E4:1 D4:2 G4:2 " + JINGLE_A + "G4:1 G4:1 F4:1 D4:1 C4:4"
    private const val JINGLE_CHORDS = "C:4 C:4 C:4 C:4 F:4 C:4 D7:4 G7:4 C:4 C:4 C:4 C:4 F:4 C:4 G7:4 C:4"

    private const val WISH_BODY = "C5:1 C5:1/2 D5:1/2 C5:1/2 B4:1/2 A4:1 A4:1 A4:1 D5:1 D5:1/2 E5:1/2 D5:1/2 C5:1/2 B4:1 G4:1 G4:1 " +
        "E5:1 E5:1/2 F5:1/2 E5:1/2 D5:1/2 C5:1 A4:1 G4:1/2 G4:1/2 A4:1 D5:1 B4:1 "
    private const val WISH = "R:2 G4:1 " + WISH_BODY + "C5:2 G4:1 " + WISH_BODY + "C5:3"
    private const val WISH_BARS = "C:3 F:3 D7:3 G:3 C:3 Am:3 F:1 G7:2 "
    private const val WISH_CHORDS = "-:3 " + WISH_BARS + "C:3 " + WISH_BARS + "C:3"

    private const val YOLKA_BODY = "A4:1/2 A4:1/2 G4:1/2 A4:1/2 F4:1/2 C4:1/2 C4:1/2 C4:1/2 A4:1/2 A4:1/2 Bb4:1/2 G4:1/2 " +
        "C5:1 R:1/2 C5:1/2 D5:1/2 D5:1/2 Bb4:1/2 Bb4:1/2 A4:1/2 G4:1/2 F4:1/2 F4:1/2 A4:1/2 A4:1/2 G4:1/2 A4:1/2 "
    private const val YOLKA = "C4:1/2 " + YOLKA_BODY + "F4:1 R:1/2 C4:1/2 " + YOLKA_BODY + "F4:3/2"
    private const val YOLKA_BARS = "F:2 F:2 F:1 Gm:1 C:2 Bb:2 F:2 F:1 C:1 "
    private const val YOLKA_CHORDS = "-:1/2 " + YOLKA_BARS + "F:2 " + YOLKA_BARS + "F:3/2"

    val list = listOf(
        Lesson("H01", CHAPTER, "Douce nuit — la mélodie", "«Тихая ночь» — мелодия",
            "Le chant de Noël de Franz Gruber (1818), en do majeur et à trois temps. La main droite chante, les cordes et la basse t’accompagnent. Laisse respirer les noires pointées, comme une berceuse.",
            "Рождественская песня Франца Грубера (1818), до мажор, на три четверти. Правая рука поёт, струнные и бас аккомпанируют. Дай пунктирным четвертям подышать, как в колыбельной.",
            66, listOf(SILENT_NIGHT), SILENT_NIGHT_CHORDS, beatsPerBar = 3),
        Lesson("H02", CHAPTER, "Douce nuit — à deux mains", "«Тихая ночь» — двумя руками",
            "La même nuit, arrangée pour toi : à droite l’air avec une seconde voix sur les notes tenues, à gauche une valse lente (la basse, puis l’accord deux fois). Garde la main gauche très douce.",
            "Та же ночь в обработке для тебя: справа мелодия со вторым голосом на долгих нотах, слева медленный вальс (бас, затем дважды аккорд). Левую руку держи очень мягко.",
            66, emptyList(), SILENT_NIGHT_CHORDS, bass = false, beatsPerBar = 3,
            gen = { arrange(SILENT_NIGHT, SILENT_NIGHT_CHORDS, 3, Left.WALTZ) }),
        Lesson("H03", CHAPTER, "Vive le vent (Jingle Bells) — la mélodie", "«Jingle Bells» — мелодия",
            "L’air de James Pierpont (1857), que la France chante sous le nom de « Vive le vent ». Les grelots sont dans la batterie ; toi, tu chantes le refrain à la main droite, bien en rythme.",
            "Мелодия Джеймса Пирпонта (1857), во Франции её поют как «Vive le vent». Бубенцы — в ударных, а ты поёшь припев правой рукой, ровно в ритм.",
            112, listOf(JINGLE), JINGLE_CHORDS, drums = true),
        Lesson("H04", CHAPTER, "Vive le vent — à deux mains", "«Jingle Bells» — двумя руками",
            "Le refrain avec l’accompagnement des pianistes de bal : à gauche « boum-tchac », la basse sur 1 et 3 (la fondamentale puis la quinte), l’accord sur 2 et 4. À droite, la seconde voix sur les notes longues.",
            "Припев с аккомпанементом бальных пианистов: левая рука — «бум-ча», бас на 1 и 3 (основной тон, потом квинта), аккорд на 2 и 4. Правая рука — второй голос на долгих нотах.",
            108, emptyList(), JINGLE_CHORDS, bass = false, drums = true,
            gen = { arrange(JINGLE, JINGLE_CHORDS, 4, Left.OOMPAH) }),
        Lesson("H05", CHAPTER, "We Wish You a Merry Christmas — la mélodie", "«We Wish You a Merry Christmas» — мелодия",
            "Le chant anglais traditionnel, à trois temps, deux fois de suite. Il commence par une levée : le sol avant la première mesure. Les croches doivent sonner légères et joyeuses.",
            "Традиционная английская песня на три четверти, два раза подряд. Начинается с затакта — «соль» перед первым тактом. Восьмые должны звучать легко и весело.",
            112, listOf(WISH), WISH_CHORDS, beatsPerBar = 3, drums = true),
        Lesson("H06", CHAPTER, "We Wish You a Merry Christmas — à deux mains", "«We Wish You a Merry Christmas» — двумя руками",
            "À gauche une valse vive (la basse, puis deux fois l’accord) ; à droite l’air, avec une seconde voix quand la note tient. Le ré septième de la troisième mesure apporte le fa dièse : anticipe-le.",
            "Слева живой вальс (бас, затем дважды аккорд), справа мелодия со вторым голосом на долгих нотах. Ре-септаккорд в третьем такте приносит фа-диез — будь к нему готова.",
            104, emptyList(), WISH_CHORDS, bass = false, beatsPerBar = 3, drums = true,
            gen = { arrange(WISH, WISH_CHORDS, 3, Left.WALTZ) }),
        Lesson("H07", CHAPTER, "В лесу родилась ёлочка — la mélodie", "«В лесу родилась ёлочка» — мелодия",
            "La chanson du Nouvel An russe, de Leonid Bekman (1905), en fa majeur à deux temps, deux couplets. Elle part d’une levée sur le do. N’oublie pas le si bémol.",
            "Главная новогодняя песня — музыка Леонида Бекмана (1905), фа мажор, на две четверти, два куплета. Начинается с затакта на «до». Не забудь си-бемоль.",
            100, listOf(YOLKA), YOLKA_CHORDS, beatsPerBar = 2, drums = true),
        Lesson("H08", CHAPTER, "В лесу родилась ёлочка — à deux mains", "«В лесу родилась ёлочка» — двумя руками",
            "La même ёлочка avec la main gauche en « boum-tchac » à deux temps : la basse, puis l’accord. La première mesure commence après la levée, la main gauche attend le premier la.",
            "Та же ёлочка, левая рука — «бум-ча» на две доли: бас, потом аккорд. Первый такт начинается после затакта — левая рука вступает на первом «ля».",
            96, emptyList(), YOLKA_CHORDS, bass = false, beatsPerBar = 2, drums = true,
            gen = { arrange(YOLKA, YOLKA_CHORDS, 2, Left.OOMPAH, offset = 0.5) }),
    )
}
