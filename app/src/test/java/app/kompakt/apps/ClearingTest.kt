package app.kompakt.apps

import app.kompakt.apps.model.BadgeBook
import org.junit.Assert.assertEquals
import org.junit.Test

/** Clearing notifications from the grid: the badges go at once, and the phone's word that they've gone keeps nothing. */
class ClearingTest {

    private fun book() = BadgeBook().apply {
        connected(mapOf("a1" to "mail", "a2" to "mail", "b1" to "chat"))
        // The inbox took one of chat's: it goes on counting.
        posted("b2", "chat", counts = true)
        removed("b2", taken = true)
    }

    @Test fun clearingOneAppLeavesTheOthers() {
        val b = book()
        b.cleared("chat")
        assertEquals(mapOf("mail" to 2), b.counts())
    }

    @Test fun theListenerCancelAfterAClearIsNotKept() {
        val b = book()
        b.cleared("mail")
        // Clearing through the listener comes back as a listener cancel, like the inbox taking it.
        b.removed("a1", taken = true)
        b.removed("a2", taken = true)
        assertEquals(mapOf("chat" to 2), b.counts())
        assertEquals(mapOf("b2" to "chat"), b.kept())
    }

    @Test fun clearingAllEmptiesEverything() {
        val b = book()
        b.cleared(null)
        b.removed("b1", taken = true)
        assertEquals(emptyMap<String, Int>(), b.counts())
        assertEquals(emptyMap<String, String>(), b.kept())
    }

    @Test fun aNewNotificationAfterAClearCountsAgain() {
        val b = book()
        b.cleared(null)
        b.posted("a3", "mail", counts = true)
        assertEquals(mapOf("mail" to 1), b.counts())
    }

    @Test fun aBadgeTheInboxLeftGoesOnceItHasBeenSeen() {
        val b = book()
        // The user had App Grid open and left: chat's kept one goes, what's still on the phone stays.
        b.seen()
        assertEquals(mapOf("mail" to 2, "chat" to 1), b.counts())
        assertEquals(emptyMap<String, String>(), b.kept())
    }

    @Test fun whatArrivesAfterLeavingWaitsForTheNextLook() {
        val b = book()
        b.seen()
        b.posted("c1", "chat", counts = true)
        b.removed("c1", taken = true)
        assertEquals(mapOf("mail" to 2, "chat" to 2), b.counts())
        b.seen()
        assertEquals(mapOf("mail" to 2, "chat" to 1), b.counts())
    }
}
