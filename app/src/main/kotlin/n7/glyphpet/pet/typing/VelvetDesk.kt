package n7.glyphpet.pet.typing

import n7.glyphpet.pet.drawn.Cv
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** The moth carries the shuttle. Each pass lays a row of silk, then retraces the finished embroidery. */
internal class VelvetDesk : Desk() {
    private fun needle(n: Int): Int {
        val col = n % 14
        return if (col < 7) 6 + 2 * col else 18 - 2 * (col - 7)
    }

    override fun draw(c: Cv, d: DeskInput) {
        val n = (d.n + 1).coerceAtLeast(0)
        val tap = d.hit(200)
        val direction = if (n / 7 % 2 == 0) 1 else -1
        val x = needle(n)
        // Use the same tempo-adjusted clock as the engine, including a resumed session.
        val progress = d.typed.toFloat() / Typing.STAGE_MS
        val hem = when (d.stage) {
            0 -> 3 + (3 * progress).roundToInt()
            1 -> 6 + (4 * (progress - 1)).roundToInt()
            else -> 10 + (3 * ease((progress - 2) * 5)).roundToInt()
        }
        // The beam and two wound bobbins stay fixed while the silk feeds down between them.
        c.block(2, 8, 22, 8, 0.4f)
        for (side in -1..1 step 2) {
            c.rows(bobbin, 11 + side * 9, 6, if (side == direction) 0.21f + 0.12f * tap else 0.15f)
        }
        // Long, loose warp threads are gradually taken up by the patterned fabric.
        for (i in 6..18 step 2) {
            val length = if (i % 4 == 0) 2 else 1
            val end = maxOf(hem + length + 8, 19 - abs(i - 12) / 2)
            c.block(i, 9 + hem, i, end, if (i == x) 0.8f else 0.18f)
            c.put(i, end, 0.48f)
        }
        for (j in 0 until hem) {
            val y = 9 + j
            val band = if (d.sending) 1 - abs(d.sentP * (hem + 4) - j - 2) / 2 else 0f
            for (i in 0..14) {
                val stitch = when (pattern[j][i]) {
                    'o' -> 0.93f
                    '#' -> 0.48f
                    '+' -> 0.21f
                    else -> 0.055f
                }
                val laying = hem < pattern.size && j == hem - 1 && (i - 7) * direction > (x - 12) * direction
                val light = if (laying) 0.06f else stitch
                c.put(i + 5, y, mix(light, 1f, band.coerceAtLeast(0f)))
            }
        }
        // The last keys leave a short diagonal glint in the weave. During a rush both edges light up.
        d.recent(660) { key, age ->
            val needle = needle(key.n + 1)
            val y = 9 + (age * (hem - 1) / 660).toInt()
            c.put(needle, y, 1f - age / 800f)
            if (d.rush) c.put(24 - needle, y, 1f - age / 800f)
        }
        val lift = if (d.sending) (2 * sin(d.sentP * PIF)).roundToInt() else 0
        val cx = x.coerceIn(7, 17)
        val cy = 5 - lift
        c.line(cx.toFloat(), cy + 1f, x.toFloat(), 9f, 0.4f + 0.6f * tap)
        c.artSolid(if (d.paused && !d.sending) asleep else shuttle, cx - 2, cy - 2, 0.37f)
        val flying = tap > 0.35f || d.sending
        val reach = if (flying) 3 + d.pet.species.stage.ordinal else 3
        for (side in -1..1 step 2) {
            for (i in 3..reach) {
                val top = if (flying) cy - i + 2 else cy
                c.block(cx + side * i, top, cx + side * i, cy + 1, if (i == reach) 0.9f else 0.36f)
            }
        }
    }

    private companion object {
        val bobbin = listOf("ooo", "+#+", "###", "+#+", "ooo")
        val shuttle = listOf(" # # ", "ooooo", "o.o.o", " ### ")
        val asleep = listOf(" # # ", "ooooo", "#...#", " ### ")
        val pattern = listOf(
            "o+o+o+o+o+o+o+o",
            "#.....###.....#",
            "+.++.#ooo#.++.+",
            "#..o.#o#o#.o..#",
            "+..#ooooooo#..+",
            "#...#ooooo#...#",
            "+....#ooo#....+",
            "#.ooo..#..ooo.#",
            "+..##o.#.o##..+",
            "#....#o#o#....#",
            "+......#......+",
            "#..+..###..+..#",
            "o+o+o+o+o+o+o+o",
        )
    }
}
