package n7.glyphpet.pet

import n7.glyphpet.pet.drawn.Axis
import n7.glyphpet.pet.drawn.Cv
import n7.glyphpet.pet.drawn.Drawn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class AxisTest {
    @Test
    fun `only full circles wind the top and either direction works`() {
        val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
        val scene = Scene(SpeciesForms.of("axis", Stage.ADULT), Mood.CONTENT, tiltY = 0f)
        engine.haptics = mutableListOf()
        engine.tick(40, scene)
        assertTrue(engine.trick("axis", seed = 7L))
        fun play(frames: Int, gesture: (Int) -> Pair<Float, Float>): Int {
            var hits = 0
            repeat(frames) {
                val (dx, dy) = gesture(it)
                val frame = engine.tick(40, scene.copy(tilt = dx, tiltY = dy))
                assertTrue(frame.any { it > 0 })
                hits += engine.haptics!!.count { it.kind == HapticKind.BALL_HIT }
                engine.haptics!!.clear()
            }
            return hits
        }
        assertEquals(0, play(40) { 0f to 0f })
        assertEquals(0, play(160) { (if (it % 32 < 16) 0.5f else -0.5f) to 0f })
        for (dir in listOf(1, -1)) {
            assertEquals(0, play(30) { 0f to 0f })
            assertEquals(3, play(140) {
                val a = dir * it * 2 * PI / 40
                0.36f * cos(a).toFloat() to 0.36f * sin(a).toFloat()
            })
            assertEquals(0, play(60) { 0f to 0f })
        }
        engine.stopTrick()
        repeat(90) { engine.tick(40, scene) }
        assertTrue(!engine.playingTrick)
    }

    @Test
    fun `all poses are whole and the idle face stays put`() {
        assertEquals(Drawn.COLS.map { it.first }.toSet(), Axis.tags.keys)
        val problems = mutableSetOf<String>()
        for (stage in Stage.entries) {
            val clips = Drawn.COLS + Axis.pastimes.filter { stage == Stage.ADULT }.map { it.id to it.ms }
            for ((col, ms) in clips) for (t in 0L until ms step 40L) {
                val c = Cv()
                Axis.draw(c, col, t, stage.ordinal, sin(t / 500f))
                if (col == "calm") for (side in -1..1 step 2) {
                    val x = 12 + side * (if (stage == Stage.BABY) 1 else 2)
                    assertTrue(c.get(x, 12) == 0f && c.get(x, 10) > 0f && c.get(x, 13) > 0f)
                }
                val frame = c.ints()
                assertTrue(frame.any { it > 0 })
                for (i in frame.indices) if (frame[i] > 0 && component(frame, i) < 4) {
                    problems += "$stage/$col at ${i % 25},${i / 25}"
                }
            }
        }
        assertTrue(problems.joinToString(), problems.isEmpty())
    }

    @Test
    fun `dizzy eyes are two, never one arch`() {
        for (stage in Stage.entries) for (t in 0L until Drawn.length("dizzy") step 40L) {
            val c = Cv()
            Axis.draw(c, "dizzy", t, stage.ordinal, 0f)
            val a = 2 * PI * t / Drawn.length("dizzy")
            val x = (12 + 1.7f * sin(2 * a).toFloat()).roundToInt()
            val y = (12 + 1.7f * cos(2 * a).toFloat()).roundToInt()
            for (dy in -1..1) assertTrue("$stage at $t: the eyes meet", c.get(x, y + dy) > 0f)
            for (side in -1..1 step 2) {
                val i = x + side * (if (stage == Stage.BABY) 1 else 2)
                assertEquals("$stage at $t: an eye is lit", 0f, c.get(i, y), 0f)
                assertEquals("$stage at $t: an eye is two LEDs", 1,
                    listOf(c.get(i, y - 1), c.get(i, y + 1), c.get(i + side, y)).count { it == 0f })
            }
        }
    }

    @Test
    fun `typing drives through the city and a pause after a sprint unfurls the finish banner`() {
        for (stage in Stage.entries) {
            val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
            val scene = Scene(SpeciesForms.of("axis", stage), Mood.CONTENT, typing = true)
            var sawArch = false
            for (t in 0L until 30600 step 40L) {
                val period = if (t < 22600) 240 else 120
                if (t < 26500 && t % period == 0L) engine.key()
                val frame = engine.tick(40, scene)
                fun led(x: Int, y: Int) = frame[y * 25 + x]
                assertTrue("$stage dark at $t", frame.any { it > 0 })
                // Two exhaust trails on the first key, then the motor settles.
                if (t == 240L || t == 440L) {
                    assertEquals(if (t == 240L) 2 else 0, (6..18).count { led(it, 20) > 0 })
                }
                if (t == 6000L) assertEquals(0, led(4, 4))
                if (t == 14000L) assertTrue(led(4, 4) > 0)
                if (t in 22000..26000 && (7..17).all { led(it, 2) > 1400 }) sawArch = true
                if (t == 29200L) {
                    for (x in 6..17) assertEquals((x / 2) % 2 == 0, led(x, 4) > 3000)
                }
                for (i in frame.indices) if (frame[i] > 0) {
                    assertTrue("$stage loose LED at $i, $t ms", component(frame, i) >= 4)
                }
            }
            assertTrue("$stage never reached the arches", sawArch)
        }
    }

    private fun component(frame: IntArray, start: Int): Int {
        val todo = ArrayDeque<Int>()
        todo.add(start)
        var size = 0
        while (todo.isNotEmpty()) {
            val i = todo.removeLast()
            if (frame[i] == 0) continue
            frame[i] = 0
            size++
            for (y in maxOf(0, i / 25 - 1)..minOf(24, i / 25 + 1))
                for (x in maxOf(0, i % 25 - 1)..minOf(24, i % 25 + 1))
                    if (frame[y * 25 + x] > 0) todo.add(y * 25 + x)
        }
        return size
    }
}
