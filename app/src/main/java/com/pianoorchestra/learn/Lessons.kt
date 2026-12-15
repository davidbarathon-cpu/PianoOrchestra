package com.pianoorchestra.learn

import com.pianoorchestra.player.MidiWriter

/**
 * Les cours (repris de Flowkey) : un petit parcours en cinq chapitres, des premières notes à l'improvisation.
 * Chaque leçon est un court morceau écrit ici : la partie de Bermet (le piano) et un accompagnement doux
 * (cordes, basse, parfois une flûte qui chante l'air ou une batterie légère). Elle se joue avec « Attends-moi ».
 * Tous les airs sont du domaine public (Au clair de la lune, l'Hymne à la joie de Beethoven).
 */
object Lessons {

    class Lesson(
        val id: String,
        val chapter: Int,
        val titleFr: String, val titleRu: String,
        val textFr: String, val textRu: String,
        val bpm: Int,
        /** La partie de Bermet, en notation courte (voir [parse]) ; deux voix possibles (main droite, main gauche). */
        val piano: List<String>,
        /** Les accords, un par temps donné : « C:4 G:2 C:2 » (A pour la mineur, etc.). */
        val chords: String,
        val bass: Boolean = true,
        val drums: Boolean = false,
        /** Un air joué par la flûte de la tablette (quand Bermet joue la main gauche ou les accords). */
        val flute: String? = null,
        val beatsPerBar: Int = 4,
        /** La partie écrite par programme (gammes, arpèges, Bach…) : une liste de voix ; remplace [piano]. */
        val gen: (() -> List<List<Note>>)? = null,
        /** Tout transposer de tant de demi-tons (la même leçon dans un autre ton). */
        val transpose: Int = 0,
    ) {
        /** Les voix de la partie de Bermet. */
        fun voices(): List<List<Note>> = gen?.invoke() ?: piano.map { parse(it) }
        val advanced: Boolean get() = chapter >= 6
        fun title(lang: String) = if (lang == "ru") titleRu else titleFr
        fun text(lang: String) = if (lang == "ru") textRu else textFr
        val entryId: String get() = "lesson:$id"
    }

    class Chapter(val number: Int, val titleFr: String, val titleRu: String) {
        fun title(lang: String) = if (lang == "ru") titleRu else titleFr
    }

    val chapters = listOf(
        Chapter(1, "Premiers pas", "Первые шаги"),
        Chapter(2, "La main gauche", "Левая рука"),
        Chapter(3, "Les accords", "Аккорды"),
        Chapter(4, "Gammes et rythme", "Гаммы и ритм"),
        Chapter(5, "Improviser", "Импровизация"),
        Chapter(6, "Technique", "Техника"),
        Chapter(7, "Harmonie et voicings", "Гармония и голосоведение"),
        Chapter(8, "Styles d’accompagnement", "Стили аккомпанемента"),
        Chapter(9, "Rythme et lecture", "Ритм и чтение с листа"),
        Chapter(10, "Improviser plus loin", "Импровизация: дальше"),
        Chapter(11, "Répertoire", "Репертуар"),
        Chapter(HolidayLessons.CHAPTER, "Noël et Nouvel An", "Рождество и Новый год"),
    )

    private const val AU_CLAIR = "C4:1 C4:1 C4:1 D4:1 E4:2 D4:2 C4:1 E4:1 D4:1 D4:1 C4:4 " +
        "C4:1 C4:1 C4:1 D4:1 E4:2 D4:2 C4:1 E4:1 D4:1 D4:1 C4:4"
    private const val AU_CLAIR_CHORDS = "C:4 C:2 G:2 C:2 G:2 C:4 C:4 C:2 G:2 C:2 G:2 C:4"
    private const val ODE = "E4:1 E4:1 F4:1 G4:1 G4:1 F4:1 E4:1 D4:1 C4:1 C4:1 D4:1 E4:1 E4:1.5 D4:0.5 D4:2 " +
        "E4:1 E4:1 F4:1 G4:1 G4:1 F4:1 E4:1 D4:1 C4:1 C4:1 D4:1 E4:1 D4:1.5 C4:0.5 C4:2"

    private val basics = listOf(
        Lesson("L01", 1, "Trouver le do", "Найти «до»",
            "Le do est la touche blanche juste à gauche des deux touches noires. Prends celui du milieu du clavier, avec le pouce de la main droite (doigt 1), et joue-le à chaque fois que la tablette t’attend.",
            "«До» — белая клавиша слева от двух чёрных. Возьми «до» в середине клавиатуры большим пальцем правой руки (1-й палец) и играй его каждый раз, когда планшет тебя ждёт.",
            66, listOf("C4:2 C4:2 C4:2 C4:2 C4:2 C4:2 C4:4 C4:2 C4:2 C4:2 C4:2 C4:4"), "C:4 Am:4 F:4 C:4 C:4 F:4 C:4", bass = true),
        Lesson("L02", 1, "Do ré mi fa sol", "До ре ми фа соль",
            "Pose un doigt sur chaque touche : le pouce sur do, puis 2 ré, 3 mi, 4 fa, 5 sol. On monte, on tient le sol, on redescend. Ne regarde pas tes doigts : regarde les touches qui s’allument.",
            "Поставь по пальцу на каждую клавишу: большой на «до», дальше 2 — ре, 3 — ми, 4 — фа, 5 — соль. Поднимаемся, держим «соль», спускаемся. Смотри не на пальцы, а на подсвеченные клавиши.",
            72, listOf("C4:1 D4:1 E4:1 F4:1 G4:4 G4:1 F4:1 E4:1 D4:1 C4:4 C4:1 D4:1 E4:1 F4:1 G4:2 E4:2 D4:2 G4:2 C4:4"),
            "C:4 G:4 G:4 C:4 C:4 C:2 G:2 G:2 G:2 C:4"),
        Lesson("L03", 1, "Au clair de la lune", "«Au clair de la lune»",
            "Ta première chanson, avec les cinq doigts du do au sol sans bouger la main. Pouce sur do, 2 sur ré, 3 sur mi.",
            "Твоя первая песня — пятью пальцами от «до» до «соль», не сдвигая руку. Большой палец на «до», 2 — ре, 3 — ми.",
            80, listOf(AU_CLAIR), AU_CLAIR_CHORDS),
        Lesson("L04", 1, "L’Hymne à la joie", "«Ода к радости»",
            "Le thème de Beethoven, toujours avec la main posée de do à sol. Attention au rythme de la fin de chaque phrase : une note un peu plus longue, puis une courte.",
            "Тема Бетховена — рука всё так же стоит от «до» до «соль». Следи за ритмом в конце каждой фразы: одна нота чуть длиннее, потом короткая.",
            84, listOf(ODE), "C:4 G:4 C:4 G:4 C:4 G:4 C:4 G:2 C:2", drums = true),

        Lesson("L05", 2, "Main gauche : do et sol", "Левая рука: до и соль",
            "Cette fois la tablette chante l’air et tu l’accompagnes. Main gauche : le petit doigt (5) sur le do grave, le pouce sur le sol au-dessus. Chaque note tient toute la mesure.",
            "Теперь мелодию поёт планшет, а ты аккомпанируешь. Левая рука: мизинец (5) на нижнем «до», большой палец на «соль» выше. Каждая нота длится весь такт.",
            76, listOf("C3:4 G2:4 C3:2 G2:2 C3:4 C3:4 G2:4 C3:2 G2:2 C3:4"), AU_CLAIR_CHORDS, bass = false, flute = AU_CLAIR),
        Lesson("L06", 2, "Do, fa, sol à la main gauche", "До, фа, соль левой рукой",
            "Les trois basses qui accompagnent presque toutes les chansons simples. Do avec le pouce, fa avec le 4, sol avec le 3 : la main reste posée.",
            "Три баса, на которых держатся почти все простые песни. «До» большим пальцем, «фа» четвёртым, «соль» третьим — рука остаётся на месте.",
            80, listOf("C3:2 C3:2 F2:2 F2:2 G2:2 G2:2 C3:4 C3:2 C3:2 F2:2 F2:2 G2:2 G2:2 C3:4"),
            "C:4 F:4 G:4 C:4 C:4 F:4 G:4 C:4", bass = false,
            flute = "E4:1 G4:1 E4:1 C4:1 F4:1 A4:1 F4:1 C4:1 D4:1 G4:1 B3:1 D4:1 C4:4 E4:1 G4:1 C5:1 G4:1 A4:1 F4:1 A4:1 C5:1 B4:1 G4:1 D4:1 F4:1 E4:4"),
        Lesson("L07", 2, "Les deux mains ensemble", "Две руки вместе",
            "Au clair de la lune avec les deux mains : la droite chante, la gauche pose do ou sol au début de chaque mesure. Commence lentement, la tablette t’attend.",
            "«Au clair de la lune» двумя руками: правая поёт, левая ставит «до» или «соль» в начале каждого такта. Начинай медленно, планшет тебя подождёт.",
            72, listOf(AU_CLAIR, "C3:4 C3:2 G2:2 C3:2 G2:2 C3:4 C3:4 C3:2 G2:2 C3:2 G2:2 C3:4"), AU_CLAIR_CHORDS, bass = false),

        Lesson("L08", 3, "L’accord de do", "Аккорд до мажор",
            "Trois notes ensemble : do, mi, sol, avec les doigts 1, 3 et 5 de la main droite. Appuie les trois touches en même temps, bien d’aplomb.",
            "Три ноты вместе: до, ми, соль — пальцы 1, 3 и 5 правой руки. Нажимай все три одновременно, уверенно.",
            72, listOf("C4+E4+G4:2 C4+E4+G4:2 C4+E4+G4:2 C4+E4+G4:2 C4+E4+G4:1 C4+E4+G4:1 C4+E4+G4:2 C4+E4+G4:4"),
            "C:4 C:4 C:4 C:4", drums = true),
        Lesson("L09", 3, "Do – Fa – Sol", "До – Фа – Соль",
            "Les trois accords les plus utiles, sans sauter : pour fa, le pouce reste sur do et les autres doigts montent (do-fa-la). Pour sol, la main descend d’un cran (si-ré-sol).",
            "Три самых нужных аккорда без прыжков: для фа большой палец остаётся на «до», остальные поднимаются (до-фа-ля). Для соль рука опускается на ступеньку (си-ре-соль).",
            76, listOf("C4+E4+G4:4 C4+F4+A4:4 B3+D4+G4:4 C4+E4+G4:4 C4+E4+G4:2 C4+F4+A4:2 B3+D4+G4:2 C4+E4+G4:2 C4+F4+A4:2 B3+D4+G4:2 C4+E4+G4:4"),
            "C:4 F:4 G:4 C:4 C:2 F:2 G:2 C:2 F:2 G:2 C:4", drums = true),
        Lesson("L10", 3, "La grille pop : la – fa – do – sol", "Поп-сетка: ля – фа – до – соль",
            "La suite d’accords de centaines de chansons. La mineur (la-do-mi), fa (la-do-fa), do (sol-do-mi), sol (sol-si-ré) : les doigts bougent à peine d’un accord à l’autre.",
            "Последовательность сотен песен. Ля минор (ля-до-ми), фа (ля-до-фа), до (соль-до-ми), соль (соль-си-ре): пальцы почти не двигаются от аккорда к аккорду.",
            84, listOf("A3+C4+E4:4 A3+C4+F4:4 G3+C4+E4:4 G3+B3+D4:4 A3+C4+E4:2 A3+C4+E4:2 A3+C4+F4:2 A3+C4+F4:2 G3+C4+E4:2 G3+C4+E4:2 G3+B3+D4:2 G3+B3+D4:2"),
            "Am:4 F:4 C:4 G:4 Am:4 F:4 C:4 G:4", drums = true),
        Lesson("L11", 3, "Accompagner une chanson", "Аккомпанемент песни",
            "Tout ensemble : main gauche, la basse (la, fa, do, sol) en rondes ; main droite, les accords sur chaque temps. La flûte chante, tu es l’orchestre.",
            "Всё вместе: левая рука — бас (ля, фа, до, соль) целыми нотами, правая — аккорды на каждую долю. Флейта поёт, а ты — оркестр.",
            80, listOf("A3+C4+E4:1 A3+C4+E4:1 A3+C4+E4:1 A3+C4+E4:1 A3+C4+F4:1 A3+C4+F4:1 A3+C4+F4:1 A3+C4+F4:1 G3+C4+E4:1 G3+C4+E4:1 G3+C4+E4:1 G3+C4+E4:1 G3+B3+D4:1 G3+B3+D4:1 G3+B3+D4:1 G3+B3+D4:1",
                "A2:4 F2:4 C3:4 G2:4"),
            "Am:4 F:4 C:4 G:4", bass = false, drums = true,
            flute = "E5:1 E5:1 D5:1 C5:1 C5:2 A4:2 G4:1 A4:1 C5:1 E5:1 D5:4"),

        Lesson("L12", 4, "Gamme de do et passage du pouce", "Гамма до мажор и подкладывание пальца",
            "Do ré mi avec 1-2-3, puis le pouce passe sous la main pour jouer fa, et on continue 2-3-4-5 jusqu’au do. En redescendant, le 3 passe par-dessus le pouce.",
            "До ре ми пальцами 1-2-3, затем большой палец подкладывается под руку на «фа», и дальше 2-3-4-5 до верхнего «до». Вниз — третий палец переходит через большой.",
            70, listOf("C4:1 D4:1 E4:1 F4:1 G4:1 A4:1 B4:1 C5:1 C5:1 B4:1 A4:1 G4:1 F4:1 E4:1 D4:1 C4:1 C4:1 D4:1 E4:1 F4:1 G4:1 A4:1 B4:1 C5:1 B4:1 A4:1 G4:1 F4:1 E4:1 D4:1 C4:2"),
            "C:4 G:4 F:4 C:4 C:4 G:4 C:4 G:2 C:2"),
        Lesson("L13", 4, "Gamme de la mineur", "Гамма ля минор",
            "Les mêmes touches blanches que do majeur, mais en partant de la : la couleur devient plus mélancolique. Même doigté, le pouce passe sous la main sur ré.",
            "Те же белые клавиши, что и в до мажоре, но от «ля» — звучит грустнее. Та же аппликатура, большой палец подкладывается на «ре».",
            70, listOf("A3:1 B3:1 C4:1 D4:1 E4:1 F4:1 G4:1 A4:1 A4:1 G4:1 F4:1 E4:1 D4:1 C4:1 B3:1 A3:1 A3:1 B3:1 C4:1 D4:1 E4:1 F4:1 G4:1 A4:1 G4:1 F4:1 E4:1 D4:1 C4:1 B3:1 A3:2"),
            "Am:4 Em:4 Dm:4 Am:4 Am:4 Em:4 Am:4 Em:2 Am:2"),
        Lesson("L14", 4, "Le rythme : rondes, blanches, noires, croches", "Ритм: целые, половинные, четверти, восьмые",
            "Une seule note, sol, et quatre durées : la ronde dure 4 temps, la blanche 2, la noire 1, la croche un demi. Compte dans ta tête « 1, 2, 3, 4 » avec la batterie.",
            "Одна нота «соль» и четыре длительности: целая — 4 доли, половинная — 2, четверть — 1, восьмая — половина доли. Считай про себя «раз, два, три, четыре» вместе с барабанами.",
            72, listOf("G4:4 G4:2 G4:2 G4:1 G4:1 G4:1 G4:1 G4:0.5 G4:0.5 G4:0.5 G4:0.5 G4:0.5 G4:0.5 G4:0.5 G4:0.5 E4:4 E4:2 E4:2 E4:1 E4:1 E4:1 E4:1 C4:0.5 D4:0.5 E4:0.5 F4:0.5 G4:2"),
            "C:4 C:4 C:4 G:4 C:4 C:4 C:4 C:4", drums = true),

        Lesson("L15", 5, "Improviser sur les touches noires", "Импровизация на чёрных клавишах",
            "Le secret des musiciens : sur cet accompagnement, toutes les touches noires sonnent juste. Joue d’abord l’exemple, puis enlève « Attends-moi », relance et invente ta propre mélodie, sans peur de te tromper.",
            "Секрет музыкантов: под этот аккомпанемент все чёрные клавиши звучат правильно. Сначала сыграй пример, потом выключи «Подожди меня», запусти снова и придумай свою мелодию — ошибиться невозможно.",
            80, listOf("F#4:1 G#4:1 A#4:2 C#5:1 A#4:1 G#4:2 F#4:1 D#4:1 F#4:2 G#4:4 A#4:1 C#5:1 D#5:2 C#5:1 A#4:1 G#4:2 F#4:1 G#4:1 A#4:1 G#4:1 F#4:4"),
            "F#:4 D#m:4 B:4 C#:4 F#:4 D#m:4 B:2 C#:2 F#:4", drums = true),
        Lesson("L16", 5, "Improviser en la mineur", "Импровизация в ля миноре",
            "Sur la grille pop, cinq notes suffisent : la, do, ré, mi, sol (la gamme pentatonique). Joue l’exemple, puis invente : des notes longues, des silences, et reviens souvent sur le la.",
            "На поп-сетке хватит пяти нот: ля, до, ре, ми, соль (пентатоника). Сыграй пример, а потом сочиняй: длинные ноты, паузы и почаще возвращайся к «ля».",
            84, listOf("A4:2 C5:1 D5:1 E5:2 D5:1 C5:1 A4:4 R:2 G4:1 A4:1 C5:2 D5:1 C5:1 A4:2 G4:2 E4:4 A4:2 C5:1 D5:1 E5:2 G5:1 E5:1 D5:4 C5:1 A4:1 G4:1 E4:1 A4:4"),
            "Am:4 F:4 C:4 G:4 Am:4 F:4 C:4 G:4 Am:4 F:4 C:4 G:2 Am:2", drums = true),
    )

    val all: List<Lesson> by lazy { basics + AdvancedLessons.list + HolidayLessons.list }

    fun byId(id: String): Lesson? = all.firstOrNull { it.id == id || it.entryId == id }

    // --- écriture du fichier MIDI

    class Note(val beat: Double, val len: Double, val pitch: Int)

    /** « C4:1 D#4:1/3 R:2 C4+E4+G4:2 » : hauteur(s) et durée en temps (fractions permises) ; R pour un silence. */
    fun parse(text: String, from: Double = 0.0): List<Note> {
        val out = ArrayList<Note>()
        var beat = from
        for (tok in text.trim().split(Regex("\\s+"))) {
            if (tok.isEmpty()) continue
            val (p, d) = tok.split(':').let { it[0] to dur(it.getOrNull(1) ?: "1") }
            if (!p.equals("R", true)) for (n in p.split('+')) out.add(Note(beat, d, pitch(n)))
            beat += d
        }
        return out
    }

    fun dur(t: String): Double = if ('/' in t) t.substringBefore('/').toDouble() / t.substringAfter('/').toDouble() else t.toDouble()

    fun pitch(name: String): Int {
        val base = when (name[0].uppercaseChar()) { 'C' -> 0; 'D' -> 2; 'E' -> 4; 'F' -> 5; 'G' -> 7; 'A' -> 9; 'B' -> 11; else -> error(name) }
        var i = 1
        var alter = 0
        while (i < name.length && (name[i] == '#' || name[i] == 'b')) { alter += if (name[i] == '#') 1 else -1; i++ }
        val octave = name.substring(i).toInt()
        return (octave + 1) * 12 + base + alter
    }

    /** Un accord (« Am », « G7 », « Cmaj7 », « F#m7 », « Bdim ») : sa note (0-11) et ses intervalles ; « - » : pas d'accord. */
    fun chord(name: String): Pair<Int, List<Int>>? {
        if (name == "-") return null
        var i = 1
        if (i < name.length && (name[i] == '#' || name[i] == 'b')) i++
        val root = pitch(name.substring(0, i) + "0") % 12
        val iv = when (name.substring(i)) {
            "" -> listOf(0, 4, 7)
            "m" -> listOf(0, 3, 7)
            "7" -> listOf(0, 4, 7, 10)
            "m7" -> listOf(0, 3, 7, 10)
            "maj7" -> listOf(0, 4, 7, 11)
            "dim" -> listOf(0, 3, 6)
            "m7b5" -> listOf(0, 3, 6, 10)
            "sus4" -> listOf(0, 5, 7)
            else -> error("accord $name")
        }
        return root to iv
    }

    fun midi(l: Lesson): ByteArray {
        val spb = 60.0 / l.bpm
        val tr = l.transpose
        fun on(beat: Double) = beat * spb
        val tracks = ArrayList<MidiWriter.Track>()
        // deux mains : deux pistes (« main droite », « main gauche »), que le lecteur et la partition reconnaissent
        val voices = l.voices()
        fun events(vs: List<List<Note>>) = vs.flatten().flatMap { n ->
            listOf(MidiWriter.Event(on(n.beat), 0x90, n.pitch + tr, 84), MidiWriter.Event(on(n.beat + n.len) - 0.02, 0x80, n.pitch + tr, 0))
        }
        if (voices.size >= 2) {
            tracks.add(MidiWriter.Track("Piano main droite", 0, 0, events(voices.take(1))))
            tracks.add(MidiWriter.Track("Piano main gauche", 4, 0, events(voices.drop(1))))
        } else tracks.add(MidiWriter.Track("Piano", 0, 0, events(voices)))

        // les accords : cordes tenues, basse sur les temps 1 et 3
        val pad = ArrayList<MidiWriter.Event>()
        val bass = ArrayList<MidiWriter.Event>()
        var beat = 0.0
        for (tok in l.chords.trim().split(Regex("\\s+"))) {
            val (nm, d) = tok.split(':').let { it[0] to dur(it[1]) }
            val c = chord(nm)
            if (c != null) {
                val root = (c.first + tr + 120) % 12
                val r = 48 + root
                val voicing = c.second.map { r + it }.map { if (it > 59) it - 12 else it }.map { it + 12 }.distinct()
                for (p in voicing) {
                    pad.add(MidiWriter.Event(on(beat), 0x90, p, 44))
                    pad.add(MidiWriter.Event(on(beat + d) - 0.03, 0x80, p, 0))
                }
                var b = 0.0
                while (b < d - 1e-6) {
                    val bp = 36 + root
                    bass.add(MidiWriter.Event(on(beat + b), 0x90, bp, 78))
                    bass.add(MidiWriter.Event(on(beat + b + minOf(2.0, d - b)) - 0.05, 0x80, bp, 0))
                    b += 2.0
                }
            }
            beat += d
        }
        val total = beat
        if (pad.isNotEmpty()) tracks.add(MidiWriter.Track("Cordes", 1, 48, pad))
        if (l.bass && bass.isNotEmpty()) tracks.add(MidiWriter.Track("Basse", 2, 32, bass))
        l.flute?.let { f ->
            val notes = parse(f)
            val len = notes.maxOf { it.beat + it.len }
            val rep = ArrayList<MidiWriter.Event>()
            var start = 0.0
            // l'air se répète tant que dure la leçon
            while (start < total - 1e-6) {
                for (n in notes) if (start + n.beat < total - 1e-6) {
                    rep.add(MidiWriter.Event(on(start + n.beat), 0x90, n.pitch + tr, 70))
                    rep.add(MidiWriter.Event(on(start + n.beat + n.len) - 0.04, 0x80, n.pitch + tr, 0))
                }
                start += len
            }
            tracks.add(MidiWriter.Track("Flûte", 3, 73, rep))
        }
        if (l.drums) {
            val dr = ArrayList<MidiWriter.Event>()
            var b = 0.0
            while (b < total - 1e-6) {
                val inBar = (b % l.beatsPerBar).toInt()
                if (inBar == 0 || (l.beatsPerBar == 4 && inBar == 2)) dr.add(MidiWriter.Event(on(b), 0x99, 36, 66))
                if (l.beatsPerBar == 4 && (inBar == 1 || inBar == 3)) dr.add(MidiWriter.Event(on(b), 0x99, 38, 46))
                dr.add(MidiWriter.Event(on(b), 0x99, 42, 38))
                dr.add(MidiWriter.Event(on(b + 0.5), 0x99, 42, 26))
                b += 1.0
            }
            val offs = dr.map { MidiWriter.Event(it.time + 0.05, 0x89, it.d1, 0) }
            tracks.add(MidiWriter.Track("Batterie", 9, 0, dr + offs))
        }
        return MidiWriter.write(tracks, l.titleFr, l.bpm.toDouble(), l.beatsPerBar)
    }
}
