package app.kompakt.apps

import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.BadgeBook
import app.kompakt.apps.model.Catalog
import app.kompakt.apps.ui.gridSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private fun app(label: String, pkg: String = "p." + label.lowercase()) = AppItem("$pkg/Main", pkg, "Main", label, 0)

    @Test fun movingPutsTheAppWhereTapped() {
        val shown = listOf("A", "B", "C", "D")
        // Forward: A to C's place, C moves back one.
        assertEquals(listOf("B", "C", "A", "D"), Catalog.moved(shown, emptyList(), "A", 2))
        // Back: D to B's place, B moves along one.
        assertEquals(listOf("A", "D", "B", "C"), Catalog.moved(shown, emptyList(), "D", 1))
        // To the end, and hidden apps kept after the shown ones.
        assertEquals(listOf("B", "C", "D", "A", "H"), Catalog.moved(shown, listOf("H"), "A", 3))
    }

    @Test fun newAppsComeAfterYourOwnOrder() {
        val apps = Catalog.alphabetical(listOf(app("Notes"), app("alarm"), app("Zebra"), app("Clock")))
        assertEquals(listOf("alarm", "Clock", "Notes", "Zebra"), apps.map { it.label })
        val own = listOf("p.zebra/Main", "p.notes/Main", "p.gone/Main")
        assertEquals(listOf("Zebra", "Notes", "alarm", "Clock"), Catalog.ordered(apps, own).map { it.label })
        assertEquals(apps, Catalog.ordered(apps, null))
    }

    @Test fun calendarsAreFound() {
        assertTrue(Catalog.isCalendar(app("Calendar", "com.mudita.calendar")))
        assertTrue(Catalog.isCalendar(app("Datebook", "app.kompakt.calendar")))
        assertTrue(Catalog.isCalendar(app("Google Calendar", "com.google.android.calendar")))
        assertTrue(Catalog.isCalendar(app("Etar", "ws.xsoh.etar.calendar")))
        assertTrue(!Catalog.isCalendar(app("Clock", "app.kompakt.clock")))
    }

    @Test fun theGridFillsThePageAndKeepsItsShape() {
        // The Kompakt's app window: 360 × 565 dp, less the bottom bar.
        val (w, h) = 360f to 565f - 64f - 6f
        val per = (3..6).map { gridSpec(w, h, it, names = true).perPage }
        // More across always means more on a page.
        assertEquals(per.sorted(), per)
        for (n in 3..6) for (names in listOf(true, false)) {
            val s = gridSpec(w, h, n, names)
            assertTrue("$n names=$names: ${s.rows} rows of ${s.rowHeight}", s.rows * s.rowHeight <= h + 0.01f && s.rowHeight >= s.tile)
            // At least 48 dp to touch, each way.
            assertTrue("$n names=$names", s.cellWidth >= 48f && s.rowHeight >= 48f)
        }
        // Without names more rows fit.
        assertTrue(gridSpec(w, h, 5, names = false).rows > gridSpec(w, h, 5, names = true).rows)
    }

    @Test fun namesSitUnderTheirTilesWithoutCostingARow() {
        // On the phone and on the emulator (a shorter window), at the phone's text size and at Largest.
        for (h in listOf(565f - 64f - 6f, 459f)) for (scale in listOf(1f, 1.15f, 1.3f)) for (n in 3..6) {
            val s = gridSpec(360f, h, n, names = true, fontScale = scale)
            val line = s.nameSize * scale * 1.22f
            // Never closer than the 4 dp the rows were counted with, and the tile, the name and the white between rows still fit the row.
            assertTrue("$n at $scale: ${s.nameGap}", s.nameGap >= 4f)
            assertTrue("$n at $scale: ${s.tile} + ${s.nameGap} + $line in ${s.rowHeight}", s.tile + s.nameGap + line <= s.rowHeight + 0.01f)
            // The same rows as with the name hard under the tile: no app changes its page or its place.
            assertEquals("$n at $scale", maxOf(1, kotlin.math.floor(h / (s.tile + 4f + line + when (n) { 3 -> 20f; 4 -> 16f; 5 -> 12f; else -> 10f })).toInt()), s.rows)
        }
        // Where the row has the room (four across on the phone), the name's capitals are a fifth of the tile under it, as
        // on Mudita's app screen. Three across comes a dp short of that rather than take from the white between rows.
        val four = gridSpec(360f, 495f, 4, names = true)
        assertEquals(four.tile * 0.22f, four.nameGap + four.nameSize * 0.27f, 0.05f)
        val three = gridSpec(360f, 495f, 3, names = true)
        assertEquals(three.tile * 0.22f, three.nameGap + three.nameSize * 0.27f, 1.5f)
        assertEquals(0f, gridSpec(360f, 495f, 6, names = false).nameGap, 0f)
    }

    @Test fun aNotificationCountsUntilItsAppOrTheUserTakesItOff() {
        val book = BadgeBook()
        book.posted("a1", "mail", counts = true)
        book.posted("a2", "mail", counts = true)
        book.posted("b1", "chat", counts = true)
        assertEquals(mapOf("mail" to 2, "chat" to 1), book.counts())
        // The same conversation again is still one.
        book.posted("b1", "chat", counts = true)
        assertEquals(1, book.counts()["chat"])
        // Read in the app, or swiped away: dealt with.
        book.removed("a1", taken = false)
        book.removed("b1", taken = false)
        assertEquals(mapOf("mail" to 1), book.counts())
        // A player's or a download's standing notice never counts, and one that turns into that kind stops counting.
        book.posted("p1", "player", counts = false)
        book.posted("a2", "mail", counts = false)
        assertEquals(emptyMap<String, Int>(), book.counts())
    }

    @Test fun whatTheInboxTakesCountsUntilTheAppIsOpenedFromTheGrid() {
        val book = BadgeBook()
        book.posted("a1", "mail", counts = true)
        book.removed("a1", taken = true)
        book.posted("b1", "chat", counts = true)
        book.removed("b1", taken = true)
        assertEquals(mapOf("mail" to 1, "chat" to 1), book.counts())
        // A second message in the same conversation, taken again: still one.
        book.posted("b1", "chat", counts = true)
        assertEquals(1, book.counts()["chat"])
        book.removed("b1", taken = true)
        assertEquals(1, book.counts()["chat"])
        // A notice the inbox took that never counted (a standing one) doesn't start counting.
        book.posted("p1", "player", counts = false)
        book.removed("p1", taken = true)
        assertEquals(null, book.counts()["player"])
        book.opened("chat")
        assertEquals(mapOf("mail" to 1), book.counts())
        assertEquals(mapOf("a1" to "mail"), book.kept())
    }

    @Test fun reconnectingReadsThePhoneAgainAndKeepsWhatTheInboxTook() {
        // Saved from before the phone closed App Grid: one the inbox took.
        val book = BadgeBook(mapOf("a1" to "mail"))
        assertEquals(mapOf("mail" to 1), book.counts())
        book.posted("c1", "sms", counts = true)
        // Connected again: c1 has gone meanwhile, d1 is new, and a1 is back on the phone (so it's counted once, there).
        book.connected(mapOf("d1" to "sms", "d2" to "sms", "a1" to "mail"))
        assertEquals(mapOf("sms" to 2, "mail" to 1), book.counts())
        assertEquals(emptyMap<String, String>(), book.kept())
        // Opening an app doesn't hide what's still on the phone: its app takes that off when it's read.
        book.opened("sms")
        assertEquals(2, book.counts()["sms"])
        // Access turned off: nothing is known, so nothing shows.
        book.forgetAll()
        assertEquals(emptyMap<String, Int>(), book.counts())
    }

    @Test fun whatIsKeptHasAnEnd() {
        val book = BadgeBook()
        repeat(BadgeBook.MOST_KEPT + 20) { book.posted("k$it", "mail", counts = true); book.removed("k$it", taken = true) }
        assertEquals(BadgeBook.MOST_KEPT, book.kept().size)
        // The oldest went first.
        assertTrue("k0" !in book.kept() && "k${BadgeBook.MOST_KEPT + 19}" in book.kept())
    }

    @Test fun aLongOneWordNameWrapsWhereItsWordsJoin() {
        assertEquals("Compact\u200BCamera", app.kompakt.apps.ui.breakable("CompactCamera"))
        assertEquals("Kid timer", app.kompakt.apps.ui.breakable("Kid timer"))
        assertEquals("TV Remote", app.kompakt.apps.ui.breakable("TV Remote"))
    }

    /** A calendar is known by its name in any of the phone's languages, so its icon shows the date from the start. */
    @Test fun aCalendarIsKnownInEveryLanguage() {
        for (name in listOf("Calendar", "Kalendarz", "Kalender", "Calendrier", "Calendario", "Calendário", "Agenda", "Kalendář", "Datebook")) {
            assertTrue(name, Catalog.isCalendar(AppItem("x/$name", "x.app", "Main", name, 0)))
        }
        for (name in listOf("Calculator", "Camera", "Mail")) assertFalse(name, Catalog.isCalendar(AppItem("x/$name", "x.app", "Main", name, 0)))
    }
}
