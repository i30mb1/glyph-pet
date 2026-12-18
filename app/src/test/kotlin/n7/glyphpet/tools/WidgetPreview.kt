package n7.glyphpet.tools

import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.SpeciesForms
import n7.glyphpet.widget.MatrixPixels
import n7.glyphpet.widget.WidgetPet
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * The pictures the launcher shows before a widget is placed, made from the engine's own frame of a happy cat. Runs only with
 * WIDGET_PREVIEW_OUT set (a folder, app/src/main/res/drawable-nodpi):
 * - widget_preview_matrix.png: the matrix alone, white on nothing, as the widget draws it: the layouts begin with it;
 * - widget_preview.png: the whole wide widget, for launchers that cannot show a layout. WIDGET_PREVIEW_FONT is the folder
 *   with geist.ttf and geist_mono.ttf (res/font of n7-glyph-ui).
 */
class WidgetPreview {
    @Test
    fun pictures() {
        val out = File(System.getenv("WIDGET_PREVIEW_OUT") ?: return assumeTrue(false)).apply { mkdirs() }
        val matrix = matrix(CELL)
        ImageIO.write(matrix, "png", File(out, "widget_preview_matrix.png"))
        ImageIO.write(wide(matrix), "png", File(out, "widget_preview.png"))
    }

    private fun matrix(cell: Int): BufferedImage {
        val px = MatrixPixels(cell)
        val a = px.draw(WidgetPet().still(Scene(SpeciesForms.all.first { it.id == "cat" }, Mood.CONTENT)))
        val img = BufferedImage(px.size, px.size, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until px.size) for (x in 0 until px.size) img.setRGB(x, y, (a[y * px.size + x].toInt() and 0xff shl 24) or 0xffffff)
        return img
    }

    /** The layout widget_pet.xml at 320x160 dp, two pixels a dp. */
    private fun wide(matrix: BufferedImage): BufferedImage {
        val img = BufferedImage(640, 320, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.scale(2.0, 2.0)
        g.color = Color.BLACK
        g.fill(RoundRectangle2D.Double(0.0, 0.0, 320.0, 160.0, 48.0, 48.0))
        g.composite = AlphaComposite.SrcOver
        g.drawImage(matrix, 12, 23, 114, 114, null)
        val fonts = File(System.getenv("WIDGET_PREVIEW_FONT") ?: error("WIDGET_PREVIEW_FONT: the folder with geist.ttf"))
        val sans = Font.createFont(Font.TRUETYPE_FONT, File(fonts, "geist.ttf"))
        val mono = Font.createFont(Font.TRUETYPE_FONT, File(fonts, "geist_mono.ttf"))
        val x = 138f
        g.color = Color.WHITE
        g.font = sans.deriveFont(Font.BOLD, 17f)
        g.drawString("Cat", x, 28f)
        g.color = Color(0xA3A3A3)
        g.font = sans.deriveFont(13f)
        g.drawString("Doing fine", x, 47f)
        for ((i, need) in listOf("FOOD" to 4, "JOY" to 5, "SLEEP" to 4).withIndex()) need(g, mono, x + i * 57f, 83f, need.first, need.second)
        for ((i, icon) in listOf(FEED, STROKE, SPARK).withIndex()) button(g, x + i * 44f, 108f, icon)
        g.dispose()
        return img
    }

    private fun need(g: Graphics2D, mono: Font, x: Float, y: Float, name: String, dots: Int) {
        g.color = Color(0x8C8C8C)
        g.font = mono.deriveFont(9f)
        g.drawString(name, x, y)
        for (i in 0 until 5) {
            g.color = if (i < dots) Color.WHITE else Color(0x262626)
            g.fill(Ellipse2D.Float(x + i * 9.6f, y + 8f, 6.4f, 6.4f))
        }
    }

    private fun button(g: Graphics2D, x: Float, y: Float, icon: List<String>) {
        g.color = Color(0x1C1C1C)
        g.fill(Ellipse2D.Float(x, y, 40f, 40f))
        g.color = Color.WHITE
        for ((row, line) in icon.withIndex()) for ((col, c) in line.withIndex()) {
            if (c == '#') g.fill(Ellipse2D.Float(x + 10f + (col + 0.58f) * 2f, y + 10f + (row + 0.58f) * 2f, 1.68f, 1.68f))
        }
    }

    private companion object {
        const val CELL = 12
        val FEED = listOf("...###...", "..#####..", ".#######.", ".#######.", "..#####..", "...###...", "....#....", "....#....", "...###...")
        val STROKE = listOf(".........", ".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#....")
        val SPARK = listOf("....#....", "....#....", "#..###..#", ".#######.", "..#####..", ".#######.", "#..###..#", "....#....", "....#....")
    }
}
