package n7.glyphpet.pet

import n7.glyphpet.pet.drawn.Cv
import n7.glyphpet.pet.drawn.Drawn
import n7.glyphpet.pet.drawn.Velvet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.random.Random

class VelvetTest {
    @Test
    fun `lanterns require an ordered reply after the prompt and replay a mistake`() {
        val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
        val scene = Scene(SpeciesForms.of("velvet", Stage.ADULT), Mood.CONTENT)
        engine.haptics = mutableListOf()
        engine.tick(40, scene)
        assertTrue(engine.trick("velvet", seed = 7L))
        fun play(lean: Float, frames: Int): Int {
            var hits = 0
            repeat(frames) {
                val frame = engine.tick(40, scene.copy(tilt = lean))
                assertTrue(frame.any { it > 0 })
                hits += engine.haptics!!.count { it.kind == HapticKind.BALL_HIT }
                engine.haptics!!.clear()
            }
            return hits
        }
        assertEquals(0, play(-0.5f, 50)) // Held from the demonstration.
        assertEquals(0, play(0.5f, 10)) // Wrong first side.
        assertEquals(0, play(0f, 45))
        assertEquals(0, play(-0.5f, 12))
        assertEquals(1, play(0.5f, 12))
        assertEquals(0, play(0f, 45))
        assertEquals(0, play(0.5f, 12))
        assertEquals(1, play(-0.5f, 12))
        engine.stopTrick()
        repeat(90) { engine.tick(40, scene) }
        assertTrue(!engine.playingTrick)
    }

    @Test
    fun `all poses are whole and the idle face stays put`() {
        assertEquals(Drawn.COLS.map { it.first }.toSet(), Velvet.tags.keys)
        val problems = mutableSetOf<String>()
        for (stage in Stage.entries) {
            val clips = Drawn.COLS + Velvet.pastimes.filter { stage == Stage.ADULT }.map { it.id to it.ms }
            for ((col, ms) in clips) for (t in 0L until ms step 40L) {
                val c = Cv()
                Velvet.draw(c, col, t, stage.ordinal, sin(t / 500f))
                if (col == "calm") for (x in listOf(10, 14)) {
                    assertTrue(c.get(x, 10) == 0f && c.get(x, 8) > 0f && c.get(x, 11) > 0f)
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
    fun `both halves of the face have the same light when the wings do not`() {
        for (stage in Stage.entries) for (col in listOf("tilt", "dizzy")) for (t in 0L until Drawn.length(col) step 40L) {
            val c = Cv()
            Velvet.draw(c, col, t, stage.ordinal, sin(t / 760f))
            // The forehead and the cheeks, clear of the eyes.
            for (y in listOf(8, 11)) for (dx in 1..2) {
                assertEquals("$stage/$col at $t, row $y", c.get(12 - dx, y), c.get(12 + dx, y), 0.001f)
            }
        }
    }

    @Test
    fun `the shuttle travels on each key and the finished silk has a stem and leaves`() {
        for (stage in Stage.entries) {
            val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
            val scene = Scene(SpeciesForms.of("velvet", stage), Mood.CONTENT, typing = true)
            for (t in 0L until 30500 step 40L) {
                val period = if (t < 22600) 240 else 120
                if (t < 26500 && t % period == 0L) engine.key()
                val frame = engine.tick(40, scene)
                fun led(x: Int, y: Int) = frame[y * 25 + x]
                if (t == 480L || t == 720L) {
                    val x = if (t == 480L) 10 else 12
                    assertTrue(led(x - 1, 5) == 0 && led(x, 5) > 0 && led(x + 1, 5) == 0)
                }
                if (t == 4000L) assertEquals(0, led(9, 16))
                if (t == 18000L) assertTrue(led(9, 16) > 3000)
                if (t == 24000L) assertTrue(led(12, 20) > 0 && led(12, 23) > 0)
                for (i in frame.indices) if (frame[i] > 0) {
                    assertTrue("$stage loose LED at $i, $t ms", component(frame, i) >= 4)
                }
            }
        }
    }

    @Test
    fun `lanterns and spindle stay whole through their games and returns`() {
        for (kind in listOf("velvet", "axis")) for (stage in Stage.entries) {
            val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
            val scene = Scene(SpeciesForms.of(kind, stage), Mood.CONTENT)
            engine.tick(40, scene)
            assertTrue(engine.trick(kind, seed = 3L))
            for (t in 0L until 11200 step 40L) {
                if (t == 8400L) engine.stopTrick()
                val (dx, dy) = StatePreview.gameGesture(kind, t)!!
                val frame = engine.tick(40, scene.copy(tilt = dx, tiltY = dy))
                assertTrue(frame.any { it > 0 })
                for (i in frame.indices) if (frame[i] > 0) {
                    assertTrue("$kind $stage loose LED at $i, $t ms", component(frame, i) >= 4)
                }
            }
            assertTrue(!engine.playingTrick)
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
