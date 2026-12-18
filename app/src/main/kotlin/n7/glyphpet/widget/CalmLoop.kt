package n7.glyphpet.widget

import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Scene
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A few seconds of the pet's calm life, drawn ahead: the launcher turns the pictures over by itself, again and again, and our
 * process sleeps. [frames] are the pictures, each once; [order] is which one shows at each step of [stepMs].
 */
class CalmLoop(val frames: List<IntArray>, val order: IntArray, val stepMs: Int) {
    val durationMs: Int get() = order.size * stepMs

    /** The same loop started from the picture closest to [last], the one on the widget now: the change does not jump. */
    fun startingNear(last: IntArray?): CalmLoop {
        if (last == null) return this
        val from = LevelFrame(last)
        val near = frames.map { LevelFrame(it).apart(from) }
        val at = order.indices.minBy { near[order[it]] }
        return CalmLoop(frames, IntArray(order.size) { order[(at + it) % order.size] }, stepMs)
    }

    /**
     * The one of [frames] that stands for them all when nothing may move: the closest to every moment of the loop, out of the
     * lighter half of them (a hero of light goes nearly dark between two of its beats).
     */
    val typical: Int by lazy {
        val levels = frames.map(::LevelFrame)
        levels.indices.sortedByDescending { levels[it].light }.take((levels.size + 1) / 2)
            .minBy { i -> order.sumOf { levels[it].apart(levels[i]).toDouble() } }
    }

    companion object {
        /** How long a loop may be, and how long it likes to be. */
        const val MIN_MS = 8_000
        const val MAX_MS = 15_000
        const val LIKED_MS = 12_000

        /** The most different pictures in one loop: each is about 23 KB, so all of them stay well under 2 MB. */
        const val MAX_FRAMES = 63
    }
}

/**
 * How long each picture of the calm loop stands. Every step costs the launcher a small layout and a repaint, whether the
 * picture changes or not, so the steps are as slow as the life allows. Measured over all 216 forms in all moods:
 *
 * - awake, 240 ms: a blink, a step of the walk (300 ms) and the poses of a habit (130-200 ms each) still show, and the moves
 *   between two pictures are about the same as at 160 ms, for a third fewer steps (4.2 a second, not 6.3);
 * - asleep, 400 ms: only the snow and the breath move, less than a dot a step.
 *
 * A pet with a sprite stands still in three steps of four. One flipper has one pace for all its children, so a standing
 * picture is turned over like any other. The other way RemoteViews offer, pages that come and go (an AdapterViewFlipper, a
 * moving page inside it), would rest there, but every page is inflated anew as it comes, and a blink or a step falls on most
 * pages anyway: it trades a few tiny steps for fewer heavy ones. So: one flipper, as slow as it can be.
 */
object CalmPace {
    const val AWAKE_MS = 240
    const val ASLEEP_MS = 400

    fun of(scene: Scene): Int = if (scene.egg == null && scene.mood == Mood.SLEEPING) ASLEEP_MS else AWAKE_MS
}

/**
 * Makes a [CalmLoop]: runs a pet of its own through [RECORD_MS] of calm ([tick], on the main thread, a few ticks at a time),
 * with one small habit in it, then finds the best place to cut ([cut], on any thread). A pet that has not come back to where
 * it stood yet lives on a little longer and is cut again.
 */
class CalmRecorder(private val scene: Scene, seed: Int = 0) {
    private val pet = WidgetPet(seed)
    private val stepMs = CalmPace.of(scene)
    private val perStep = (stepMs / WidgetPet.TICK_MS).toInt()
    private val ticks = ArrayList<IntArray>()
    private var done = -WARM_UP
    private var enough = (RECORD_MS / WidgetPet.TICK_MS).toInt()

    /** The ticks the habit took, or an empty range. */
    private var habit = IntRange.EMPTY

    /** One tick more; false once there is enough. */
    fun tick(): Boolean {
        if (done == HABIT_AT) pet.engine.trick()
        val frame = pet.tick(scene)
        if (done >= 0) {
            if (pet.engine.shown.habit) habit = (if (habit.isEmpty()) done else habit.first)..done
            ticks += frame
        }
        done++
        return done < enough
    }

    /**
     * Cuts the loop where the pet is back in the same picture as at its start, or in the closest one there is, so the start
     * follows the end like any next step. The habit is never cut in two. Null when there is no such place yet: more [tick]s.
     */
    fun cut(): CalmLoop? {
        val steps = steps()
        val n = steps.size
        val levels = steps.map(::LevelFrame)
        val moves = FloatArray(n) { if (it == 0) 0f else levels[it].apart(levels[it - 1]) }
        val min = ceil(CalmLoop.MIN_MS)
        val max = CalmLoop.MAX_MS / stepMs
        val whole = habit.first / perStep..habit.last / perStep + 1
        // Snow never falls twice the same: the sleeper's loop ends in a soft seam, and needs that much before its start.
        val soft = if (stepMs == CalmPace.ASLEEP_MS) SOFT_STEPS else 0
        var best = soft to min
        var bestCost = Float.MAX_VALUE
        for (from in soft until n - min) {
            if (!habit.isEmpty() && from > whole.first) break
            var biggest = 0f
            for (i in from + 1 until from + min - 1) biggest = maxOf(biggest, moves[i])
            for (length in min..minOf(max, n - 1 - from)) {
                biggest = maxOf(biggest, moves[from + length - 1])
                if (!habit.isEmpty() && from + length <= whole.last) continue
                // What would have come next, against what comes instead; then the jump itself, then a length it likes.
                var cost = levels[from + length].apart(levels[from])
                val jump = if (soft > 0) moves[from] else levels[from + length - 1].apart(levels[from])
                if (jump > biggest) cost += JUMP_COST + (jump - biggest)
                cost += abs(length * stepMs - CalmLoop.LIKED_MS) / 1000f * LENGTH_COST
                if (cost < bestCost) { bestCost = cost; best = from to length }
            }
        }
        if (bestCost >= JUMP_COST && done < MAX_TICKS) {
            enough = done + MORE_TICKS
            return null
        }
        val (from, length) = best
        return loop(steps.subList(from, from + length).mapIndexed { i, f ->
            val k = i - (length - soft) + 1
            if (k <= 0) f else blend(f, steps[from - soft - 1 + k], k / soft.toFloat())
        })
    }

    /** [a] going over into [b]: where they are the same (the sleeper itself) nothing changes, the snow thins into the other. */
    private fun blend(a: IntArray, b: IntArray, k: Float) = IntArray(a.size) { if (a[it] == b[it]) a[it] else (a[it] * (1 - k) + b[it] * k).toInt() }

    private fun ceil(ms: Int) = (ms + stepMs - 1) / stepMs

    /**
     * One picture a step: the last tick of it, or, when that one is the same as what shows already, the tick between that
     * differs most (a blink is shorter than a step and must not be lost). A change too small to see is no change.
     */
    private fun steps(): List<IntArray> {
        val out = ArrayList<IntArray>()
        var now: IntArray? = null
        for (part in ticks.chunked(perStep)) {
            if (part.size < perStep) break
            val was = now
            val next = when {
                was == null || differs(part.last(), was) -> part.last()
                else -> part.filter { differs(it, was) }.maxByOrNull { LevelFrame(it).apart(LevelFrame(was)) } ?: was
            }
            now = next
            out += next
        }
        return out
    }

    private fun differs(a: IntArray, b: IntArray): Boolean =
        a !== b && a.indices.any { abs(MatrixPixels.level(a[it]) - MatrixPixels.level(b[it])) > UNSEEN }

    private fun loop(steps: List<IntArray>): CalmLoop {
        val known = LinkedHashMap<List<Int>, Int>()
        val order = IntArray(steps.size) { i -> known.getOrPut(steps[i].asList()) { known.size } }
        return CalmLoop(known.keys.map { it.toIntArray() }, order, stepMs)
    }

    companion object {
        /** Recorded for the cut to choose from. */
        const val RECORD_MS = 19_200L

        /** Lived on when there was no good cut yet, and where the closest one is taken after all. */
        private const val MORE_TICKS = 60
        private const val MAX_TICKS = 600

        /** Steps the end of a sleeper's loop takes to become its start. */
        private const val SOFT_STEPS = 5

        /** Ticks lived before that: the weather gathers, the hero settles. */
        private const val WARM_UP = 60

        /** The habit is asked for at this tick, 5 s in: it is inside every loop, with quiet on both sides. */
        private const val HABIT_AT = 62

        /** A dot's change of brightness the eye does not see, 0..1. */
        private const val UNSEEN = 0.04f
        private const val JUMP_COST = 1_000f
        private const val LENGTH_COST = 0.3f

        /** The whole of it at once: for tests and tools. */
        fun record(scene: Scene, seed: Int = 0): CalmLoop {
            val r = CalmRecorder(scene, seed)
            while (true) {
                while (r.tick()) Unit
                r.cut()?.let { return it }
            }
        }
    }
}

/** A frame as brightness the eye sees, a byte a dot, to tell how far two pictures are [apart]. */
class LevelFrame(frame: IntArray) {
    private val v = ByteArray(frame.size) { (MatrixPixels.level(frame[it]) * 100).roundToInt().toByte() }

    /** All its light, in whole dots. */
    val light: Float get() = v.sumOf { it.toInt() } / 100f

    /** How far apart two pictures are: 1 is one dot going from dark to full. */
    fun apart(o: LevelFrame): Float {
        var sum = 0
        for (i in v.indices) sum += abs(v[i] - o.v[i])
        return sum / 100f
    }
}
