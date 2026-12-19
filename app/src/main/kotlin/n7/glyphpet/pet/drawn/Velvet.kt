package n7.glyphpet.pet.drawn

import n7.glyphpet.pet.Rarity
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** A silk moth. When startled it hides behind the two eyespots on its forewings. */
internal object Velvet : NewHero(
    "velvet", listOf("Floss", "Velvet", "Midnight Velvet"), Rarity.LEGENDARY,
    "Бархат притворяется совой, но один глаз на крыле выдаёт его подмигиванием",
    mapOf(
        "calm" to "переливается шёлк", "happy" to "трепещет крыльями", "habit" to "чистит усики",
        "signature" to "совиная маска", "hungry" to "ищет нектар", "sad" to "узор стекает вниз",
        "tired" to "засыпает на лету", "asleep" to "укутался в крылья", "eating" to "пьёт свет из цветка",
        "game" to "повтори наклонами вспышки фонарей", "loved" to "сердечки на крыльях", "dizzy" to "крылья вразнобой",
        "tilt" to "ловит ветер крылом", "charging" to "наливается светом", "grow" to "выходит из кокона",
    ),
) {
    override val pastimes = listOf(
        DrawnPastime("dress_rehearsal", 4800, "репетиция", "Пробует пугать одним крылом, потом другим и наконец обоими сразу."),
        DrawnPastime("silk_wave", 4800, "волна шёлка", "Пускает складку света от левого крыла к правому и обратно."),
    )

    // Left half including the centre column. All poses share a pivot, so each wing
    // can fold independently without moving the face. Four levels of silk thread.
    private class Wing(val top: Int, vararg val rows: String) {
        /** [gain] lights the wing, [body] the head, feelers and body (from column [BODY_FROM] in): one light for both halves. */
        fun paint(c: Cv, side: Int, gain: Float = 1f, body: Float = gain) {
            rows.forEachIndexed { dy, row ->
                row.forEachIndexed { x, ch ->
                    val light = when (ch) {
                        '#' -> 1f
                        '+' -> 0.56f
                        'o' -> 0.23f
                        '.' -> 0.08f
                        else -> 0f
                    }
                    if (light > 0) c.put(12 + side * (12 - x), top + dy, light * (if (x < BODY_FROM) gain else body))
                }
            }
        }
    }

    private val bud = Wing(4,
        "         #o",
        "          #",
        "           ##",
        "     ++  ####",
        "    o##+ ####",
        "    #+o ## ##",
        "    #+o ## ##",
        "    o#o+ ####",
        "     +#oo###+",
        "      +o.o###",
        "     o#oo +o+",
        "     # +o ###",
        "     +#o+  +o",
        "      ++   ##",
        "            +",
    )

    private val closedBud = Wing(4,
        "         #o",
        "          #",
        "           ##",
        "       + ####",
        "      +# ####",
        "      #+## ##",
        "      #+## ##",
        "      +# ####",
        "       +o###+",
        "        oo###",
        "       ++ +o+",
        "       #+ ###",
        "       ++  +o",
        "           ##",
        "            +",
    )

    private val silk = Wing(2,
        "       ##",
        "       o##",
        "         o#",
        "   oo      #",
        "   +#+    +##",
        "   #o#+  ####",
        "  o# +o #####",
        "  #+ o+ ## ##",
        "  #o #o ## ##",
        "  o# +. #####",
        "   #o o o###+",
        "   oo#+ +o###",
        "    o++o.+ooo",
        "    +#+.+ ###",
        "    #o#+o +o+",
        "   +# +o+ ###",
        "   #+ .+o  +o",
        "    +##o   +#",
        "     o+     o",
        "      o#",
    )

    private val closedSilk = Wing(2,
        "       ##",
        "       o##",
        "         o#",
        "   oo      #",
        "     +#   +##",
        "     #+# ####",
        "    o#+o ####",
        "    # + ## ##",
        "    # o ## ##",
        "    o#.o#####",
        "     +#oo###+",
        "      o+ o###",
        "      +oo+ooo",
        "     o#.+ ###",
        "     # o+ +o+",
        "     +# + ###",
        "      o#+  +o",
        "       +   +#",
        "            o",
    )

    private val velvet = Wing(2,
        "       ##",
        "       o##",
        "         o#",
        "   +oo     #",
        "  +###oo  +##",
        "  #+..o+ ####",
        " o# o+  #####",
        " #o ##o ## ##",
        " #. +o+ ## ##",
        " oo.    #####",
        "  #+oo+ o###+",
        "  .+##+ +o###",
        "    o++o.+ooo",
        "   o#..o+ ###",
        "  o# +o o +o+",
        "  #+ #+ + ###",
        "  o# + .o  +o",
        "   #o.o#   +#",
        "   o###     o",
        "    #+",
        "     #o",
        "       ++",
    )

    private val closedVelvet = Wing(2,
        "       ##",
        "       o##",
        "         o#",
        "   oo      #",
        "   +#+    +##",
        "   #o#+  ####",
        "  o# +o #####",
        "  #+ o+ ## ##",
        "  #o #o ## ##",
        "  o# +. #####",
        "   #o o o###+",
        "   oo#+ +o###",
        "    o++o.+ooo",
        "    +#+.+ ###",
        "    #o#+o +o+",
        "   +# +o+ ###",
        "   #+ .+o  +o",
        "   o#o+#   +#",
        "    o##     o",
        "     #+",
        "      #o",
        "       +o",
    )

    private val mantle = Wing(3,
        "    o#o  ##",
        "   o###  o#",
        "   #o+##o  #",
        "  +#  o##o +#",
        "  #  oo. +###",
        " o# +#+o  ###",
        " # +#+##  ###",
        " # #o ## #  #",
        " o ++o#+ o###",
        "  # o#+ oo+#+",
        "  oo   +#  +#",
        "   +###o o ##",
        "    o#o o+  +",
        "    #. o#  +o",
        "   +#+ +  ###",
        "   #+ o o  +o",
        "   o#o+#   +#",
        "    o##     o",
        "     #+",
        "      #o",
        "       +o",
    )

    private val owl = Wing(2,
        "     o",
        "    +#o",
        "   o###o",
        "   #++##o",
        "  ##o.+##o",
        " ##.   o##o",
        " #o +##+ +#+o",
        " # +####+ o##",
        " # #+  ##  o#",
        " + #   ##  .o",
        " + ##  ##  o+",
        " o +####+ +##",
        "  # +##+ o +#",
        "  +o    o#  +",
        "   +####+   o",
        "    +oo.  +o.",
        "    o#o.o###o",
        "     +###o+##",
        "      o+o  ++",
        "        o##o.",
        "          ++o",
    )

    private val cocoon = Wing(3,
        "        ##",
        "        +#o",
        "          #",
        "           #",
        "          o##",
        "         ####",
        "        +####",
        "       o#####",
        "       +#  ##",
        "      o+#####",
        "     o##o###o",
        "     #+o##+o#",
        "     #. +o###",
        "     o#  +#o.",
        "      #+.#o o",
        "      o###.+#",
        "       +#o+#o",
        "        o##o+",
        "          +##",
        "            +",
    )

    private val open = arrayOf(bud, silk, velvet)
    private val folded = arrayOf(closedBud, closedSilk, closedVelvet)

    private fun wing(c: Cv, st: Int, side: Int, fold: Boolean, gain: Float = 1f, body: Float = gain) {
        (if (fold) folded else open)[st].paint(c, side, gain, body)
    }

    private fun shut(c: Cv, side: Int) {
        val x = 12 + 2 * side
        c.set(x, 9, 1f)
        c.cut(x, 10)
        c.cut(x + side, 10)
    }

    /** Light moves along existing threads only. No added LEDs in the holes or on the face. */
    private fun sheen(c: Cv, front: Float, across: Boolean = false, strength: Float = 0.8f) {
        for (i in c.v.indices) {
            val x = i % 25
            val y = i / 25
            if (c.v[i] == 0f || (x in 8..16 && y in 7..12)) continue
            val d = abs((if (across) x else y) - front)
            val band = (1 - d / 3).coerceIn(0f, 1f)
            c.v[i] = mix(c.v[i] * 0.76f, 1f, band * strength)
        }
    }

    private fun owlEye(c: Cv, side: Int, wink: Boolean, gain: Float) {
        owl.paint(c, side, gain)
        if (!wink) return
        for (y in 8..14) for (x in 2..9) {
            val v = when {
                y == 11 && x in 3..8 -> 1f
                y == 10 && (x == 2 || x == 9) -> 0.56f
                else -> 0f
            }
            c.set(12 + side * (12 - x), y, v * gain)
        }
    }

    fun mask(c: Cv, st: Int, p: Float, wink: Boolean) {
        val edge = minOf(p, 1 - p)
        for (side in sides) when {
            edge < 0.08f -> wing(c, st, side, false)
            edge < 0.15f -> wing(c, st, side, true)
            edge < 0.21f -> mantle.paint(c, side)
            else -> owlEye(c, side, wink && side < 0, 0.86f + 0.14f * sin(TAU * p * 3))
        }
    }

    private val sides = intArrayOf(-1, 1)

    private val lantern = listOf(
        "  ooo  ",
        " +###+ ",
        "+#o#o#+",
        "##o#o##",
        "##o#o##",
        "+#o#o#+",
        " +###+ ",
        "  ooo  ",
        "   #   ",
        "  #+#  ",
    )

    /** With wings tucked in the moth listens. Open wings invite an answer. */
    fun lanterns(c: Cv, st: Int, t: Long, lit: Int, ready: Boolean, lean: Float, won: Boolean, missed: Boolean) {
        for (side in sides) {
            val x = 12 + side * 6
            val on = lit == side || won
            val y = if (on) 3 else 4
            for (j in 1 until y) c.put(x, j, 0.26f)
            c.rows(lantern, x - 3, y, if (on) 0.78f else 0.085f)
            if (on) for (j in y + 2..y + 5) c.put(x, j, 1f)
        }
        val x = 12 + (if (ready) (lean * 5).roundToInt() else lit * 2)
        val y = if (won) 16 else 18
        c.rows(if (missed) sleepy else pilot, x - 2, y - 3)
        val wide = (ready || won) && t % 480 > 100
        for (side in sides) {
            val span = if (wide) 4 + st else 3
            for (i in 2..span) {
                val h = if (wide) i / 2 else 1
                val dx = x + side * i
                for (j in -h..0) {
                    val edge = j == -h || i == span
                    c.put(dx, y + j, if (edge) 0.92f else 0.27f)
                }
                if (i < span) {
                    c.put(dx, y + 1, 0.5f)
                    c.put(dx, y + 2, if (i == 2) 0.26f else 0.74f)
                }
            }
        }
    }

    private val pilot = listOf(" # # ", "  o  ", "ooooo", "o.o.o", "  #  ", "  +  ")
    private val sleepy = listOf(" # # ", "  o  ", "ooooo", "##.##", "  #  ", "  +  ")

    private fun sleep(c: Cv, st: Int, t: Long) {
        for (side in sides) cocoon.paint(c, side)
        // The last two pairs of folds develop as the wings grow.
        val hem = 18 + st * 2
        for (y in hem + 1..22) for (x in 5..19) c.cut(x, y)
        if (st < 2) for (x in 11..13) c.put(x, hem + 1, 0.44f)
        sheen(c, 17f + 6f * sin(TAU * t / 4000), strength = 0.5f)
        if (DrawnFeel.live && DrawnFeel.peek) {
            c.set(9, 11, 1f)
            c.cut(10, 10)
        }
    }

    private fun pastime(c: Cv, col: String, st: Int, t: Long, ms: Long) {
        val edge = Drawn.PASTIME_EDGE
        if (t < edge || t >= ms - edge) return calmNow(c, t, st)
        val p = seg(t, edge, ms - edge)
        if (col == "silk_wave") {
            val front = -2 + 28 * sin(p * TAU / 2)
            for (s in sides) wing(c, st, s, abs(front - (12 + 7 * s)) < 3)
            sheen(c, front, across = true)
        } else {
            for (s in sides) {
                val local = when {
                    p > 0.6f -> (p - 0.6f) / 0.4f
                    s < 0 -> p / 0.3f
                    else -> (p - 0.3f) / 0.3f
                }
                when {
                    local !in 0.1f..0.9f -> wing(c, st, s, false)
                    local !in 0.25f..0.75f -> mantle.paint(c, s)
                    else -> owlEye(c, s, false, 0.7f + 0.3f * sin(local * TAU / 2))
                }
            }
        }
    }

    override fun draw(c: Cv, col: String, t: Long, st: Int, tilt: Float) {
        if (DrawnFeel.live && DrawnFeel.startleMs >= 0) {
            val ms = DrawnFeel.startleMs
            return mask(c, st, ms / STARTLE_MS.toFloat(), ms in 850..1070)
        }
        pastimes.firstOrNull { it.id == col }?.let { return pastime(c, col, st, t, it.ms) }
        when (col) {
            "signature" -> return mask(c, st, t / 6400f, t in 2940..3350 || t in 3990..4270)
            "asleep" -> return sleep(c, st, t)
            "game" -> {
                val beat = t % 3200
                val first = if (t < 3200) -1 else 1
                val lit = when (beat) {
                    in 360..770, in 1800..2100 -> first
                    in 960..1370 -> -first
                    else -> 0
                }
                return lanterns(c, st, t, lit, beat in 1560..2559, tilt, beat in 2560..2900, false)
            }
            "grow" -> {
                if (t < 2200) return sleep(c, st, t)
                for (s in sides) wing(c, st, s, t < 3400 || t in 4100..4399 || t in 4800..4979)
                sheen(c, 26 - 30 * seg(t, 2200, 6300))
                return
            }
            "eating" -> if (t < 400 && Drawn.cameFrom[kind] == "sad") return draw(c, "sad", t, st, 0f)
        }

        val wind = if (DrawnFeel.live) DrawnFeel.wind.coerceIn(0f, 1f) else 0f
        val beat = sin(TAU * t / 3200)
        for (s in sides) {
            val fold = when {
                wind > 0.15f -> sin(t / (90f - wind * 50) + s * 0.45f) > 0f
                col == "tilt" -> tilt * s > 0.16f
                col == "happy" -> t in 320..1700 && t % 320 < 160
                col == "dizzy" -> sin(TAU * t / 600) * s > 0f
                col == "tired" -> t in 640..2900
                col == "sad" -> true
                col == "loved" -> t in 120..350 || t in 1550..1770
                col == "hungry" || col == "eating" -> t < 2340
                else -> t in 1260..1500 || t in 1640..1820
            }
            val gain = when (col) {
                "dizzy" -> 0.74f + 0.26f * sin(TAU * t / 600) * s
                "tilt" -> 0.76f - tilt * s * 0.19f + 0.05f * sin(TAU * t / 1200)
                "sad" -> 0.52f
                "tired" -> 0.68f + beat * 0.17f
                else -> 1f
            }
            // The wings may differ in light, the face never does: a seam down its middle would split it.
            wing(c, st, s, fold, gain, if (col == "dizzy" || col == "tilt") 1f else gain)
            val closed = when (col) {
                "happy" -> t in 320..1750
                "loved" -> t in 220..1650
                "tired" -> t in 520..1110 || t in 1420..2800
                "dizzy" -> (t / 300) % 2 == (if (s < 0) 0L else 1L)
                "sad" -> t in 1000..2070
                "eating" -> t in 980..1940
                else -> blink(t)
            }
            if (closed) shut(c, s)
        }
        when (col) {
            "calm" -> sheen(c, -3 + 31 * t / 3200f, strength = 0.48f)
            "happy" -> sheen(c, 12 + 13 * sin(TAU * t / 800), across = true)
            "habit" -> groom(c, st, t)
            "hungry", "eating" -> nectar(c, t, col == "eating")
            "sad" -> sheen(c, 6 + 20 * (t % 1600) / 1600f, strength = 0.4f)
            "loved" -> if (t in 360..1540) {
                val offset = 6 + st
                for (s in sides) {
                    val x = 12 + s * offset
                    c.hole(x.toFloat(), 10f, 2.2f)
                    c.rows(heart, x - 1, 9, 0.24f + 0.06f * sin(TAU * t / 520))
                }
            }
            "charging" -> {
                val front = 25 - 28 * t / 3200f
                for (i in c.v.indices) if (i / 25 < front) c.v[i] *= 0.27f
                sheen(c, front)
            }
        }
    }

    private val heart = listOf("o.o", "ooo", ".o.")
    private val bloom = listOf(".+o+.", "o###o", "+#o#+", ".ooo.")

    /** Unroll a drinking tube, then draw the nectar up it as the flower dims. */
    private fun nectar(c: Cv, t: Long, meal: Boolean) {
        val reach = if (meal) ease(seg(t, 400, 1000)) - ease(seg(t, 1710, 2200)) else 0.25f + 0.19f * sin(TAU * t / 1600)
        val end = 13 + (7 * reach).roundToInt()
        for (y in 13..end) {
            val x = 12 + (2 * sin((y - 13) * TAU / 14)).roundToInt()
            for (i in x - 1..x + 1) c.cut(i, y)
            c.put(x, y, if (meal && abs(20 - (t - 1000) / 100 - y) < 2) 1f else 0.55f)
        }
        if (!meal || t < 1950) {
            val light = if (meal) 1 - ease(seg(t, 1250, 1950)) else 0.82f + 0.16f * sin(t / 220f)
            c.rows(bloom, 10, 20, light * BODY)
        }
        if (meal && t >= 1950) sheen(c, 24 - 28 * seg(t, 1950, 3150))
    }

    /** One feeler at a time folds down to the cheek. */
    private fun groom(c: Cv, st: Int, t: Long) {
        val side = if (t < 1600) -1 else 1
        val top = open[st].top
        val drop = (3 * sin(TAU * (t % 1600) / 3200)).roundToInt()
        if (drop == 0) return
        val width = if (st == 0) 3 else 5
        for (y in top..5) for (dx in 1..width) c.cut(12 + side * dx, y)
        val x = 12 + side * width
        val y = top + drop
        c.line((12 + side).toFloat(), 5f, x.toFloat(), y.toFloat(), 0.66f)
        c.put(x, y, 1f)
        c.put(x - side, y, 1f)
    }

    const val STARTLE_MS = 1600L

    /** The first column of a [Wing] drawing that belongs to the body. */
    private const val BODY_FROM = 8
}
