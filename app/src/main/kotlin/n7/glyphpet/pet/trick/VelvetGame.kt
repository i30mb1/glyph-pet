package n7.glyphpet.pet.trick

import n7.glyphpet.pet.SignatureInput
import n7.glyphpet.pet.drawn.Cv
import n7.glyphpet.pet.drawn.Velvet
import kotlin.math.hypot

/** Tilt the light into the pulsing eyespot. Each hit winks and passes the light to the other wing. */
internal class VelvetGame : DrawnGame() {
    private val picture = Cv()
    private var target = -1
    private var wink = 0L

    override fun begin(input: SignatureInput) {
        target = if (seed % 2 == 0) 1 else -1
        wink = 0
    }

    override fun play(input: SignatureInput, t: Long, dt: Float, ms: Long, r: Float) {
        picture.v.fill(0f)
        if (t < 420 || r > 0.4f) {
            // Fold the real wings through the same intermediate poses in both directions.
            val p = if (r > 0f) (1 - r) * 0.35f else t / 2000f
            Velvet.mask(picture, stage(input), p, wink = false)
        } else {
            // Map the comfortable sideways lean directly to the eye centres. Fore/aft
            // motion is finer so a phone held at an angle is still easy to steer.
            x = MID + 7 * tilt.x * (1 - r)
            y = 11 + 4 * tilt.y * (1 - r)
            wink -= ms
            if (r == 0f && wink <= 0 && hypot(x - (MID + 7 * target), y - 11) < 2.3f) {
                win(input)
                target = -target
                wink = 340
            }
            Velvet.lantern(picture, t, target, x, y, wink > 0, party > 0)
        }
        for (i in picture.v.indices) if (picture.v[i] > 0) canvas.max(i % 25, i / 25, picture.v[i] * 4000)
    }
}
