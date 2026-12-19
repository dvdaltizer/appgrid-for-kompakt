package app.kompakt.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.Icons
import app.kompakt.apps.model.LineIcons
import app.kompakt.apps.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Line icons: the library as it comes from Ink Icons, which picture an app gets by itself, and what a choice keeps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31])
class LineIconsTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun app(label: String, pkg: String) = AppItem("$pkg/Main", pkg, "Main", label, 0)
    private val all get() = LineIcons.groups(context).flatMap { it.second }

    @Test fun theLibraryIsInkIconsWithoutMuditasOwn() {
        val groups = LineIcons.groups(context).map { it.first }
        assertFalse("Mudita" in groups)
        assertEquals(LineIcons.LOGOS, groups.last())
        assertEquals(13, groups.size)
        // Ink Icons' 320 drawings without Mudita's 15, its 11 logos drawn as whole tiles, and App Grid's 27 more.
        assertEquals(358, all.size)
        assertEquals(all.size, all.toSet().size)
        for (id in listOf(LineIcons.OWN, LineIcons.LETTER, LineIcons.DATE)) assertFalse(id, id in all)
    }

    /** Each drawing has ink in the middle of its tile, and nothing past the tile's rounded corners. */
    @Test fun everyDrawingDrawsInsideItsTile() {
        val px = 64
        for (id in all + LineIcons.LETTER) {
            val b = LineIcons.draw(context, id, "Amazon", px)
            var inside = 0
            for (y in px / 4 until px * 3 / 4) for (x in px / 4 until px * 3 / 4) if (dark(b.getPixel(x, y))) inside++
            assertTrue("$id has no drawing", inside > 8)
            assertEquals("$id past its corner", 0, Color.alpha(b.getPixel(0, 0)))
            assertTrue("$id has no outline", LineIcons.look(b).outline)
        }
    }

    @Test fun appsGetTheDrawingMadeForThem() {
        // A logo drawn for the app, by its package, before a drawing for its kind.
        assertEquals("claude", LineIcons.matches(context, app("Claude", "com.anthropic.claude")).first())
        assertEquals("l_whatsapp", LineIcons.matches(context, app("WhatsApp", "com.whatsapp")).first())
        // By words in its name where the package isn't known: the drawing named as the app is, then the best word.
        fun first(label: String) = LineIcons.matches(context, app(label, "org.example.${label.lowercase().replace(" ", "")}")).firstOrNull()
        assertEquals("bank", first("My Bank"))
        assertEquals("keyboard", first("Keyboard"))
        assertEquals("film", first("Film"))
        assertEquals("camera", first("Film Camera"))
        assertEquals("weather", first("Weather"))
        assertEquals("rain", first("Rain Radar"))
        assertEquals("footsteps", first("Steps"))
        // Short keywords inside longer words don't count: Camera gets the camera, not a person ("me"), and Calculator
        // the calculator, not Tor's logo ("tor").
        assertEquals("camera", first("Camera"))
        assertEquals("calculator", first("Calculator"))
        assertNull(first("Meditation"))
        assertTrue(LineIcons.matches(context, app("Qwzx", "org.example.qwzx")).isEmpty())
    }

    /** App Grid's additions: top apps by their package, a logo of its own before a drawing for its kind. */
    @Test fun topAppsGetTheirDrawings() {
        fun first(pkg: String) = LineIcons.matches(context, app("Some app", pkg)).firstOrNull()
        assertEquals("taco", first("com.tacobell.ordering"))
        assertEquals("drumstick", first("com.chickfila.cfaflagship"))
        assertEquals("bed", first("com.marriott.mrt"))
        assertEquals("tv", first("com.hulu.plus"))
        assertEquals("calculator", first("org.fossify.calculator"))
        assertEquals("l_disney", first("com.disney.wdw.android"))
        // Apps Ink Icons gave a drawing for their kind now get their own logo.
        assertEquals("l_coinbase", first("com.coinbase.android"))
        assertEquals("l_headspace", first("com.headspace.android"))
        // the author's own: Grok Bot, YT Studio and B&H get their logos (Grok Bot's ball with two eyes, not Grok's mark).
        assertEquals("l_grokbot", first("ai.x.grok.bot"))
        assertEquals("l_ytstudio", first("com.google.android.apps.youtube.creator"))
        assertEquals("l_bh", first("com.bhphoto"))
        // And Ink Icons' matches stay as they were.
        assertEquals("l_whatsapp", first("com.whatsapp"))
        assertEquals("plane", first("com.delta.mobile.android"))
        // Every app in the additions has a drawing that exists.
        val lines = context.assets.open("lines-more.txt").bufferedReader().readLines()
        for (line in lines.filter { it.startsWith("also ") }) assertTrue(line, line.removePrefix("also ").substringBefore("|").trim() in all)
    }

    @Test fun lineDrawingsKeepTheirOwnIconColourOnesDont() {
        val px = 72
        // Already like Mudita's: a line drawing in the tile's outline, today's date, App Grid's own icon.
        assertTrue(LineIcons.look(LineIcons.draw(context, "mail", "Mail", px)).fits)
        assertTrue(LineIcons.look(Icons.date(px, 30)).fits)
        val own = AppItem("${context.packageName}/x", context.packageName, "${context.packageName}.MainActivity", "App Grid", 0)
        assertTrue(LineIcons.look(Icons.draw(context, own, px)).fits)
        assertEquals(LineIcons.OWN, LineIcons.automatic(context, app("Mail", "org.example.mail"), LineIcons.draw(context, "mail", "Mail", px)))
        // Colour: a drawing made for it, else its first letter.
        val red = square(px, Color.rgb(220, 40, 40), Color.WHITE)
        assertTrue(LineIcons.look(red).colour)
        assertEquals("l_whatsapp", LineIcons.automatic(context, app("WhatsApp", "com.whatsapp"), red))
        assertEquals(LineIcons.LETTER, LineIcons.automatic(context, app("Qwzx", "org.example.qwzx"), red))
        // A black block isn't lines: its letter, not itself.
        val black = square(px, Color.BLACK, Color.BLACK)
        assertFalse(LineIcons.look(black).fits)
        assertEquals(LineIcons.LETTER, LineIcons.automatic(context, app("Qwzx", "org.example.qwzx"), black))
        // Black and white lines with no outline, and nothing made for it: its own icon.
        val plain = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            Canvas(this).drawCircle(px / 2f, px / 2f, px / 4f, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f })
        }
        assertEquals(LineIcons.OWN, LineIcons.automatic(context, app("Qwzx", "org.example.qwzx"), plain))
        // No icon at all: its letter.
        assertEquals(LineIcons.LETTER, LineIcons.automatic(context, app("Qwzx", "org.example.qwzx"), null))
    }

    @Test fun aChoiceIsKeptAndTodaysDateGoesWithIt() {
        val cal = app("Datebook", "org.example.datebook")
        val mail = app("Mail", "org.example.mail")
        val apps = listOf(cal, mail)
        val s = Settings(context)
        assertFalse(s.lineIcons)
        assertTrue(s.showsDate(cal))
        // Another picture for a calendar turns its date off.
        s.chooseIcon(cal, "clock", apps)
        assertFalse(s.showsDate(cal))
        s.chooseIcon(mail, LineIcons.LETTER, apps)
        s.showLineIcons(true)
        val again = Settings(context)
        assertTrue(again.lineIcons)
        assertEquals(mapOf(cal.key to "clock", mail.key to LineIcons.LETTER), again.icons)
        // Today's date again: kept as the date, not as a picture.
        again.chooseIcon(cal, LineIcons.DATE, apps)
        assertTrue(again.showsDate(cal))
        assertNull(Settings(context).icons[cal.key])
    }

    private fun dark(c: Int) = Color.alpha(c) > 128 && Color.red(c) < 128

    /** A tile-sized square of [fill] with a [line] round it. */
    private fun square(px: Int, fill: Int, line: Int) = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).apply {
        eraseColor(fill)
        Canvas(this).drawRect(2f, 2f, px - 2f, px - 2f, Paint().apply { color = line; style = Paint.Style.STROKE; strokeWidth = 4f })
    }
}
