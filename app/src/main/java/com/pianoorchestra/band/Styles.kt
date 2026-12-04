package com.pianoorchestra.band

/**
 * Les styles du « groupe qui suit » (et du compositeur), repris en grande partie de Riffmaker : batterie, basse,
 * accompagnement, nappe et, pour certains, une couche de cuivres ou de cors. Écrits en grilles de doubles croches
 * (16 pas par mesure à 4 temps, 12 pas à 3 temps).
 * Batterie : 'X' fort, 'x' normal, 'o' léger, '.' rien. Plusieurs grooves par style : le premier est le calme,
 * ceux de [loud] sont les forts (refrains) ; « Variation » les fait tourner.
 * Basse : (pas, degré, durée) — R fondamentale, 2 seconde, 3 tierce, 5 quinte, 6 sixte, 7 septième, 8 octave,
 * A fondamentale/quinte en alternance, C note de passage (demi-ton sous la fondamentale).
 * Ce fichier est généré à partir des grooves de Riffmaker (styles.py, styles_plus.py).
 */
class Style(
    val id: String,
    val beats: Int,
    val bpm: Int,
    val swing: Boolean,
    /** La famille, pour ranger les styles à l'écran : doux, rythme, danse, jazz. */
    val family: String,
    val nameFr: String,
    val nameRu: String,
    val drums: List<Map<Int, String>>,
    /** Les grooves forts (refrains, parties qui montent). */
    val loud: Set<Int>,
    val bass: List<List<Triple<Int, Char, Int>>>,
    val bassProgram: Int,
    val comp: List<List<Pair<Int, Int>>>,
    val compProgram: Int,
    val compMode: CompMode,
    val padProgram: Int,                         // -1 : pas de nappe
    /** Une couche en plus dans les parties fortes (cuivres, cors) : programme et rythme (-1 : aucune). */
    val layerProgram: Int = -1,
    val layer: List<Pair<Int, Int>> = emptyList(),
) {
    val steps: Int get() = beats * 4

    fun drumsAt(v: Int) = drums[Math.floorMod(v, drums.size)]
    fun bassAt(v: Int) = bass[Math.floorMod(v, bass.size)]
    fun compAt(v: Int) = comp[Math.floorMod(v, comp.size)]
    fun name(lang: String) = if (lang == "ru") nameRu else nameFr
    /** Les grooves calmes et forts, pour choisir selon l'énergie d'une partie. */
    val calmGrooves: List<Int> get() = drums.indices.filter { it !in loud }.ifEmpty { listOf(0) }
    val loudGrooves: List<Int> get() = drums.indices.filter { it in loud }.ifEmpty { listOf(drums.size - 1) }

    enum class CompMode { CHORD, ARPEGGIO, POWER }

    companion object {
        const val KICK = 36; const val SNARE = 38; const val RIM = 37; const val HAT = 42; const val PEDAL_HAT = 44
        const val OPEN_HAT = 46; const val RIDE = 51; const val CRASH = 49; const val TOM = 43
        const val CONGA_HI = 63; const val CONGA_LO = 64; const val COWBELL = 56; const val CLAVES = 75; const val SHAKER = 70

        private fun eighths(n: Int = 16) = (0 until n step 2).map { it to 2 }

        /** Les familles, dans l'ordre de l'écran. */
        val FAMILIES = listOf("doux", "rythme", "danse", "jazz")

        val ALL = listOf(
            Style(
                "pop", 4, 104, false, "rythme", "Pop", "Поп",
                listOf(
                mapOf(KICK to "x.....x.x.......", SNARE to "....x.......x...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "x.....x.x.x.....", SNARE to "....x.......x..o", HAT to "x.xxx.x.x.xxx.x.", OPEN_HAT to "..............x."),
                mapOf(KICK to "X.....x.X.......", SNARE to "....X..o.o..X..o", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", HAT to "x...x...x...x...", OPEN_HAT to "..x...x...x...x."),
                mapOf(KICK to "X..x..x...x.....", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.....x...x.....", SNARE to "....X.......X...", HAT to "xoxoxoxoxoxoxoxo"),
                mapOf(KICK to "X.......x.x.....", SNARE to "........X.......", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 3, 5),
                listOf(
                listOf(Triple(0, 'R', 6), Triple(6, 'R', 2), Triple(8, 'R', 4), Triple(12, '5', 2), Triple(14, 'R', 2)),
                (0 until 16 step 2).map { Triple(it, if (it == 14) '5' else 'R', 2) },
                listOf(Triple(0, 'R', 3), Triple(3, 'R', 3), Triple(6, '5', 2), Triple(8, 'R', 3), Triple(11, '8', 3), Triple(14, '5', 2)),
                ),
                33,
                listOf(
                listOf(0 to 4, 6 to 2, 8 to 4, 14 to 2),
                listOf(0 to 2, 3 to 2, 6 to 2, 8 to 2, 11 to 2, 14 to 2),
                listOf(0 to 3, 3 to 3, 6 to 4, 10 to 2, 12 to 4),
                ),
                0, CompMode.CHORD, 49,
            ),
            Style(
                "ballade", 4, 72, false, "doux", "Ballade", "Баллада",
                listOf(
                mapOf(KICK to "x.......x.......", RIM to "....x.......x...", HAT to "o.o.o.o.o.o.o.o."),
                mapOf(KICK to "x.....x.x.......", SNARE to "....x.......x...", RIDE to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X...x...", RIM to "....x.......x...", RIDE to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.x.....", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.......", RIM to "............x...", TOM to "....x.x.....x.x."),
                mapOf(KICK to "X.....x.X.......", SNARE to "....X.......X...", HAT to "xoxoxoxoxoxoxoxo"),
                mapOf(KICK to "X.........x.....", SNARE to "........X.......", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 3, 5),
                listOf(
                listOf(Triple(0, 'R', 8), Triple(8, '5', 6), Triple(14, 'R', 2)),
                listOf(Triple(0, 'R', 6), Triple(6, 'R', 2), Triple(8, '5', 4), Triple(12, '8', 4)),
                listOf(Triple(0, 'R', 12), Triple(12, '3', 4)),
                ),
                33,
                listOf(
                eighths(),
                eighths(),
                listOf(0 to 2, 2 to 2, 4 to 4, 8 to 2, 10 to 2, 12 to 4),
                ),
                0, CompMode.ARPEGGIO, 48,
            ),
            Style(
                "rock", 4, 120, false, "rythme", "Rock", "Рок",
                listOf(
                mapOf(KICK to "x.....x.x.x.....", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "x.x...x.x.x...x.", SNARE to "....X.......X...", OPEN_HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.x...x.", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.x...x.X.x.x...", SNARE to "....X.......X...", RIDE to "X.x.x.x.X.x.x.x."),
                mapOf(KICK to "X.....x...x..x..", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.x.....X.x.....", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.......", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 3, 4, 6),
                listOf(
                (0 until 16 step 2).map { Triple(it, 'R', 2) },
                (0 until 16 step 2).map { Triple(it, if (it == 12) '8' else 'R', 2) },
                listOf(Triple(0, 'R', 3), Triple(3, 'R', 3), Triple(6, 'R', 2), Triple(8, 'R', 2), Triple(10, '5', 2), Triple(12, '8', 2), Triple(14, '5', 2)),
                ),
                34,
                listOf(
                eighths(),
                eighths(),
                listOf(0 to 3, 3 to 3, 6 to 2, 8 to 3, 11 to 3, 14 to 2),
                ),
                29, CompMode.POWER, -1,
            ),
            Style(
                "rockfm", 4, 132, false, "rythme", "Rock de stade", "Стадионный рок",
                listOf(
                mapOf(KICK to "X.x...x.X.x...x.", SNARE to "....X.......X...", HAT to "xxxxxxxxxxxxxxxx"),
                mapOf(KICK to "X...x...X...x.x.", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", OPEN_HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.x.X.x.X.x.X.x.", SNARE to "....X.......X...", RIDE to "X.x.X.x.X.x.X.x."),
                mapOf(KICK to "X.......x.x.....", SNARE to "........X.......", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 2, 3),
                listOf(
                (0 until 16 step 2).map { Triple(it, 'R', 2) },
                (0 until 16 step 2).map { Triple(it, if (it % 8 == 6) '5' else 'R', 2) },
                ),
                34,
                listOf(
                eighths(),
                listOf(0 to 6, 6 to 2, 8 to 6, 14 to 2),
                ),
                30, CompMode.POWER, 61,
            ),
            Style(
                "folk", 4, 96, false, "doux", "Folk acoustique", "Акустический фолк",
                listOf(
                mapOf(KICK to "X.......X.......", RIM to "....x.......x...", HAT to "x.oxx.oxx.oxx.ox"),
                mapOf(KICK to "X.....x.X.x.....", SNARE to "....x.......x...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.......", SNARE to "o.o.X.o.o.o.X.o."),
                mapOf(KICK to "X.......X.......", RIM to "....x.......x...", HAT to "oxoxoxoxoxoxoxox"),
                mapOf(KICK to "X..x....X.x.....", SNARE to "....X..o....X..o"),
                mapOf(KICK to "X..x....X..x....", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 4, 5),
                listOf(
                listOf(Triple(0, 'R', 4), Triple(8, '5', 4)),
                listOf(Triple(0, 'R', 4), Triple(4, '5', 2), Triple(6, 'R', 2), Triple(8, '5', 4), Triple(12, '3', 4)),
                ),
                32,
                listOf(
                listOf(0 to 4, 6 to 2, 10 to 2, 12 to 2, 14 to 2),
                listOf(0 to 2, 2 to 2, 4 to 2, 6 to 2, 8 to 2, 10 to 2, 12 to 2, 14 to 2),
                listOf(0 to 3, 3 to 3, 6 to 2, 8 to 2, 10 to 2, 12 to 2, 14 to 2),
                ),
                25, CompMode.CHORD, 48,
            ),
            Style(
                "valse", 3, 132, false, "danse", "Valse", "Вальс",
                listOf(
                mapOf(KICK to "x...........", HAT to "....x...x..."),
                mapOf(KICK to "x...........", SNARE to "....o...o...", RIDE to "x...x...x..."),
                mapOf(KICK to "x.......x...", RIM to "....x...x...", HAT to "x.x.x.x.x.x."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'A', 4)),
                listOf(Triple(0, 'A', 4), Triple(8, '3', 4)),
                listOf(Triple(0, 'R', 4), Triple(4, '5', 4), Triple(8, '3', 4)),
                ),
                32,
                listOf(
                listOf(4 to 3, 8 to 3),
                listOf(4 to 3, 8 to 3),
                listOf(0 to 2, 4 to 3, 8 to 3),
                ),
                0, CompMode.CHORD, 48,
            ),
            Style(
                "musette", 3, 168, false, "danse", "Valse musette", "Вальс-мюзет",
                listOf(
                mapOf(KICK to "x...........", RIM to "....x...x..."),
                mapOf(KICK to "x...........", SNARE to "....x...x...", HAT to "x.x.x.x.x.x."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'A', 4)),
                listOf(Triple(0, 'A', 4), Triple(8, '5', 4)),
                ),
                32,
                listOf(
                listOf(4 to 2, 8 to 2),
                listOf(4 to 2, 8 to 2, 10 to 2),
                ),
                21, CompMode.CHORD, -1,
            ),
            Style(
                "bossa", 4, 132, false, "danse", "Bossa nova", "Босса-нова",
                listOf(
                mapOf(KICK to "x.....x.x.....x.", RIM to "x..x..x...x..x..", HAT to "oooooooooooooooo"),
                mapOf(KICK to "x.....x.x.....x.", RIM to "x..x..x...x..x..", RIDE to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "x.....x.x.....x.", RIM to "..x..x...x..x...", HAT to "o.o.o.o.o.o.o.o."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'R', 5), Triple(6, '5', 2), Triple(8, '5', 5), Triple(14, 'R', 2)),
                listOf(Triple(0, 'R', 5), Triple(6, '5', 2), Triple(8, '5', 5), Triple(14, 'C', 2)),
                ),
                32,
                listOf(
                listOf(0 to 2, 3 to 2, 6 to 2, 10 to 2, 12 to 2),
                listOf(0 to 2, 3 to 2, 6 to 2, 8 to 2, 10 to 2, 13 to 2),
                listOf(2 to 2, 6 to 2, 10 to 2, 13 to 2),
                ),
                24, CompMode.CHORD, -1,
            ),
            Style(
                "latin", 4, 100, false, "danse", "Salsa latine", "Сальса",
                listOf(
                mapOf(KICK to "......x.......x.", RIM to "x..x...x..x.x...", HAT to "x.x.x.x.x.x.x.x.", CONGA_LO to "......xx......xx", CONGA_HI to "..x.....x.x....."),
                mapOf(KICK to "......x.......x.", RIM to "x..x...x..x.x...", COWBELL to "x.x.x.x.x.x.x.x.", CONGA_LO to "......xx......xx", CONGA_HI to "..x.....x.x....."),
                mapOf(KICK to "x.....x.x.....x.", CLAVES to "x..x...x..x.x...", SHAKER to "xxxxxxxxxxxxxxxx", CONGA_LO to "......xx......xx"),
                ),
                setOf(1),
                listOf(
                listOf(Triple(6, '5', 4), Triple(14, 'R', 2)),
                listOf(Triple(0, 'R', 3), Triple(6, '5', 4), Triple(10, 'R', 2), Triple(14, 'R', 2)),
                ),
                33,
                listOf(
                listOf(0 to 2, 3 to 2, 6 to 2, 8 to 2, 10 to 2, 12 to 2, 14 to 2),
                listOf(0 to 2, 2 to 2, 5 to 2, 8 to 2, 10 to 2, 13 to 2),
                ),
                0, CompMode.ARPEGGIO, -1, 61, listOf(6 to 2, 14 to 2),
            ),
            Style(
                "tango", 4, 120, false, "danse", "Tango", "Танго",
                listOf(
                mapOf(KICK to "x...x...x...x...", RIM to "................"),
                mapOf(KICK to "x...x...x...x.x.", SNARE to "..............x."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'R', 2), Triple(4, '5', 2), Triple(8, 'R', 2), Triple(12, '5', 2)),
                listOf(Triple(0, 'R', 3), Triple(6, '5', 1), Triple(8, 'R', 2), Triple(12, '5', 2), Triple(14, '3', 2)),
                ),
                32,
                listOf(
                listOf(0 to 1, 4 to 1, 8 to 1, 12 to 1),
                listOf(0 to 2, 6 to 2, 8 to 1, 12 to 1, 14 to 1),
                ),
                23, CompMode.CHORD, 48,
            ),
            Style(
                "jazz", 4, 120, true, "jazz", "Jazz swing", "Джаз",
                listOf(
                mapOf(RIDE to "x...x.x.x...x.x.", PEDAL_HAT to "....x.......x...", KICK to "o...o...o...o..."),
                mapOf(RIDE to "x...x.x.x...x.x.", PEDAL_HAT to "....x.......x...", KICK to "o...o...o...o...", SNARE to "..........o...o."),
                mapOf(SNARE to "x...x...x...x...", PEDAL_HAT to "....x.......x...", KICK to "o.......o......."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'R', 4), Triple(4, '3', 4), Triple(8, '5', 4), Triple(12, 'C', 4)),
                listOf(Triple(0, 'R', 4), Triple(4, '5', 4), Triple(8, '8', 4), Triple(12, 'C', 4)),
                listOf(Triple(0, 'R', 8), Triple(8, '5', 8)),
                ),
                32,
                listOf(
                listOf(0 to 3, 6 to 2),
                listOf(2 to 2, 6 to 2, 10 to 2, 14 to 2),
                listOf(0 to 2, 7 to 2, 10 to 3),
                ),
                0, CompMode.CHORD, -1,
            ),
            Style(
                "blues", 4, 96, true, "jazz", "Blues shuffle", "Блюз",
                listOf(
                mapOf(KICK to "X.....x.X.....x.", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.x.....X.x.....", SNARE to "....X.......X...", OPEN_HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X...x...X...x...", SNARE to "o.o.X.o.o.o.X.o."),
                mapOf(KICK to "X.......X.......", SNARE to "....X.......X...", RIDE to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 3),
                listOf(
                listOf(Triple(0, 'R', 4), Triple(4, '3', 4), Triple(8, '5', 4), Triple(12, '6', 4)),
                listOf(Triple(0, 'R', 2), Triple(2, 'R', 2), Triple(4, '3', 2), Triple(6, '5', 2), Triple(8, '6', 2), Triple(10, '7', 2), Triple(12, '6', 2), Triple(14, '5', 2)),
                ),
                33,
                listOf(
                listOf(2 to 2, 6 to 2, 10 to 2, 14 to 2),
                listOf(0 to 3, 4 to 2, 6 to 2, 8 to 3, 12 to 2, 14 to 2),
                ),
                0, CompMode.CHORD, 17,
            ),
            Style(
                "gospel", 4, 76, true, "doux", "Gospel", "Госпел",
                listOf(
                mapOf(KICK to "x.......x.x.....", SNARE to "....x.......x...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "x.....x.x.x.....", SNARE to "....X.......X...", RIDE to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "x.......x.......", SNARE to "....x.......x...", HAT to "x...x...x...x..."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'R', 6), Triple(6, '5', 2), Triple(8, '8', 4), Triple(12, '7', 4)),
                listOf(Triple(0, 'R', 4), Triple(4, '3', 4), Triple(8, '5', 4), Triple(12, '6', 4)),
                ),
                33,
                listOf(
                listOf(0 to 3, 6 to 2, 8 to 3, 14 to 2),
                listOf(0 to 2, 4 to 2, 6 to 2, 8 to 2, 12 to 2, 14 to 2),
                ),
                0, CompMode.CHORD, 16,
            ),
            Style(
                "soul", 4, 84, false, "doux", "Soul et RnB", "Соул",
                listOf(
                mapOf(KICK to "X......xX.......", SNARE to "....X..o....X.o.", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.....x.X.x.....", SNARE to "....X.......X...", RIDE to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X..x....X.x.....", RIM to "....x.......x...", HAT to "x.xxx.xxx.xxx.xx"),
                mapOf(KICK to "X.x.X.x.X.x.X.x.", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 3),
                listOf(
                listOf(Triple(0, 'R', 3), Triple(3, 'R', 3), Triple(10, '5', 2), Triple(12, '8', 2), Triple(14, '7', 2)),
                listOf(Triple(0, 'R', 4), Triple(6, '5', 2), Triple(8, 'R', 3), Triple(11, '3', 3), Triple(14, '5', 2)),
                ),
                33,
                listOf(
                listOf(0 to 4, 6 to 2, 10 to 4),
                listOf(2 to 2, 6 to 2, 10 to 2, 14 to 2),
                ),
                4, CompMode.CHORD, 48, 61, listOf(6 to 2, 12 to 2),
            ),
            Style(
                "funk", 4, 104, false, "rythme", "Funk", "Фанк",
                listOf(
                mapOf(KICK to "X..x..x...X.....", SNARE to "....X..o.o..X..o", HAT to "xxxxxxxxxxxxxxxx"),
                mapOf(KICK to "X..x..x.X.x...x.", SNARE to "....X.......X...", OPEN_HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.x....x..X..x..", SNARE to "....X.o..o.oX...", HAT to "x.xxx.xxx.xxx.xx"),
                mapOf(KICK to "X......xX.x.....", SNARE to "..o.X..o..o.X.o.", HAT to "xxxxxxxxxxxxxxx.", OPEN_HAT to "...............x"),
                ),
                setOf(1, 2),
                listOf(
                listOf(Triple(0, 'R', 2), Triple(3, 'R', 1), Triple(6, '8', 1), Triple(7, 'R', 1), Triple(10, '7', 2), Triple(12, 'R', 1), Triple(14, '5', 2)),
                listOf(Triple(0, 'R', 2), Triple(2, '8', 1), Triple(4, 'R', 1), Triple(6, '7', 2), Triple(8, 'R', 2), Triple(11, '5', 1), Triple(12, '8', 2), Triple(14, '2', 2)),
                ),
                36,
                listOf(
                listOf(0 to 1, 3 to 1, 6 to 1, 8 to 1, 10 to 1, 13 to 1, 14 to 1),
                listOf(2 to 1, 4 to 1, 6 to 1, 10 to 1, 11 to 1, 14 to 1),
                ),
                28, CompMode.CHORD, -1, 61, listOf(6 to 1, 7 to 1, 14 to 2),
            ),
            Style(
                "reggae", 4, 76, false, "rythme", "Reggae", "Регги",
                listOf(
                mapOf(KICK to "........X.......", RIM to "........X.......", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X..x....", SNARE to "........X.......", OPEN_HAT to "..x...x...x...x."),
                mapOf(KICK to "X.......X.......", RIM to "....x.......x...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X...X...X...X...", RIM to "........X.......", HAT to "..x...x...x...x."),
                ),
                setOf(1, 3),
                listOf(
                listOf(Triple(0, 'R', 3), Triple(4, '3', 2), Triple(6, '5', 4), Triple(12, '8', 2)),
                listOf(Triple(2, 'R', 2), Triple(6, '5', 2), Triple(8, '8', 2), Triple(12, '5', 2), Triple(14, '3', 2)),
                ),
                33,
                listOf(
                listOf(4 to 1, 12 to 1),
                listOf(2 to 1, 4 to 1, 10 to 1, 12 to 1),
                ),
                16, CompMode.CHORD, -1,
            ),
            Style(
                "country", 4, 112, false, "rythme", "Country", "Кантри",
                listOf(
                mapOf(KICK to "X.......X.......", SNARE to "o.o.X.o.o.o.X.o."),
                mapOf(KICK to "X...x...X...x...", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X..xX..xX..xX..x", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1),
                listOf(
                listOf(Triple(0, 'A', 4), Triple(8, 'A', 4)),
                listOf(Triple(0, 'R', 4), Triple(4, '5', 4), Triple(8, '8', 2), Triple(10, '5', 2), Triple(12, '3', 4)),
                ),
                32,
                listOf(
                listOf(4 to 2, 12 to 2),
                listOf(4 to 2, 6 to 2, 12 to 2, 14 to 2),
                ),
                25, CompMode.CHORD, -1,
            ),
            Style(
                "disco", 4, 116, false, "rythme", "Disco et synthés", "Диско и синти",
                listOf(
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", HAT to "..x...x...x...x."),
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", OPEN_HAT to "..x...x...x...x.", HAT to "x...x...x...x..."),
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", HAT to "xxxxxxxxxxxxxxxx"),
                mapOf(KICK to "X.......X.......", SNARE to "....X.......X...", HAT to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.....x...X.....", SNARE to "....X.......X..x", HAT to "x.x.x.x.x.x.x.x."),
                ),
                setOf(1, 2),
                listOf(
                (0 until 16 step 2).map { Triple(it, if (it % 4 == 2) '8' else 'R', 2) },
                (0 until 16 step 1).filter { it % 2 == 0 }.map { Triple(it, if (it % 4 == 2) '8' else 'R', 1) },
                ),
                38,
                listOf(
                (0 until 16 step 2).map { it to 1 },
                listOf(2 to 2, 6 to 2, 10 to 2, 14 to 2),
                ),
                81, CompMode.ARPEGGIO, 89,
            ),
            Style(
                "cinema", 4, 110, false, "doux", "Musique de film", "Музыка кино",
                listOf(
                mapOf(KICK to "X.....x.X.....x.", TOM to "....x.......x...", HAT to "xxxxxxxxxxxxxxxx"),
                mapOf(KICK to "X...X...X...X...", SNARE to "....X.......X...", TOM to "x.x.x.x.x.x.x.x."),
                mapOf(KICK to "X.......X.......", TOM to "X..x..x.X..x..x.", TOM to "....x.......x..."),
                mapOf(KICK to "X.......X.......", SNARE to "x.xxx.x.x.xxx.x."),
                mapOf(),
                ),
                setOf(1, 2),
                listOf(
                listOf(Triple(0, 'R', 8), Triple(8, 'R', 8)),
                (0 until 16 step 2).map { Triple(it, 'R', 2) },
                ),
                43,
                listOf(
                (0 until 16 step 2).map { it to 2 },
                (0 until 16 step 1).map { it to 1 },
                ),
                48, CompMode.ARPEGGIO, 49, 60, listOf(0 to 8, 8 to 8),
            ),
        )

        val IDS: List<String> get() = ALL.map { it.id }
        fun byId(id: String) = ALL.firstOrNull { it.id == id } ?: ALL[0]
    }
}
