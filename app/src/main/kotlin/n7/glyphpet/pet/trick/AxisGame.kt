package n7.glyphpet.pet.trick

import n7.glyphpet.pet.SignatureInput
import n7.glyphpet.pet.drawn.Axis
import n7.glyphpet.pet.drawn.Cv
import n7.glyphpet.pet.drawn.TAU
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sign

/** Wind a top with the direction of the lean. Its flywheel coasts, but only the hand earns turns. */
internal class AxisGame : DrawnGame() {
    private val picture = Cv()
    private var previous = Float.NaN
    private var swept = 0f
    private var speed = 0f
    private var phase = 0f
    private var flash = 0L

    override fun begin(input: SignatureInput) {
        previous = Float.NaN
        swept = 0f
        speed = 0f
        phase = 0f
        flash = 0
    }

    override fun play(input: SignatureInput, t: Long, dt: Float, ms: Long, r: Float) {
        val x = tilt.x
        val y = tilt.y
        val seconds = ms / 1000f
        speed *= exp(-1.25f * seconds)
        flash = (flash - ms).coerceAtLeast(0)
        if (r > 0f || x * x + y * y < 0.08f) {
            // Passing straight through the centre must never count as a half-turn.
            previous = Float.NaN
            swept = 0f
        } else {
            val direction = atan2(y, x)
            // Shortest signed arc, including crossings of the -pi/pi seam.
            var delta = if (previous.isNaN()) 0f else direction - previous
            if (delta > TAU / 2) delta -= TAU
            if (delta < -TAU / 2) delta += TAU
            previous = direction
            if (abs(delta) > TAU / 4) {
                swept = 0f
            } else {
                swept += delta
                speed = (speed + 2.4f * delta).coerceIn(-12f, 12f)
                if (abs(swept) >= TAU) {
                    swept -= sign(swept) * TAU
                    flash = 420
                    win(input)
                }
            }
        }
        phase = (phase + speed * seconds) % (2 * TAU)
        picture.v.fill(0f)
        val hand = if (previous.isNaN()) (t % 2200) * TAU / 2200 else previous
        Axis.top(picture, stage(input), phase, speed, hand, flash / 420f, party > 0, minOf(t / 450f, 1 - r))
        for (i in picture.v.indices) if (picture.v[i] > 0) canvas.max(i % 25, i / 25, picture.v[i] * 4000)
    }
}
