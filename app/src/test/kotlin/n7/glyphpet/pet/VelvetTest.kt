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
    fun `the light has to travel between eyes and comes home on exit`() {
        val engine = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
        val scene = Scene(SpeciesForms.of("velvet", Stage.ADULT), Mood.CONTENT)
        engine.haptics = mutableListOf()
        engine.tick(40, scene)
        assertTrue(engine.trick("velvet", seed = 7L))
        fun play(lean: Float): Int {
            var hits = 0
            repeat(20) {
                val frame = engine.tick(40, scene.copy(tilt = lean))
                assertTrue(frame.any { it > 0 })
                hits += engine.haptics!!.count { it.kind == HapticKind.BALL_HIT }
                engine.haptics!!.clear()
            }
            return hits
        }
        assertEquals(0, play(0f))
        assertEquals(1, play(-0.5f))
        assertEquals(0, play(-0.5f))
        repeat(6) { assertEquals(1, play(if (it % 2 == 0) 0.5f else -0.5f)) }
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
