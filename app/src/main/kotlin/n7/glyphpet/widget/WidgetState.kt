package n7.glyphpet.widget

import n7.glyphpet.pet.EggRules
import n7.glyphpet.pet.GrowthRules
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.NeedDots
import n7.glyphpet.pet.Nursery
import n7.glyphpet.pet.PetRules
import n7.glyphpet.pet.Scene

/** What a widget shows now: the scene on its matrix and the words beside it. Pure. */
class WidgetState(nursery: Nursery, missedCall: Boolean, ringing: Boolean = false) {
    private val asleep = PetRules.isAsleep(nursery.stats)
    val mood: Mood = PetRules.mood(nursery.stats, asleep)
    val hasPet = nursery.active != null
    val egg = nursery.eggOnMatrix != null

    /**
     * The same scene the toy makes, on a phone that stands still. Without the charger: nobody tells the widget when the cable
     * is pulled out, so it would go on charging for half an hour.
     */
    val scene = Scene(
        species = nursery.activeForm.takeIf { hasPet },
        mood = mood,
        alsoSad = PetRules.alsoSad(nursery.stats, asleep),
        egg = nursery.eggView,
        missedCall = missedCall,
        ready = nursery.ready,
        shiny = nursery.activeShiny,
        grown = nursery.grown,
        ringing = ringing,
    )

    /** The name of the pet, also while it is away for an egg; null before the first one. */
    val name: String? = nursery.active?.name
    val food = NeedDots.of(nursery.stats.satiety)
    val joy = NeedDots.of(nursery.stats.joy)
    val sleep = NeedDots.of(nursery.stats.energy)
    val pressesLeft = nursery.eggOnMatrix?.let { EggRules.PRESSES_TO_HATCH - nursery.pressesOf(it.id) } ?: 0

    /** The pet may grow: a tap on it is a shake toward that, and this many are left. */
    val ready = nursery.ready && hasPet && !egg
    val tapsToGrow = GrowthRules.EVOLVE_SHAKES - (nursery.activeGrowth?.evolvePresses ?: 0)

    /** The same for the same calm loop. */
    val picture: String = listOf(scene.species?.id, mood, scene.alsoSad, scene.egg, missedCall, scene.ready, scene.shiny).joinToString("/")

    /** The same for the same words, needs and buttons. */
    val words: String = listOf(name, mood, egg, pressesLeft, food, joy, sleep, if (ready) tapsToGrow else 0).joinToString("/")

    fun act(press: Press): Act = PressRules.decide(press, hasPet, mood, egg, ready)
}
