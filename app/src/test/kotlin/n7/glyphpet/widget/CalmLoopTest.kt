package n7.glyphpet.widget

import n7.glyphpet.pet.EggStage
import n7.glyphpet.pet.EggView
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.PetEngine
import n7.glyphpet.pet.Rarity
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.SpeciesForms
import n7.glyphpet.pet.Stage
import n7.glyphpet.pet.drawn.Drawn
import n7.glyphpet.pet.drawn.DrawnWorld
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The home-screen widget's calm loop, for every form in every mood and every egg: the launcher plays it with no help. */
class CalmLoopTest {

    /** Everything wrong with the loop of [scene], in words. */
    private fun faults(name: String, scene: Scene): List<String> {
        val loop = CalmRecorder.record(scene)
        val out = mutableListOf<String>()
        if (loop.durationMs !in CalmLoop.MIN_MS..CalmLoop.MAX_MS) out += "$name: ${loop.durationMs} ms"
        if (loop.frames.isEmpty() || loop.frames.size > CalmLoop.MAX_FRAMES) out += "$name: ${loop.frames.size} pictures"
        // The baby sonar, worn out, goes dark between two pings: one such picture is its own.
        if (loop.frames.count { f -> f.none { it > 0 } } > 1) out += "$name: dark pictures"
        if (loop.frames.map { it.asList() }.toSet().size != loop.frames.size) out += "$name: the same picture twice"
        if (loop.order.toSet() != loop.frames.indices.toSet()) out += "$name: pictures nobody sees"
        val levels = loop.frames.map(::LevelFrame)
        val inner = loop.order.toList().zipWithNext { a, b -> levels[a].apart(levels[b]) }
        val seam = levels[loop.order.last()].apart(levels[loop.order.first()])
        if (seam > inner.max() + 0.001f) out += "$name: jumps by $seam at the end, at most ${inner.max()} inside"
        return out
    }

    private fun check(mood: Mood) {
        val bad = SpeciesForms.all.flatMap { faults("${it.id} $mood", Scene(it, mood)) }
        assertEquals("${bad.size} loops are wrong:\n" + bad.take(20).joinToString("\n"), 0, bad.size)
    }

    @Test fun `every form lives a calm loop`() = check(Mood.CONTENT)
    @Test fun `every happy form has its loop`() = check(Mood.HAPPY)
    @Test fun `every hungry form has its loop`() = check(Mood.HUNGRY)
    @Test fun `every sad form has its loop`() = check(Mood.SAD)
    @Test fun `every tired form has its loop`() = check(Mood.TIRED)
    @Test fun `every sleeper has its loop`() = check(Mood.SLEEPING)

    @Test
    fun `every egg has its loop`() {
        val bad = EggStage.entries.flatMap { stage ->
            Rarity.entries.flatMap { r -> listOf(false, true).flatMap { gold -> faults("$stage $r $gold", Scene(null, Mood.CONTENT, egg = EggView(stage, gold, r))) } }
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    @Test
    fun `a calm loop has stillness, a habit and its whole length`() {
        val fox = SpeciesForms.all.first { it.id == "fox" }
        val loop = CalmRecorder.record(Scene(fox, Mood.CONTENT))
        val still = loop.order.toList().zipWithNext().count { (a, b) -> a == b }
        assertTrue("stands still in $still of ${loop.order.size} steps", still * 2 > loop.order.size)
        assertTrue("only ${loop.frames.size} pictures", loop.frames.size >= 5)
    }

    @Test
    fun `with the battery saver on the one picture still says how the pet is`() {
        val bad = mutableListOf<String>()
        for (s in SpeciesForms.all.filter { it.stage == Stage.TEEN }) {
            fun still(mood: Mood) = CalmRecorder.record(Scene(s, mood)).let { it.frames[it.typical] }
            val calm = still(Mood.CONTENT)
            if (LevelFrame(calm).light < 3f) bad += "${s.id}: dark"
            for (mood in listOf(Mood.SLEEPING, Mood.HUNGRY, Mood.SAD)) {
                val other = still(mood)
                if (LevelFrame(other).light < 3f) bad += "${s.id} $mood: dark"
                // The least of all: a drop of hunger over the pebble, the mouth of the black cat.
                if (LevelFrame(other).apart(LevelFrame(calm)) < 0.5f) bad += "${s.id} $mood looks calm"
            }
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    @Test
    fun `starting near a picture only turns the loop round`() {
        val loop = CalmRecorder.record(Scene(SpeciesForms.all.first { it.id == "phoenix" }, Mood.CONTENT))
        val turned = loop.startingNear(loop.frames[7])
        assertEquals(7, turned.order.first())
        assertEquals(loop.order.size, turned.order.size)
        val at = loop.order.indexOf(7)
        assertArrayEquals(IntArray(loop.order.size) { loop.order[(at + it) % loop.order.size] }, turned.order)
    }

    @Test
    fun `a pet on the matrix is not shaken by the one on the home screen`() {
        for (kind in listOf("blackhole", "astronaut", "glitch")) {
            val form = SpeciesForms.of(kind, Stage.TEEN)
            fun run(home: WidgetPet?): List<List<Int>> {
                val toy = PetEngine(Random(1), autoHabits = false, autoSignatures = false)
                return (0 until 60).map { i ->
                    home?.tick(Scene(form, Mood.CONTENT))
                    toy.tick(80, Scene(form, Mood.CONTENT, tilt = if (i / 12 % 2 == 0) 0.3f else -0.3f)).toList()
                }
            }
            assertEquals(kind, run(null), run(WidgetPet().also { p -> repeat(40) { p.tick(Scene(form, Mood.CONTENT)) } }))
        }
    }

    @Test
    fun `the pet on the matrix keeps its own world`() {
        val mine = DrawnWorld.Kept()
        val before = DrawnWorld.swap(mine)
        try {
            DrawnWorld.sandTop = 0.9f
            Drawn.cameFrom["hourglass"] = "hungry"
            CalmRecorder.record(Scene(SpeciesForms.all.first { it.kind == "hourglass" }, Mood.CONTENT))
            assertEquals(0.9f, DrawnWorld.sandTop, 0f)
            assertEquals("hungry", Drawn.cameFrom["hourglass"])
        } finally {
            Drawn.cameFrom.remove("hourglass")
            DrawnWorld.swap(before)
        }
    }
}
