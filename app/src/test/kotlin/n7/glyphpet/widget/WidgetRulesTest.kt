package n7.glyphpet.widget

import n7.glyph.ui.matrix.GlyphMatrixSpec
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Scene
import n7.glyphpet.pet.SpeciesForms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRulesTest {
    private fun tap(mood: Mood, hasPet: Boolean = true, egg: Boolean = false, press: Press = Press.TAP) = PressRules.decide(press, hasPet, mood, egg)

    @Test
    fun `a tap does what is right now`() {
        assertEquals(Act.FEED, tap(Mood.HUNGRY))
        assertEquals(Act.PEEK, tap(Mood.SLEEPING))
        for (m in listOf(Mood.CONTENT, Mood.HAPPY, Mood.SAD, Mood.TIRED)) assertEquals("$m", Act.STROKE, tap(m))
        for (m in Mood.entries) for (pet in listOf(true, false)) assertEquals(Act.CRACK, tap(m, hasPet = pet, egg = true))
        assertEquals(Act.NOTHING, tap(Mood.CONTENT, hasPet = false))
    }

    @Test
    fun `a button does what it says, and nothing without a pet`() {
        assertEquals(Act.FEED, tap(Mood.CONTENT, press = Press.FEED))
        assertEquals(Act.STROKE, tap(Mood.HUNGRY, press = Press.STROKE))
        assertEquals(Act.SPARK, tap(Mood.HAPPY, press = Press.SPARK))
        assertEquals(Act.REFUSE, tap(Mood.HUNGRY, press = Press.SPARK))
        for (p in listOf(Press.FEED, Press.STROKE, Press.SPARK)) {
            assertEquals(Act.PEEK, tap(Mood.SLEEPING, press = p))
            assertEquals(Act.NOTHING, tap(Mood.CONTENT, egg = true, press = p))
            assertEquals(Act.NOTHING, tap(Mood.CONTENT, hasPet = false, press = p))
        }
    }

    @Test
    fun `what does not fit beside the matrix is left out whole`() {
        // A usual 4x2, then less and less height, then a narrow one, then a big font.
        fun room(w: Float, h: Float, name: Float, mood: Float) = WidgetRoom.of(w, h, name, mood).run { Triple(moodLines, needs, buttons) }
        assertEquals(Triple(2, true, 3), room(330f, 190f, 23f, 16f))
        assertEquals(Triple(1, true, 3), room(330f, 145f, 23f, 16f))
        assertEquals(Triple(1, false, 3), room(330f, 110f, 23f, 16f))
        assertEquals(Triple(2, true, 2), room(190f, 190f, 23f, 16f))
        assertEquals(Triple(0, false, 3), room(330f, 110f, 30f, 21f))
        for (w in 180..600 step 10) for (h in 110..400 step 5) for (font in listOf(1f, 1.3f, 1.75f)) {
            val name = 22f * font
            val mood = 16f * font
            val r = WidgetRoom.of(w.toFloat(), h.toFloat(), name, mood)
            val tall = name + r.moodLines * mood + (if (r.needs) WidgetRoom.NEEDS else 0f) + WidgetRoom.BUTTON + WidgetRoom.BUTTON_GAP
            assertTrue("${w}x$h at $font: $r is $tall tall", tall <= h - 2 * WidgetRoom.PAD)
            val wide = r.buttons * WidgetRoom.BUTTON + (r.buttons - 1) * WidgetRoom.BUTTON_GAP
            assertTrue("${w}x$h: $r is $wide wide", wide <= (w - 2 * WidgetRoom.PAD - WidgetRoom.GAP) * 3 / 5 + 0.01f)
        }
    }

    @Test
    fun `a narrow widget says it in a word, or not at all`() {
        val room = WidgetRoom(moodLines = 1, needs = true, buttons = 3, across = 100f)
        val width = { s: String -> s.length * 7f }
        assertEquals("Hungry", room.fitting(listOf("Hungry. Tap to feed it", "Hungry"), width))
        assertEquals("Hungry. Tap to feed it", room.copy(moodLines = 2).fitting(listOf("Hungry. Tap to feed it", "Hungry"), width))
        assertEquals("", room.copy(moodLines = 0).fitting(listOf("Hungry"), width))
    }

    @Test
    fun `the picture has exactly the dots of the matrix, unlit ones faint`() {
        val px = MatrixPixels()
        val half = px.size / GlyphMatrixSpec.SIZE / 2
        fun middle(out: ByteArray, x: Int, y: Int) = out[(y * 2 * half + half) * px.size + x * 2 * half + half].toInt() and 0xff
        val dark = px.draw(IntArray(625))
        val lit = px.draw(IntArray(625) { 4000 })
        for (y in 0 until 25) for (x in 0 until 25) {
            val led = GlyphMatrixSpec.isVisible(x, y)
            assertEquals("$x,$y", if (led) 25 else 0, middle(dark, x, y))
            assertEquals("$x,$y", if (led) 255 else 0, middle(lit, x, y))
        }
    }

    @Test
    fun `a frame is drawn the same whatever the width of a row`() {
        val frame = PetFrame
        val px = MatrixPixels()
        val tight = px.draw(frame)
        val wide = px.draw(frame, ByteArray((px.size + 2) * px.size), px.size + 2)
        for (y in 0 until px.size) for (x in 0 until px.size) assertEquals(tight[y * px.size + x], wide[y * (px.size + 2) + x])
    }

    private val PetFrame get() = WidgetPet().tick(Scene(SpeciesForms.all.first(), Mood.CONTENT))
}
