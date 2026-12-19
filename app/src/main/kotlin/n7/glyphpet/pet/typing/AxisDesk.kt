package n7.glyphpet.pet.typing

import n7.glyphpet.pet.drawn.Cv
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Sunset run. A keystroke fires the exhaust and sends a pulse down both rails towards the pilot. */
internal class AxisDesk : Desk() {
    private var distance = 0f

    override fun draw(c: Cv, d: DeskInput) {
        val throttle = d.hit(220)
        val coast = (1 - d.sinceKey / 1500f).coerceIn(0f, 1f)
        val finish = if (d.sending) ease(min(d.sentP, 1 - d.sentP) * 5) else 0f
        distance += d.dtMs * (coast + throttle + 1.5f * d.heat) / 1100f
        val bend = sin(distance * 0.85f)
        val horizon = 12 + (2 * bend).roundToInt()
        val city = when (d.stage) {
            0 -> 0f
            1 -> d.stageIn(1800)
            else -> 1f
        }
        val gates = if (d.stage == 2) d.stageIn() else 0f
        skyline(c, d, city)
        c.scale(1 - gates * 0.88f)
        road(c, d, horizon, gates)
        if (finish > 0) banner(c, finish)
        val x = 12 + (1.6f * sin(distance * 0.85f - 0.5f)).roundToInt()
        val y = 17 + d.rest.roundToInt()
        racer(c, d, x, y, throttle)
    }

    private fun skyline(c: Cv, d: DeskInput, city: Float) {
        val sun = (0.61f + 0.10f * d.hit()) * (1 - 0.48f * city)
        for ((i, width) in sunset.withIndex()) {
            if (width > 0) c.block(12 - width, 2 + i, 12 + width, 2 + i, sun * (1 - i * 0.085f))
        }
        c.floor(10, 0.18f)
        for (side in -1..1 step 2) {
            for (i in 0..8) {
                val x = 12 + side * (i + 4)
                val peak = 6 + abs(i - 4)
                c.block(x, peak, x, 10, 0.09f)
                c.put(x, peak, 0.28f)
            }
            if (city > 0f) for (i in towers.indices) {
                val x = 12 + side * (5 + i * 3)
                val tower = if (side > 0) i else towers.lastIndex - i
                val roof = 10 - (city * towers[tower]).roundToInt()
                c.solid(x - 1, roof, x + 1, 10, 0.06f)
                c.block(x - 1, roof, x + 1, roof, 0.33f)
                for (y in roof + 2..9 step 2) {
                    val lit = (d.n + i + y / 2 + side) % 3 == 0
                    c.put(x, y, if (lit) 1f else 0.33f)
                }
            }
        }
    }

    private fun road(c: Cv, d: DeskInput, horizon: Int, gates: Float) {
        // The gaps between lane markings widen as they approach the bottom of the display.
        for (side in -1..1 step 2) {
            val x = horizon + side * 3f
            val end = 12 + side * 15f
            c.line(x, 10f, end, 23f, 0.35f)
            c.line(x + side, 10f, end + side * 3, 23f, 0.13f)
            d.recent(660) { _, age ->
                val t = age / 660f
                val p = t * t
                val q = (p + 0.11f + d.heat * 0.18f).coerceAtMost(1f)
                c.line(mix(x, end, p), 10 + p * 13, mix(x, end, q), 10 + q * 13, 1f)
            }
        }
        if (gates > 0f) {
            for (i in 0..1) {
                val p = (distance * 0.5f + i * 0.5f) % 1f
                val w = 3 + 9 * p * p
                val top = 8 - 8 * p * p
                val center = mix(horizon.toFloat(), 12f, p)
                val b = gates * (0.35f + 0.65f * sin(PIF * p))
                c.line(center - w * 0.6f, top, center + w * 0.6f, top, b)
                for (side in -1..1 step 2) {
                    val x = center + side * w
                    c.line(center + side * w * 0.6f, top, x, top + w * 0.45f, b)
                    c.line(x, top + w * 0.45f, x, 10 + w * 0.65f, b * 0.75f)
                }
            }
        }
    }

    /** The brief pause after a sprint unfurls a chequered finish banner between two posts. */
    private fun banner(c: Cv, finish: Float) {
        val width = (16 * finish).roundToInt()
        for (x in 4 until 4 + width) for (y in 4..9) {
            c.set(x, y, if ((x / 2 + y / 2) % 2 == 0) 0.96f else 0.055f)
        }
        c.block(3, 4, 3, 12, 0.6f * finish)
        c.block(20, 4, 20, 12, 0.6f * finish)
    }

    private fun racer(c: Cv, d: DeskInput, x: Int, y: Int, throttle: Float) {
        val wings = 5 + d.pet.species.stage.ordinal
        val boost = maxOf(throttle, d.heat)
        for (side in -1..1 step 2) {
            val tip = x + side * wings
            val motor = x + side * 4
            c.line(x.toFloat(), y - 1f, tip.toFloat(), y.toFloat(), 0.7f)
            c.line(x.toFloat(), y + 1f, tip.toFloat(), y.toFloat(), 0.26f)
            c.set(tip, y - 1, 1f)
            c.set(tip, y, 0.5f)
            c.set(motor, y, 0.17f)
            c.block(motor - 1, y + 1, motor + 1, y + 1, 0.45f + boost * 0.55f)
            val length = (3 * throttle + 2 * d.heat).roundToInt()
            for (i in 1..length) {
                c.put(motor, y + 1 + i, 1 - i * 0.14f)
                if (d.rush && i <= 2) c.put(motor - side, y + 1 + i, 0.43f)
            }
        }
        c.artSolid(cockpit, x - 3, y - 5, 0.4f)
        if (d.paused || d.t % 3300 in 2800..2930) {
            c.cut(x - 2, y - 3)
            c.cut(x + 2, y - 3)
        }
    }

    private companion object {
        val sunset = intArrayOf(2, 3, 4, 4, 0, 4, 0, 2)
        val towers = intArrayOf(4, 8, 6)
        val cockpit = listOf(
            "  ooo  ",
            " ooooo ",
            "#o.o.o#",
            "#ooooo#",
            " +###+ ",
            "##ooo##",
        )
    }
}
