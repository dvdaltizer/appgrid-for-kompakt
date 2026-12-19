package app.kompakt.apps

import androidx.test.core.app.ApplicationProvider
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.Catalog
import app.kompakt.apps.model.Settings
import app.kompakt.apps.ui.MIN_TILE
import app.kompakt.apps.ui.gridSpec
import app.kompakt.apps.ui.maxRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Rows chosen apart from the columns, and names given to apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class RowsAndNamesTest {
    // The Kompakt's grid area, and the emulator's shorter one.
    private val sizes = listOf(360f to 495f, 360f to 459f)

    @Test fun fillThePageIsWhatItWasBefore() {
        for ((w, h) in sizes) for (n in 3..6) for (names in listOf(true, false)) {
            val auto = gridSpec(w, h, n, names)
            assertEquals(auto, gridSpec(w, h, n, names, rows = null))
            // Choosing the same number of rows as fill the page changes nothing either.
            assertEquals(auto, gridSpec(w, h, n, names, rows = auto.rows))
        }
    }

    @Test fun chosenRowsAlwaysFitAndStayTouchable() {
        for ((w, h) in sizes) for (n in 3..6) for (names in listOf(true, false)) for (scale in listOf(1f, 1.3f)) {
            val most = maxRows(w, h, n, names, scale)
            assertTrue(most >= gridSpec(w, h, n, names, scale).rows)
            for (r in 1..most + 3) {
                val s = gridSpec(w, h, n, names, scale, r)
                assertEquals("$n across, $r asked", minOf(r, most), s.rows)
                assertEquals(n, s.columns)
                val auto = gridSpec(w, h, n, names, scale).tile
                assertTrue("$n×$r: ${s.tile}", s.tile >= minOf(MIN_TILE, auto) && s.tile <= auto)
                assertTrue("$n×$r fits", s.rows * s.rowHeight <= h + 0.01f)
                assertTrue("$n×$r touchable", s.rowHeight >= 48f)
            }
        }
    }

    @Test fun fewerRowsKeepTheTilesMoreRowsShrinkThem() {
        val (w, h) = sizes[0]
        val auto = gridSpec(w, h, 4, true)
        assertEquals(auto.tile, gridSpec(w, h, 4, true, rows = 3).tile)
        assertTrue(gridSpec(w, h, 4, true, rows = maxRows(w, h, 4, true)).tile < auto.tile)
    }

    private fun app(label: String, pkg: String) = AppItem("$pkg/Main", pkg, "Main", label, 0)

    @Test fun aGivenNameShowsAndSortsButTheOwnNameIsKept() {
        val s = Settings(ApplicationProvider.getApplicationContext())
        val apps = Catalog.alphabetical(listOf(app("Calendar", "com.mudita.calendar"), app("Notes", "com.mudita.notes"), app("Bible", "app.kompakt.bible")))
        s.rename(apps[1], "  Agenda   for   work ")
        val named = s.named(apps)
        assertEquals(listOf("Agenda for work", "Bible", "Notes"), named.map { it.label })
        assertEquals("Calendar", named[0].original)
        // Still a calendar by its own name, so it keeps today's date.
        assertTrue(Catalog.isCalendar(named[0]))
        // Its own name, or nothing, takes the given name away.
        s.rename(named[0], "Calendar")
        assertEquals(apps, s.named(apps))
        s.rename(apps[0], "Book")
        s.rename(s.named(apps).first { it.pkg == "com.mudita.notes" }, "")
        assertEquals(mapOf("app.kompakt.bible/Main" to "Book"), s.labels)
        // Kept across a restart.
        assertEquals(s.labels, Settings(ApplicationProvider.getApplicationContext()).labels)
        s.rename(apps[0], "x".repeat(50))
        assertEquals(Settings.MAX_NAME, s.labels.values.single().length)
    }

    @Test fun rowsAreKept() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val s = Settings(ctx)
        assertEquals(null, s.rows)
        s.chooseRows(6)
        assertEquals(6, Settings(ctx).rows)
        s.chooseRows(null)
        assertEquals(null, Settings(ctx).rows)
    }
}
