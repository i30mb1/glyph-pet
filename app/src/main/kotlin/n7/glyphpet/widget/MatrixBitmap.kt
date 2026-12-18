package n7.glyphpet.widget

import android.graphics.Bitmap
import java.nio.ByteBuffer

/** [MatrixPixels] as bitmaps, one byte a pixel. */
class MatrixBitmap {
    private val pixels = MatrixPixels()
    private val one by lazy { blank() }
    private val bytes by lazy { ByteArray(one.rowBytes * pixels.size) }

    private fun blank() = Bitmap.createBitmap(pixels.size, pixels.size, Bitmap.Config.ALPHA_8)

    /** The frame in one bitmap, drawn over again for every frame: for the live pictures, sent one by one. */
    fun live(frame: IntArray): Bitmap = one.also { it.copyPixelsFromBuffer(ByteBuffer.wrap(pixels.draw(frame, bytes, it.rowBytes))) }

    /**
     * The frame in a bitmap of its own, already in shared memory: the launcher is handed it, not a copy, and sending a whole
     * loop of them takes no room in the message itself.
     */
    fun kept(frame: IntArray): Bitmap {
        val b = blank()
        b.copyPixelsFromBuffer(ByteBuffer.wrap(pixels.draw(frame, ByteArray(b.rowBytes * pixels.size), b.rowBytes)))
        return b.asShared()
    }
}
