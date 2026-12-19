package n7.glyphpet.widget

import n7.glyph.ui.matrix.GlyphMatrixSpec
import n7.glyphpet.pet.PetEngine
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * A matrix frame as the widget's picture: 25x25 round dots on the disc, unlit ones faint. One byte a pixel, only how bright
 * it is (the widget tints it white): a quarter of what a colour picture weighs. No Android in here, so tests can look at it.
 */
class MatrixPixels(private val cell: Int = CELL) {
    val size = cell * GlyphMatrixSpec.SIZE

    /** One dot with a soft edge, 0..1 a pixel: drawn once and stamped. */
    private val dot = FloatArray(cell * cell) { i ->
        var n = 0
        for (a in 0 until 8) for (b in 0 until 8) {
            if (hypot(i % cell + (a + 0.5) / 8 - cell / 2.0, i / cell + (b + 0.5) / 8 - cell / 2.0) <= cell * 0.42) n++
        }
        n / 64f
    }

    /** Draws [frame] into [out], rows [rowBytes] apart. */
    fun draw(frame: IntArray, out: ByteArray = ByteArray(size * size), rowBytes: Int = size): ByteArray {
        for (y in 0 until GlyphMatrixSpec.SIZE) for (x in GlyphMatrixSpec.rowRange(y)) {
            val a = UNLIT + (1f - UNLIT) * level(frame[y * GlyphMatrixSpec.SIZE + x])
            for (i in dot.indices) out[(y * cell + i / cell) * rowBytes + x * cell + i % cell] = (a * dot[i] * 255).toInt().toByte()
        }
        return out
    }

    companion object {
        /** Pixels a dot, as in Glyph Karaoke's widget. */
        const val CELL = 6

        /** An unlit dot stays faintly visible. */
        const val UNLIT = 0.10f

        /** Frame brightness as the eye sees it, 0..1, the same as on the app's screen ([PetEngine.toCells]). */
        fun level(v: Int): Float = if (v <= 0) 0f else sqrt(v / PetEngine.BRIGHT.toFloat()).coerceIn(0.14f, 1f)
    }
}
