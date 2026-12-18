package n7.glyphpet.widget

import n7.glyphpet.pet.PetEngine
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.drawn.Drawn
import n7.glyphpet.pet.drawn.DrawnWorld
import kotlin.random.Random

/**
 * The pet of the home-screen widgets: an engine of its own, beside the one on the matrix and the one on the app's screen.
 * Nothing comes by itself in it (no habit, no signature): the widget asks for what it wants to show.
 *
 * The drawn heroes keep a little of their world in shared objects ([DrawnWorld], [Drawn.cameFrom]). This pet often runs
 * ahead of the clock, so it keeps its own copy and puts the shared one back after every frame. Main thread only, like
 * every engine.
 */
class WidgetPet(seed: Int = 0) {
    val engine = PetEngine(Random(seed), autoHabits = false, autoSignatures = false)
    private var world = DrawnWorld.Kept()
    private var cameFrom: String? = null

    /** One frame of the engine, [TICK_MS] on from the last one. */
    fun tick(scene: Scene): IntArray = inOwnWorld(scene) { engine.tick(TICK_MS, scene) }

    /** One picture that can stand for the pet with nothing moving. */
    fun still(scene: Scene): IntArray = inOwnWorld(scene) { engine.still(scene) }

    private inline fun inOwnWorld(scene: Scene, draw: () -> IntArray): IntArray {
        val kind = scene.species?.kind
        val shared = DrawnWorld.swap(world)
        val sharedFrom = kind?.let { swapFrom(it, cameFrom) }
        try {
            return draw()
        } finally {
            if (kind != null) cameFrom = swapFrom(kind, sharedFrom)
            world = DrawnWorld.swap(shared)
        }
    }

    private fun swapFrom(kind: String, next: String?): String? =
        if (next == null) Drawn.cameFrom.remove(kind) else Drawn.cameFrom.put(kind, next)

    companion object {
        /** The toy's own frame: every animation is drawn for it. */
        const val TICK_MS = 80L
    }
}
