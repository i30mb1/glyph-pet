package n7.glyphpet.widget

import n7.glyphpet.pet.EggStage
import n7.glyphpet.pet.EggView
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.PetEngine
import n7.glyphpet.pet.Rarity
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.SpeciesForms
import n7.glyphpet.pet.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a press on a widget plays, for every form: it moves, and it is over in the time a broadcast has. */
class ReactionTest {

    /** How long [what] plays until the pet is calm again, and how many pictures it made; null when it is not over in time. */
    private fun play(scene: Scene, what: (PetEngine) -> Unit): Pair<Long, Int>? {
        val pet = WidgetPet()
        repeat(WidgetDriver.WARM_UP) { pet.tick(scene) }
        what(pet.engine)
        val pictures = HashSet<List<Int>>()
        var ms = 0L
        var calm = 0
        while (ms < WidgetDriver.REACTION_MS) {
            pictures += pet.tick(scene).asList()
            ms += WidgetPet.TICK_MS
            calm = if (pet.engine.settled) calm + 1 else 0
            if (calm > 1 && ms >= WidgetDriver.SHORTEST_MS) return ms to pictures.size
        }
        return null
    }

    private fun check(vararg moods: Mood, what: (PetEngine) -> Unit) {
        val bad = moods.flatMap { mood ->
            SpeciesForms.all.mapNotNull { s ->
                val done = play(Scene(s, mood), what)
                if (done == null) "${s.id} $mood is not over in time" else if (done.second < 2) "${s.id} $mood: ${done.second} pictures" else null
            }
        }
        assertEquals("${bad.size}:\n" + bad.take(30).joinToString("\n"), 0, bad.size)
    }

    @Test fun `a stroke`() = check(Mood.CONTENT, Mood.HUNGRY, Mood.SAD) { it.pet() }
    @Test fun `a meal`() = check(Mood.CONTENT, Mood.HUNGRY) { it.feed(true) }
    @Test fun `a refusal`() = check(Mood.CONTENT, Mood.TIRED) { it.feed(false) }
    @Test fun `a signature`() = check(Mood.CONTENT, Mood.HAPPY) { it.signatureNow(1L) }
    @Test fun `a sleeper peeks`() = check(Mood.SLEEPING) { it.pet() }
    @Test fun `a notice`() = check(Mood.CONTENT) { it.notice() }
    @Test fun `a tap toward growing`() = check(Mood.CONTENT, Mood.HUNGRY) { it.surge() }

    @Test
    fun `every pet grows up in time`() {
        val late = SpeciesForms.all.filter { it.stage != Stage.BABY }.mapNotNull { s ->
            val done = play(Scene(s, Mood.CONTENT)) { it.evolveInto(s) }
            if (done == null || done.first < 1500) "${s.id} $done" else null
        }
        assertEquals(late.joinToString(), 0, late.size)
    }

    @Test
    fun `a crack and a hatch`() {
        val crack = play(Scene(null, Mood.CONTENT, egg = EggView(EggStage.CRACKED, false, Rarity.COMMON))) { it.crack() }
        assertTrue("$crack", crack != null && crack.first < 1500 && crack.second > 2)
        for (hero in SpeciesForms.all.distinctBy { it.kind }) {
            val baby = SpeciesForms.of(hero.kind, Stage.BABY)
            val hatch = play(Scene(baby, Mood.CONTENT)) { it.hatchOf(hero, golden = true, shiny = true) }
            assertTrue("${hero.kind} $hatch", hatch != null && hatch.first > 2000)
        }
    }
}
