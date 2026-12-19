package n7.glyphpet.pet.drawn

import n7.glyphpet.pet.Rarity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A gyroscope. The rings can tumble independently, but the pilot always faces the owner. */
internal object Axis : NewHero(
    "axis", listOf("Pivot", "Axis", "Axis Prime"), Rarity.MYTHIC,
    "В двух кольцах живёт крошечный дух. Стоит им совпасть, как открывается третья орбита.",
    mapOf(
        "calm" to "вращает кольца", "happy" to "прыгает на пружине", "habit" to "меняет обручи местами",
        "signature" to "открывает третью орбиту", "hungry" to "провожает глазами огонёк", "sad" to "роняет обручи",
        "tired" to "клюёт носом", "asleep" to "спит в колыбели", "eating" to "ловит огонёк по спирали",
        "game" to "раскрути волчок круговыми наклонами", "loved" to "сгибает кольцо в сердце", "dizzy" to "теряет равновесие",
        "tilt" to "балансирует на ребре", "charging" to "пускает ток по кольцам", "grow" to "разворачивает гироскоп",
    ),
) {
    override val pastimes = listOf(
        DrawnPastime("axis_coin", 4800, "монетка", "Ставит оба кольца на ребро и крутит их, как монетку."),
        DrawnPastime("axis_spring", 4800, "пружинка", "Сжимает кольца в пружинку и подбрасывает себя вверх."),
    )

    private const val SAMPLES = 112
    private val u = FloatArray(SAMPLES) { cos(TAU * it / SAMPLES) }
    private val v = FloatArray(SAMPLES) { sin(TAU * it / SAMPLES) }
    private enum class Eyes { OPEN, SHUT, SMILE, SAD, SPIN, PEEK }

    private class Gyro(val c: Cv, val st: Int) {
        private val depth = FloatArray(625) { -100f }
        val outer = 7.6f + st * 1.35f
        val inner = outer - 2.35f
        var cx = 12f
        var cy = 12f
        var light = 1f
        var eyes = Eyes.OPEN
        var look = 0
        /** [Eyes.SPIN]: how far the eyes have rolled, in quarters of a turn. */
        var roll = 0
        var mouth = false
        var size = 1f

        // Sample a swept sphere along each orbit. Keep only the nearest surface at each LED.
        // The camera is 55 cells away. Only the eyes stay clear when a rim sweeps across the pilot.
        fun ball(x: Float, y: Float, z: Float, radius: Float, gain: Float, pilot: Boolean = false) {
            val zoom = 55 / (55 - z)
            val px = cx + x * zoom
            val py = cy + y * zoom
            val r = radius * zoom
            val r2 = r * r
            for (j in maxOf(0, (py - r).toInt())..minOf(24, (py + r).toInt())) {
                val dy = j - py
                for (i in maxOf(0, (px - r).toInt())..minOf(24, (px + r).toInt())) {
                    val dx = i - px
                    val h2 = r2 - dx * dx - dy * dy
                    if (h2 < 0) continue
                    val h = sqrt(h2)
                    val at = j * 25 + i
                    val front = z + h / zoom
                    if (front <= depth[at] && (!pilot || abs(dx) > 3 || abs(dy) > 2)) continue
                    depth[at] = front
                    val diffuse = ((0.75f * h - 0.4f * dx - 0.52f * dy) / r).coerceIn(0f, 1f)
                    val shine = diffuse * diffuse * diffuse * diffuse
                    val shade = if (pilot) 0.29f + 0.82f * diffuse + 0.12f * (1 - h / r)
                        else (0.18f + 0.43f * diffuse + 0.42f * shine * shine) * (0.82f + 0.032f * z)
                    c.set(i, j, gain * shade)
                }
            }
        }

        // Two orthonormal vectors in the ring plane, followed by a turn in the screen plane.
        fun ring(radius: Float, yaw: Float, pitch: Float, bead: Float, roll: Float = 0f,
                 gain: Float = light, dy: Float = 0f, heart: Boolean = false, current: Float = 0f, studs: Boolean = true) {
            val ax = cos(yaw)
            val az = -sin(yaw)
            val bx = az * sin(pitch)
            val by = cos(pitch)
            val bz = -ax * sin(pitch)
            val cr = cos(roll)
            val sr = sin(roll)
            val bu = cos(bead)
            val bv = sin(bead)
            fun point(a: Float, b: Float, width: Float, power: Float) {
                val x = radius * (if (heart) a * a * a else a)
                // A heart's dip at the top and tapered point below, with the pilot in the hollow.
                val y = radius * (if (heart) (((8 * b - 8) * b + 2) * b * b + 19 * b - 4) / 17 else b)
                val rx = ax * x + bx * y
                val ry = by * y
                ball(rx * cr - ry * sr, rx * sr + ry * cr + dy, az * x + bz * y, width, power)
            }
            for (i in u.indices) {
                val d = if (current > 0) (u[i] * bu + v[i] * bv).coerceAtLeast(0f) else 0f
                val arc = current * d * d * d * d
                point(u[i], v[i], 0.83f + 0.32f * arc, gain + arc)
            }
            if (studs) {
                point(bu, bv, 1.29f, gain * 1.65f)
                point(-bu, -bv, 1.29f, gain * 1.65f)
            }
        }

        fun pilot() {
            ball(0f, 0f, 2.1f, (3.15f + 0.77f * st) * size, light, pilot = true)
            val x = cx.roundToInt()
            val y = cy.roundToInt()
            for (side in -1..1 step 2) {
                val i = x + side * (if (st == 0) 1 else 2) + look
                c.cut(i, y)
                when (eyes) {
                    Eyes.OPEN -> c.cut(i, y - 1)
                    Eyes.SHUT -> c.cut(i + side, y)
                    Eyes.PEEK -> if (side > 0) c.cut(i, y - 1) else c.cut(i + side, y)
                    Eyes.SMILE -> { c.cut(i, y - 1); c.cut(i + side, y) }
                    Eyes.SAD -> { c.cut(i, y + 1); c.cut(i + side, y - 1) }
                    // Each eye rolls on its own, one up while the other is down; they never join into a mouth.
                    Eyes.SPIN -> when ((roll + 1 + side) % 4) {
                        0 -> c.cut(i, y - 1)
                        2 -> c.cut(i, y + 1)
                        else -> c.cut(i + side, y)
                    }
                }
            }
            if (mouth) c.cut(x, y + 2)
        }

        fun orbit(a: Float, wind: Float = 0f) {
            for (j in 0..1) {
                val spin = a + j * 1.35f + 0.48f
                ring(if (j == 0) outer else inner, spin, 0.54f + 0.42f * sin(a + 2 * j), -a, wind)
            }
        }
    }

    private fun Gyro.pastime(col: String, t: Long, ms: Long) {
        val p = seg(t, Drawn.PASTIME_EDGE, ms - Drawn.PASTIME_EDGE)
        val k = ease(minOf(p, 1 - p) * 5)
        val a = TAU * ((Drawn.pastimeStart % 3200) + t) / 3200
        val bounce = sin(p * TAU * 3)
        for (i in 0..1) {
            val coin = col == "axis_coin"
            val normal = a + i * 1.35f + 0.48f
            val stop = if (coin) TAU / 4 else 0f
            val edge = if (p < 0.5f) Drawn.PASTIME_EDGE else ms - Drawn.PASTIME_EDGE
            val turnCount = ((normal - stop) / TAU + (edge - t) / 3200f).roundToInt()
            val yaw = mix(normal, stop + turnCount * TAU, k)
            val pitch = mix(0.54f + 0.42f * sin(a + 2 * i), if (coin) 0f else 1.24f, k)
            val turn = if (coin) TAU * 2 * ease(p) else 0f
            val offset = if (coin) 0f else k * (3 + (1 - 2 * i) * (1.5f + bounce))
            ring(if (i == 0) outer else inner, yaw, pitch, -a, turn, dy = offset)
        }
        if (col == "axis_spring") cy -= k * (1 + 3 * bounce)
    }

    override fun draw(c: Cv, col: String, t: Long, st: Int, tilt: Float) {
        if (col == "game") {
            val a = TAU * t / 1600
            return top(c, st, 2 * a, 8f, a, 1 - seg(t % 1600, 0, 420), false, 1f)
        }
        val startle = if (DrawnFeel.live) DrawnFeel.startleMs else -1
        val wind = if (DrawnFeel.live) DrawnFeel.wind.coerceIn(0f, 1f) else 0f
        val extra = pastimes.firstOrNull { it.id == col }
        if (extra != null && (t < Drawn.PASTIME_EDGE || t >= extra.ms - Drawn.PASTIME_EDGE)) return calmNow(c, t, st)
        with(Gyro(c, st)) {
            if (blink(t)) eyes = Eyes.SHUT
            when {
                startle in 0..1500 -> {
                    val k = ease(seg(startle, 0, 180)) * (1 - ease(seg(startle, 620, 1500)))
                    size = 1 - 0.22f * k
                    val a = startle / 220f
                    ring(outer * (1 - 0.45f * k), 0.5f * (1 - k), 0.3f, a)
                    ring(inner, 1.4f * (1 - k), 0f, -a)
                    if (k > 0.65f) eyes = if (startle < 600) Eyes.SHUT else Eyes.PEEK
                }
                wind > 0f -> orbit(t * TAU / 3200, wind * (2 + 0.75f * sin(DrawnFeel.timeMs / 120f)))
                extra != null -> pastime(col, t, extra.ms)
                else -> clip(col, t, tilt)
            }
            pilot()
        }
    }

    private fun Gyro.clip(col: String, t: Long, tilt: Float) {
        val a = TAU * t / Drawn.length(col)
        val wave = sin(a)
        val idle = TAU * t / 3200
        when (col) {
            "calm" -> orbit(idle)
            "happy" -> {
                val hop = abs(wave)
                cy += 2 - 4 * hop
                if (hop > 0.5f) eyes = Eyes.SMILE
                ring(outer, 0f, 1.4f - hop, a, dy = 1f)
                ring(inner, a, 1.3f - hop, -a, dy = 2f)
            }
            "habit" -> {
                val swap = 0.5f - 0.5f * cos(a)
                ring(mix(outer, inner, swap), wave, 0.35f, 2 * a)
                ring(mix(inner, outer, swap), -wave, -0.35f, -2 * a)
                look = wave.roundToInt()
            }
            "signature" -> {
                val lock = ease(seg(t, 0, 1500)) * (1 - ease(seg(t, 5000, 6400)))
                val open = ease(seg(t, 1500, 2600)) * (1 - ease(seg(t, 3900, 5000)))
                for (i in 0..2) {
                    if (i == 2 && open == 0f) continue
                    val yaw = mix(idle + i * 1.35f + 0.48f, if (t < 3200) 0f else 2 * TAU, lock)
                    val pitch = mix(0.54f + 0.42f * sin(idle + 2 * i), 1.15f * open, lock)
                    val roll = open * (i - 1) * TAU / 6 + TAU * ease(seg(t, 1500, 5000))
                    ring(mix(if (i == 0) outer else inner, outer, lock), yaw, pitch, -idle, roll,
                        gain = if (i == 2) open else 1f, current = open * 0.7f)
                }
                if (open > 0.8f) eyes = Eyes.SMILE
            }
            "sad" -> {
                eyes = Eyes.SAD
                light = 0.72f
                ring(outer, 0.2f * wave, 1.17f, a, dy = 5 + wave)
                ring(inner, -0.2f * wave, 1.33f, -a, dy = 7 + wave)
                cy += 2 + wave
            }
            "hungry", "eating" -> {
                if (col == "eating" && t < 400 && Drawn.cameFrom[kind] == "sad") return clip("sad", t, tilt)
                val eat = if (col == "eating") ease(seg(t, 480, 2360)) else 0f
                val r = outer * (1 - eat)
                val angle = a * 2 + eat * TAU
                light = 0.72f + 0.4f * eat
                ring(outer, 0f, 0.45f, angle, studs = false)
                ring(inner, a, 0.8f, -a)
                ball(r * cos(angle), r * sin(angle) * 0.9f, 3f, 1.55f, 2.2f)
                look = (cos(angle) * (1 - eat)).roundToInt()
                mouth = eat < 0.72f
                if (eat > 0.72f) { eyes = Eyes.SMILE; size = 1 + 0.12f * sin(TAU * 3 * eat) }
            }
            "tired" -> {
                val nod = (1 - cos(a)) / 2
                ring(outer, 0.4f * wave, 0.5f + nod, a)
                ring(inner, -0.6f * wave, 0.4f + nod, -a, dy = 3 * nod)
                cy += 3 * nod
                if (nod > 0.45f) eyes = Eyes.SHUT
            }
            "asleep" -> {
                cy += 3 + 0.55f * wave
                light = 0.78f
                eyes = if (DrawnFeel.live && DrawnFeel.peek) Eyes.PEEK else Eyes.SHUT
                ring(outer, 0f, 1.28f, 0.3f * wave, 0.16f * wave, dy = 2f)
                ring(inner, 0f, 1.36f, -0.3f * wave, 0.16f * wave, dy = 4f)
            }
            "loved" -> {
                eyes = Eyes.SMILE
                val beat = abs(wave)
                ring(outer + 0.65f * beat, 0f, 0f, a, heart = true, current = 1f)
                ring(inner, 0f, 0f, -a, heart = true, gain = 0.45f + beat * 0.4f)
                size = 0.9f + 0.1f * beat
            }
            "dizzy" -> {
                eyes = Eyes.SPIN
                roll = (t / 160).toInt()
                ring(outer, 2 * a, wave, 3 * a, a)
                ring(inner, -2 * a, -wave, -3 * a, -a)
                cx += 1.7f * sin(2 * a)
                cy += 1.7f * cos(2 * a)
            }
            "tilt" -> {
                ring(outer, tilt * 1.35f, 0.35f, a, tilt * 0.7f)
                ring(inner, -tilt, 0.6f + 0.4f * wave, -a)
                cx += 2 * tilt
                look = tilt.roundToInt()
            }
            "charging" -> {
                val energy = if (DrawnFeel.live) DrawnWorld.battery else 0.65f
                light = 0.55f + 0.42f * energy
                ring(outer, 0.25f, 0.35f, -a, gain = 0.38f, current = 1.6f)
                ring(inner, -0.25f, -0.35f, a, gain = 0.48f, current = 1.6f)
                size = 1 + 0.07f * sin(2 * a)
            }
            "grow" -> {
                val first = ease(seg(t, 500, 3000))
                val second = ease(seg(t, 2400, 5200))
                size = 0.8f + 0.2f * first
                if (first < 0.5f) eyes = Eyes.SHUT
                ring(outer * first, idle + 0.48f, 0.54f + 0.42f * sin(idle), -idle)
                ring(inner * second, idle + 1.83f, 0.54f + 0.42f * sin(idle + 2), -idle)
            }
        }
    }

    /** A weighted spindle. The faster it spins, the more upright it stands. */
    fun top(c: Cv, st: Int, phase: Float, speed: Float, direction: Float, flash: Float, party: Boolean, play: Float) {
        with(Gyro(c, st)) {
            val k = ease(play)
            val energy = (abs(speed) / 10).coerceAtMost(1f)
            val lean = 0.46f * (1 - energy) * cos(phase * 0.5f) * k
            val radius = outer * (1 - 0.18f * k)
            val tilt = mix(0.52f, 1.24f, k)
            if (k > 0.08f) {
                // A fixed pivot and narrowing metal bands below the flywheel.
                for (j in 0..6) {
                    val y = (9f - j) * k
                    val w = 0.7f + j * 0.72f
                    val x = j * lean
                    ball(x, y, 0f, w * 0.46f, k * 0.62f)
                    if (j % 2 == 0) {
                        cx = 12 + x
                        cy = 12 + y
                        ring(w, 0f, 1.32f, phase, lean, gain = k * 0.82f, studs = false)
                        cx = 12f
                        cy = 12f
                    }
                }
            }
            cx = 12 + 8 * lean
            cy = 12 + k
            ring(radius, 0f, tilt, phase, lean, gain = 0.9f + flash, current = 1f)
            cy -= 2 * k
            ring(radius * 0.78f, 0f, tilt, phase + TAU / 4, lean, current = energy)
            cy -= 3 * k
            cx += 3 * lean
            size = 1 - k * 0.14f
            if (flash > 0 || party) eyes = Eyes.SMILE
            pilot()
            if (k > 0.08f) {
                // The bright end of the rim follows the hand, independently of the rotor.
                val handX = cos(direction)
                val handY = sin(direction)
                for (i in u.indices) {
                    val dot = u[i] * handX + v[i] * handY
                    val glow = ((dot - 0.85f) / 0.15f).coerceIn(0f, 1f)
                    c.put(12 + 11.4f * u[i], 12 + 11.4f * v[i], k * (0.09f + 0.65f * flash + glow))
                }
            }
        }
    }
}
