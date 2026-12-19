package n7.glyphpet.pet.trick

import n7.glyphpet.pet.SignatureInput
import n7.glyphpet.pet.drawn.Cv
import n7.glyphpet.pet.drawn.Velvet
import kotlin.math.abs

/** Two paper lanterns play a phrase. Once the moth opens its wings, echo the phrase with left/right leans. */
internal class VelvetGame : DrawnGame() {
    private val picture = Cv()
    private var elapsed = 0L
    private var step = 0
    private var lastSide = 0
    private var response = 0L
    private var success = 0L
    private var error = 0L
    private val length get() = if (got < 3) 2 else 3

    override fun begin(input: SignatureInput) {
        elapsed = 0
        step = 0
        lastSide = 0
        response = 0
        success = 0
        error = 0
    }

    private fun note(i: Int): Int {
        // Teach alternating strokes before asking for repeated notes.
        if (got < 2) return if ((i + got) % 2 == 0) -1 else 1
        return if (TrickKit.hash01(seed + 11 * got + i) < 0.5f) -1 else 1
    }

    private fun replay() {
        elapsed = 0
        step = 0
        response = 0
    }

    override fun play(input: SignatureInput, t: Long, dt: Float, ms: Long, r: Float) {
        val showUntil = 360 + length * 600L
        elapsed += ms
        success -= ms
        error -= ms
        response -= ms
        val side = when {
            tilt.x < -0.5f -> -1
            tilt.x > 0.5f -> 1
            abs(tilt.x) < 0.22f -> 0
            else -> lastSide
        }
        if (r == 0f && elapsed >= showUntil) {
            if (side != 0 && side != lastSide) {
                if (side != note(step)) {
                    miss(input)
                    error = 340
                    replay()
                } else if (++step == length) {
                    win(input)
                    success = 340
                    replay()
                } else {
                    response = 320
                    elapsed = showUntil
                }
            } else if (elapsed > showUntil + 3800) replay()
        }
        lastSide = side
        val cue = elapsed - 360
        val lit = when {
            response > 0 -> note(step - 1)
            cue >= 0 && elapsed < showUntil && cue % 600 < 410 -> note((cue / 600).toInt())
            else -> 0
        }
        picture.v.fill(0f)
        if (t < 360 || r > 0.65f) {
            Velvet.mask(picture, stage(input), if (r > 0) (1 - r) * 0.4f else t / 2600f, false)
        } else {
            Velvet.lanterns(picture, stage(input), t, lit, elapsed >= showUntil, tilt.x * (1 - r), success > 0, error > 0)
        }
        for (i in picture.v.indices) if (picture.v[i] > 0) canvas.max(i % 25, i / 25, picture.v[i] * 4000)
    }
}
