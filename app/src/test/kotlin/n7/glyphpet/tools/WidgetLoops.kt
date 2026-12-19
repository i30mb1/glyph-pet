package n7.glyphpet.tools

import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.SpeciesForms
import n7.glyphpet.widget.CalmRecorder
import n7.glyphpet.widget.LevelFrame
import n7.glyphpet.widget.MatrixPixels
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * The widget's calm loops, to look at and to count. Runs only with LOOPS_OUT set (a folder): `loops.txt` has the size and the
 * steps of every loop, and LOOPS_KINDS (form ids, comma separated) with LOOPS_MOOD draws those loops picture by picture.
 */
class WidgetLoops {
    @Test
    fun loops() {
        val out = File(System.getenv("LOOPS_OUT") ?: return assumeTrue(false))
        val text = StringBuilder("mood form steps x ms, pictures, KB, moving steps, seam / biggest step, making ms\n")
        val kinds = System.getenv("LOOPS_KINDS")?.split(',')
        if (kinds != null) draw(out, kinds, Mood.valueOf(System.getenv("LOOPS_MOOD") ?: "CONTENT"))
        else for (mood in Mood.entries) {
            val moving = mutableListOf<Double>()
            val kb = mutableListOf<Int>()
            for (s in SpeciesForms.all) {
                val t = System.nanoTime()
                val l = CalmRecorder.record(Scene(s, mood))
                val ms = (System.nanoTime() - t) / 1e6
                val lv = l.frames.map(::LevelFrame)
                val inner = l.order.toList().zipWithNext { a, b -> lv[a].apart(lv[b]) }
                moving += inner.count { it > 0 }.toDouble() / inner.size
                kb += l.frames.size * MatrixPixels().size * MatrixPixels().size / 1024
                text.append("$mood ${s.id} ${l.order.size} x ${l.stepMs}, ${l.frames.size}, ${kb.last()}, %.2f, %.1f / %.1f, %.0f\n".format(moving.last(), lv[l.order.last()].apart(lv[l.order.first()]), inner.max(), ms))
            }
            text.append("== $mood: moving steps %.2f on average, KB %d on average, %d at most\n".format(moving.average(), kb.average().toInt(), kb.max()))
        }
        if (kinds == null) File(out, "loops.txt").writeText(text.toString())
    }

    private fun draw(out: File, ids: List<String>, mood: Mood) {
        val px = MatrixPixels(4)
        for (id in ids) {
            val l = CalmRecorder.record(Scene(SpeciesForms.all.first { it.id == id }, mood))
            val across = 13
            val img = BufferedImage(across * (px.size + 6), ((l.order.size + across - 1) / across) * (px.size + 6), BufferedImage.TYPE_INT_RGB)
            l.order.forEachIndexed { i, k ->
                val a = px.draw(l.frames[k])
                for (y in 0 until px.size) for (x in 0 until px.size) {
                    val v = a[y * px.size + x].toInt() and 0xff
                    img.setRGB(i % across * (px.size + 6) + x, i / across * (px.size + 6) + y, Color(v, v, v).rgb)
                }
            }
            ImageIO.write(img, "png", File(out, "loop-$id-$mood.png"))
        }
    }
}
